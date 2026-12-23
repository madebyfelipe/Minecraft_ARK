package dev.madebyfelipe.iceagesurvival.world.gen;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

/** Os biomas do Cretáceo. Os dados deles saem de {@code tools/gen_world.py}. */
public final class ModBiomes {
    public static final ResourceKey<Biome> DENSE_JUNGLE = key("dense_jungle");
    public static final ResourceKey<Biome> FERN_PRAIRIE = key("fern_prairie");
    public static final ResourceKey<Biome> MIST_MARSH = key("mist_marsh");
    public static final ResourceKey<Biome> TITAN_WOODS = key("titan_woods");
    public static final ResourceKey<Biome> ASH_FIELD = key("ash_field");
    public static final ResourceKey<Biome> JUNGLE_RIVER = key("jungle_river");
    public static final ResourceKey<Biome> DARK_SHORE = key("dark_shore");
    public static final ResourceKey<Biome> TROPIC_SEA = key("tropic_sea");
    public static final ResourceKey<Biome> DEEP_SEA = key("deep_sea");
    public static final ResourceKey<Biome> FERN_CAVERNS = key("fern_caverns");

    /** Onde se anda: cada um precisa ser a casa de alguma espécie. */
    public static final List<ResourceKey<Biome>> LAND = List.of(DENSE_JUNGLE, FERN_PRAIRIE, MIST_MARSH, TITAN_WOODS,
            ASH_FIELD, JUNGLE_RIVER, DARK_SHORE);
    public static final List<ResourceKey<Biome>> ALL = List.of(DENSE_JUNGLE, FERN_PRAIRIE, MIST_MARSH, TITAN_WOODS,
            ASH_FIELD, JUNGLE_RIVER, DARK_SHORE, TROPIC_SEA, DEEP_SEA, FERN_CAVERNS);

    private ModBiomes() {
    }

    private static ResourceKey<Biome> key(String name) {
        return ResourceKey.create(Registries.BIOME, IceAgeSurvival.id(name));
    }
}
