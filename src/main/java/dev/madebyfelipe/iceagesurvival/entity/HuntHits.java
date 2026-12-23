package dev.madebyfelipe.iceagesurvival.entity;

import dev.madebyfelipe.iceagesurvival.core.ecology.HuntSpecials;
import dev.madebyfelipe.iceagesurvival.species.BehaviorProfile;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

/** O que a mordida de uma espécie muda na conta do dano ({@link HuntSpecials}). */
public final class HuntHits {
    private HuntHits() {
    }

    /** A mordida que esmaga: metade do que a armadura seguraria passa. */
    public static void onHurt(LivingHurtEvent event) {
        DamageSource source = event.getSource();
        LivingEntity victim = event.getEntity();
        if (!(source.getDirectEntity() instanceof PrehistoricCreature hunter)
                || hunter.huntSpecial() != BehaviorProfile.HuntSpecial.CRUSH) {
            return;
        }
        float absorbed = CombatRules.getDamageAfterAbsorb(event.getAmount(), victim.getArmorValue(),
                (float) victim.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        event.setAmount((float) HuntSpecials.crushing(event.getAmount(), absorbed));
    }
}
