package dev.madebyfelipe.iceagesurvival.registry;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, IceAgeSurvival.MODID);

    /** Sangramento da mordida cortante do Giganotosaurus (D47). */
    public static final RegistryObject<MobEffect> BLEEDING = EFFECTS.register("bleeding",
            dev.madebyfelipe.iceagesurvival.effect.BleedingEffect::new);

    /** Perna quebrada pela clava do Anquilossauro: lenta e sem pular ({@code core/ecology/TailClub}). */
    public static final RegistryObject<MobEffect> BROKEN_LEG = EFFECTS.register("broken_leg",
            dev.madebyfelipe.iceagesurvival.effect.BrokenLegEffect::new);

    /** Coberto de lama ou de esterco: o faro mal o encontra ({@code core/hunted/Senses}). */
    public static final RegistryObject<MobEffect> SCENT_MASK = EFFECTS.register("scent_mask",
            dev.madebyfelipe.iceagesurvival.effect.ScentMaskEffect::new);

    private ModEffects() {
    }
}
