package dev.madebyfelipe.iceagesurvival.entity;

import java.util.UUID;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** O corpo ferido se lê de longe: manca, cada vez mais, e pinga sangue por onde passa. */
final class Wounds {
    /** Com menos vida que isto (fração), o ferimento aparece. */
    static final double SHOWS_BELOW = 0.4;
    private static final UUID LIMP = UUID.fromString("5f0c3a52-1d8e-4c60-9a87-5b0a0d3f7c21");
    /** Quanto o atributo cai à beira da morte; a velocidade no chão cai cerca do dobro disto. */
    private static final double WORST_LIMP = 0.16;
    private static final int CHECK_TICKS = 20;

    private Wounds() {
    }

    /** De 0 (inteiro ou pouco ferido) a 1 (à beira da morte). */
    static double severity(PrehistoricCreature creature) {
        double health = creature.getHealth() / creature.getMaxHealth();
        return Math.max(0.0, 1.0 - health / SHOWS_BELOW);
    }

    static void tick(PrehistoricCreature creature) {
        if (creature.isCorpse() || !creature.isAlive()) {
            return;
        }
        if (creature.level().isClientSide) {
            double severity = severity(creature);
            if (severity > 0.0 && creature.getRandom().nextDouble() < 0.04 + 0.12 * severity) {
                double width = creature.getBbWidth() * 0.35;
                Blood.drip(creature.level(), creature.position().add(
                        creature.getRandom().nextGaussian() * width * 0.5, creature.getBbHeight() * 0.45,
                        creature.getRandom().nextGaussian() * width * 0.5));
            }
            return;
        }
        if (creature.tickCount % CHECK_TICKS != 0) {
            return;
        }
        AttributeInstance speed = creature.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        double loss = -WORST_LIMP * severity(creature);
        AttributeModifier current = speed.getModifier(LIMP);
        if (current == null ? loss == 0.0 : Math.abs(current.getAmount() - loss) < 0.005) {
            return;
        }
        speed.removeModifier(LIMP);
        if (loss != 0.0) {
            speed.addTransientModifier(new AttributeModifier(LIMP, "limp", loss,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }
}
