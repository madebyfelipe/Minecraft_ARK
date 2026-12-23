package dev.madebyfelipe.iceagesurvival.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Coberto de lama ou de esterco: o faro mal o encontra. A água lava; sangue fresco passa por cima. */
public class ScentMaskEffect extends MobEffect {
    public ScentMaskEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x5B4632);
    }
}
