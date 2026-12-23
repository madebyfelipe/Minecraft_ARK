package dev.madebyfelipe.iceagesurvival.hunted;

import dev.madebyfelipe.iceagesurvival.core.ecology.Hearing;
import dev.madebyfelipe.iceagesurvival.core.hunted.Senses;
import dev.madebyfelipe.iceagesurvival.core.hunted.Wind;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import javax.annotation.Nullable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * O que um predador selvagem sabe da pessoa que ele caça: se a percebe agora (vista, ouvido, faro com o vento) e, quando
 * a perde, onde ela esteve por último. Dali ele procura ({@code SearchGoal}).
 */
public final class Awareness {
    /** Sem perceber a pessoa por este tempo, perdeu. */
    static final int LOSE_TICKS = 60;
    private static final int CHECK_TICKS = 10;
    private static final int CLUE_LASTS = 20 * 90;
    /** Encostado assim, percebe de qualquer jeito. */
    private static final double TOUCH = 3.0;
    /** Caçando, o ouvido vai mais longe que o de quem dorme. */
    private static final double KEEN_EAR = 1.6;

    public enum Sense { SEEN, HEARD, SCENTED }

    /**
     * Uma pista: um lugar, e o rumo em que a pessoa ia, se ele o viu.
     *
     * @param who de quem é, se ele sabe; o faro segue o rastro dela
     */
    public record Clue(Vec3 pos, Vec3 heading, Sense sense, long at, @Nullable Player who) {
    }

    private final PrehistoricCreature creature;
    @Nullable
    private Clue clue;
    @Nullable
    private Player tracked;
    private long sensedAt;
    private Vec3 sensedPos = Vec3.ZERO;
    private Vec3 sensedHeading = Vec3.ZERO;

    public Awareness(PrehistoricCreature creature) {
        this.creature = creature;
    }

    /** A pista em vigor; nula sem nenhuma, ou velha demais. */
    @Nullable
    public Clue clue() {
        if (clue != null && creature.level().getGameTime() - clue.at() > CLUE_LASTS) {
            clue = null;
        }
        return clue;
    }

    public void follow(@Nullable Clue next) {
        clue = next;
    }

    /** Um barulho: vai ver, se não tem coisa melhor a fazer. */
    void hear(Vec3 pos, @Nullable Player who) {
        if (clue == null || clue.sense() != Sense.SEEN) {
            clue = new Clue(pos, Vec3.ZERO, Sense.HEARD, creature.level().getGameTime(), who);
        }
    }

    /** Roda no servidor, para o selvagem com uma pessoa como alvo. */
    public void tick() {
        LivingEntity target = creature.getTarget();
        if (!(target instanceof Player player) || creature.isTame()) {
            tracked = null;
            return;
        }
        long now = creature.level().getGameTime();
        if (player != tracked) {
            tracked = player;
            sense(player, now);
            clue = null;
            return;
        }
        if (creature.tickCount % CHECK_TICKS != 0) {
            return;
        }
        if (notices(creature, player, true) || creature.getLastHurtByMob() == player
                && creature.tickCount - creature.getLastHurtByMobTimestamp() < CHECK_TICKS) {
            sense(player, now);
        } else if (now - sensedAt > LOSE_TICKS) {
            clue = new Clue(sensedPos, sensedHeading, Sense.SEEN, now, player);
            tracked = null;
            // Quem revida guarda o alvo no próprio objetivo: parado, ele larga.
            creature.targetSelector.getRunningGoals().toList().forEach(net.minecraft.world.entity.ai.goal.WrappedGoal::stop);
            creature.setTarget(null);
        }
    }

    private void sense(Player player, long now) {
        Vec3 moved = player.position().subtract(sensedPos);
        sensedHeading = now - sensedAt <= CHECK_TICKS + 1 && moved.lengthSqr() > 0.01 ? moved.normalize() : Vec3.ZERO;
        sensedAt = now;
        sensedPos = player.position();
    }

    /** Se está procurando quem perdeu: a caçada não acabou em fracasso, só mudou de jeito. */
    public boolean searching() {
        return clue() != null;
    }

    /** Se o predador percebe a pessoa agora. {@code alert}: já está atrás dela, e olha para todo lado. */
    public static boolean notices(PrehistoricCreature hunter, Player player, boolean alert) {
        double distance = hunter.distanceTo(player) - hunter.getBbWidth() / 2.0;
        if (distance < TOUCH) {
            return true;
        }
        Quarry quarry = Quarry.of(player);
        double reach = hunter.huntRadius() * (alert ? Senses.ALERT : 1.0);
        if (distance <= Hearing.radius(quarry.speed(), player.isShiftKeyDown()) * KEEN_EAR) {
            return true;
        }
        if (distance <= Senses.sightReach(reach, quarry.look(player)) && (alert || ahead(hunter, player))
                && hunter.getSensing().hasLineOfSight(player)) {
            return true;
        }
        long time = hunter.level().getGameTime();
        double downwind = Wind.downwind(Wind.heading(time), hunter.getX() - player.getX(), hunter.getZ() - player.getZ());
        return distance <= Senses.scentReach(reach, quarry.odor(player), Wind.strength(time, hunter.level().isRaining()),
                downwind);
    }

    private static boolean ahead(PrehistoricCreature hunter, Player player) {
        Vec3 to = player.position().subtract(hunter.position()).multiply(1, 0, 1);
        return to.lengthSqr() < 1.0E-4
                || Vec3.directionFromRotation(0.0F, hunter.getYHeadRot()).dot(to.normalize()) >= Senses.FIELD_OF_VIEW;
    }
}
