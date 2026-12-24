package dev.madebyfelipe.iceagesurvival.world.gen;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Os tipos de feature da selva. Os biomas e o que cresce em cada um são dados, de {@code tools/gen_world.py}. */
public final class ModFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(ForgeRegistries.FEATURES, IceAgeSurvival.MODID);

    public static final RegistryObject<GroundFeature> GROUND = FEATURES.register("ground", GroundFeature::new);
    public static final RegistryObject<FallenLogFeature> FALLEN_LOG =
            FEATURES.register("fallen_log", FallenLogFeature::new);

    public static final RegistryObject<GiantTreeFeature> GIANT_TREE =
            FEATURES.register("giant_tree", GiantTreeFeature::new);
    public static final RegistryObject<StemPlantFeature> STEM_PLANT =
            FEATURES.register("stem_plant", StemPlantFeature::new);
    public static final RegistryObject<FallenGiantFeature> FALLEN_GIANT =
            FEATURES.register("fallen_giant", FallenGiantFeature::new);
    public static final RegistryObject<OutcropFeature> OUTCROP = FEATURES.register("outcrop", OutcropFeature::new);

    private ModFeatures() {
    }
}
