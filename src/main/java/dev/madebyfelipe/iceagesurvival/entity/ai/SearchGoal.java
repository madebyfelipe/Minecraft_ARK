package dev.madebyfelipe.iceagesurvival.entity.ai;

import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.hunted.Awareness;
import dev.madebyfelipe.iceagesurvival.hunted.Awareness.Clue;
import dev.madebyfelipe.iceagesurvival.hunted.Awareness.Sense;
import dev.madebyfelipe.iceagesurvival.hunted.Quarry;
import dev.madebyfelipe.iceagesurvival.hunted.ScentTrail;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

/**
 * Perdeu a pessoa, ou ouviu um barulho: vai até o último lugar que conhece e procura em volta. Se cruza o rastro de
 * cheiro, segue ponto por ponto, na ordem em que a pessoa passou; dentro d'água não há rastro. Quem acha a pessoa é o
 * {@link HuntGoal}, que continua olhando; sem achar em pouco tempo, desiste.
 */
public class SearchGoal extends Goal {
    private static final int LONGEST = 20 * 50;
    private static final int CASTS = 5;
    private static final double ARRIVED = 3.0;
    /** A esta distância o focinho acha um ponto do rastro. */
    private static final double NOSE = 7.0;
    private static final int TOO_LONG_WALKING = 20 * 12;

    private final PrehistoricCreature creature;
    private final double trot;
    private final double run;
    private Vec3 goal = Vec3.ZERO;
    @Nullable
    private Clue clue;
    @Nullable
    private ScentTrail.Mark mark;
    private long followedUntil;
    private int casts;
    private int pause;
    private int walking;
    private int ticks;

    public SearchGoal(PrehistoricCreature creature, double trot, double run) {
        this.creature = creature;
        this.trot = trot;
        this.run = run;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean able() {
        return !creature.isTame() && !creature.isBaby() && !creature.isUnconscious() && !creature.isVehicle()
                && creature.getTarget() == null && creature.yieldingFrom() == null && creature.feedingOn() == null;
    }

    @Override
    public boolean canUse() {
        return able() && creature.awareness().clue() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return able() && creature.awareness().clue() != null && ticks < LONGEST && casts <= CASTS;
    }

    @Override
    public void start() {
        clue = null;
        mark = null;
        followedUntil = 0L;
        ticks = 0;
        casts = 0;
        pause = 0;
    }

    @Override
    public void stop() {
        creature.getNavigation().stop();
        if (creature.getTarget() == null) {
            creature.awareness().follow(null);
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        ticks++;
        Clue now = creature.awareness().clue();
        if (now == null) {
            return;
        }
        if (now != clue) {
            // Pista nova (outro barulho, por exemplo): recomeça dali.
            clue = now;
            casts = 0;
            mark = null;
            go(now.pos(), now.sense() == Sense.SEEN);
            return;
        }
        if (pause > 0) {
            lookAround();
            if (--pause == 0) {
                next();
            }
            return;
        }
        walking++;
        if (creature.position().distanceTo(goal) <= ARRIVED + creature.getBbWidth() / 2.0
                || creature.getNavigation().isDone() || walking > TOO_LONG_WALKING) {
            creature.getNavigation().stop();
            if (mark != null) {
                next(); // no rastro não para para olhar
            } else {
                pause = 20 + creature.getRandom().nextInt(26);
            }
        }
    }

    /** O próximo lugar: o ponto seguinte do rastro, um ponto que o focinho achou, ou um canto em volta. */
    private void next() {
        ScentTrail.Mark found = null;
        if (clue.who() != null) {
            ScentTrail trail = Quarry.of(clue.who()).trail();
            found = mark != null ? trail.next(mark) : trail.freshest(creature.position(), NOSE + creature.getBbWidth(),
                    Math.max(followedUntil, clue.at() - 20L * 30));
        }
        if (found != null) {
            mark = found;
            followedUntil = found.at();
            casts = 0;
            go(found.pos(), false);
            return;
        }
        mark = null;
        casts++;
        double spread = 5.0 + casts * 3.0;
        // Primeiro para onde a pessoa ia; depois, em volta.
        Vec3 center = clue.pos().add(clue.heading().scale(casts * 5.0));
        Vec3 spot = DefaultRandomPos.getPosTowards(creature, (int) (spread + 6), 6,
                center.add((creature.getRandom().nextDouble() - 0.5) * 2.0 * spread, 0.0,
                        (creature.getRandom().nextDouble() - 0.5) * 2.0 * spread), Math.PI / 2.0);
        go(spot != null ? spot : center, false);
    }

    private void go(Vec3 to, boolean hurry) {
        goal = to;
        walking = 0;
        creature.getNavigation().moveTo(to.x, to.y, to.z, hurry ? run : trot);
    }

    private void lookAround() {
        if (pause % 14 == 0) {
            float yaw = creature.yBodyRot + Mth.nextFloat(creature.getRandom(), -75.0F, 75.0F);
            Vec3 ahead = creature.getEyePosition().add(Vec3.directionFromRotation(10.0F, yaw).scale(6.0));
            creature.getLookControl().setLookAt(ahead.x, ahead.y, ahead.z, 12.0F, 20.0F);
        }
    }
}
