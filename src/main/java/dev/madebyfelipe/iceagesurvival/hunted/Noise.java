package dev.madebyfelipe.iceagesurvival.hunted;

import dev.madebyfelipe.iceagesurvival.core.ecology.Hunger;
import dev.madebyfelipe.iceagesurvival.core.ecology.Stress;
import dev.madebyfelipe.iceagesurvival.entity.PrehistoricCreature;
import dev.madebyfelipe.iceagesurvival.species.BehaviorProfile;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Um barulho no mundo e quem o ouve: quem dorme perto acorda, o herbívoro se assusta e o predador sem alvo vem ver de
 * onde veio. Quanto mais longe, pior ele acerta o lugar.
 */
public final class Noise {
    public static final double BLOCK = 16.0;
    public static final double BLAST = 100.0;
    /** Dentro desta fração do alcance o barulho acorda e assusta. */
    private static final double STARTLE = 0.6;
    private static final double BLUR = 0.18;

    private Noise() {
    }

    /** @param radius até onde se ouve, em blocos */
    public static void make(ServerLevel level, Vec3 at, double radius, @Nullable Player who) {
        if (who != null) {
            Quarry.of(who).loud(radius);
        }
        for (PrehistoricCreature creature : level.getEntitiesOfClass(PrehistoricCreature.class,
                AABB.ofSize(at, radius * 2.0, radius, radius * 2.0))) {
            double distance = creature.position().distanceTo(at);
            if (distance > radius || creature.isTame() || creature.isUnconscious() || !creature.isAlive()) {
                continue;
            }
            boolean close = distance < radius * STARTLE;
            if (creature.isResting()) {
                if (close) {
                    creature.wake();
                }
                continue;
            }
            boolean hunts = creature.behavior().flatMap(BehaviorProfile::prey).isPresent();
            if (!hunts) {
                if (close) {
                    creature.addStress(Stress.Event.LOUD_NOISE);
                }
                continue;
            }
            // O saciado levanta a cabeça e fica onde está.
            if (creature.getTarget() != null || creature.hungerDrive() == Hunger.Drive.SATED || creature.isBaby()
                    || who != null && !Quarry.of(who).mayBegin(creature, who)) {
                continue;
            }
            double blur = distance * BLUR;
            creature.awareness().hear(at.add((creature.getRandom().nextDouble() - 0.5) * 2.0 * blur, 0.0,
                    (creature.getRandom().nextDouble() - 0.5) * 2.0 * blur), who);
        }
    }
}
