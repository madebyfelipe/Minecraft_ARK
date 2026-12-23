package dev.madebyfelipe.iceagesurvival.registry;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, IceAgeSurvival.MODID);

    /** Folha ou semente que o vento leva: mostra para onde vai o cheiro de quem anda na mata. */
    public static final RegistryObject<SimpleParticleType> DRIFT = PARTICLES.register("drift",
            () -> new SimpleParticleType(false));

    private ModParticles() {
    }
}
