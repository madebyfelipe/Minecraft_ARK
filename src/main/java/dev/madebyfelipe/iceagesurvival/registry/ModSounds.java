package dev.madebyfelipe.iceagesurvival.registry;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Os sons de ambiente dos biomas ({@code tools/gen_ambience.py}); quem os toca é o JSON de cada bioma. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, IceAgeSurvival.MODID);

    public static final RegistryObject<SoundEvent> JUNGLE = sound("ambient.jungle");
    public static final RegistryObject<SoundEvent> PRAIRIE = sound("ambient.prairie");
    public static final RegistryObject<SoundEvent> MARSH = sound("ambient.marsh");
    public static final RegistryObject<SoundEvent> SHORE = sound("ambient.shore");
    public static final RegistryObject<SoundEvent> VOLCANO = sound("ambient.volcano");
    /** Um bicho enorme chamando longe, fora de vista. */
    public static final RegistryObject<SoundEvent> DISTANT_CALL = sound("ambient.distant_call");
    public static final RegistryObject<SoundEvent> ERUPTION = sound("ambient.eruption");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(IceAgeSurvival.id(name)));
    }
}
