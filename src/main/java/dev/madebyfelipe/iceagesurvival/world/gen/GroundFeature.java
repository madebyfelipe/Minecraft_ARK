package dev.madebyfelipe.iceagesurvival.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * O chão próprio de um bioma: troca a grama do terreno do vanilla pelo que o bioma pede — cinza e basalto no campo
 * vulcânico, areia escura na costa, lama e poças no charco. Roda uma vez por chunk, antes das plantas, e só mexe nas
 * colunas que são mesmo do bioma.
 *
 * <p>O caminho normal seria a regra de superfície das {@code noise_settings}, mas isso obrigaria a carregar uma cópia
 * inteira das do vanilla no mod, que envelhece a cada versão e briga com outros mods de terreno.
 */
public class GroundFeature extends Feature<GroundFeature.Config> {
    /** Tamanho das manchas, em blocos. */
    private static final double PATCH_SCALE = 18.0;
    private static final SimplexNoise PATCHES = new SimplexNoise(new WorldgenRandom(new LegacyRandomSource(5150L)));

    /**
     * @param biomes os biomas cujo chão muda
     * @param top    o bloco da superfície
     * @param patch  o bloco das manchas, onde o ruído passa de {@code patchThreshold}
     * @param under  as camadas logo abaixo
     * @param depth  quantas camadas trocar, contando a de cima
     * @param patchThreshold de -1 (tudo mancha) a 1 (nenhuma)
     * @param pools  no nível do mar, as manchas viram poça rasa
     */
    public record Config(HolderSet<Biome> biomes, BlockStateProvider top, BlockStateProvider patch,
                         BlockStateProvider under, int depth, float patchThreshold, boolean pools)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(Config::biomes),
                BlockStateProvider.CODEC.fieldOf("top").forGetter(Config::top),
                BlockStateProvider.CODEC.fieldOf("patch").forGetter(Config::patch),
                BlockStateProvider.CODEC.fieldOf("under").forGetter(Config::under),
                Codec.intRange(1, 16).fieldOf("depth").forGetter(Config::depth),
                Codec.floatRange(-1.0F, 1.0F).optionalFieldOf("patch_threshold", 0.35F)
                        .forGetter(Config::patchThreshold),
                Codec.BOOL.optionalFieldOf("pools", false).forGetter(Config::pools)
        ).apply(instance, Config::new));
    }

    public GroundFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        Config config = context.config();
        int startX = context.origin().getX() & ~15;
        int startZ = context.origin().getZ() & ~15;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean changed = false;
        for (int x = startX; x < startX + 16; x++) {
            for (int z = startZ; z < startZ + 16; z++) {
                int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
                pos.set(x, y, z);
                if (!config.biomes().contains(level.getBiome(pos)) || !isSoil(level.getBlockState(pos))) {
                    continue;
                }
                double noise = PATCHES.getValue(x / PATCH_SCALE, z / PATCH_SCALE)
                        + 0.35 * PATCHES.getValue(x / (PATCH_SCALE / 4), z / (PATCH_SCALE / 4));
                boolean patch = noise > config.patchThreshold();
                if (patch && config.pools() && y == level.getSeaLevel() - 1) {
                    level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
                    pos.setY(y - 1);
                    level.setBlock(pos, config.under().getState(context.random(), pos), 2);
                    changed = true;
                    continue;
                }
                for (int layer = 0; layer < config.depth(); layer++) {
                    pos.setY(y - layer);
                    if (!isSoil(level.getBlockState(pos))) {
                        break;
                    }
                    BlockStateProvider provider = layer > 0 ? config.under() : patch ? config.patch() : config.top();
                    level.setBlock(pos, provider.getState(context.random(), pos), 2);
                }
                changed = true;
            }
        }
        return changed;
    }

    /** Só a camada de terreno: nunca uma estrutura, um minério exposto ou o chão de uma caverna aberta. */
    private static boolean isSoil(BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.DIRT) || state.is(net.minecraft.tags.BlockTags.SAND)
                || state.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.SANDSTONE) || state.is(Blocks.CALCITE);
    }
}
