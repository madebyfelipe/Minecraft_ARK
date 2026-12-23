package dev.madebyfelipe.iceagesurvival.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/** Um tronco caído no chão da mata, coberto de musgo: cobertura para o jogador e obstáculo para o raptor. */
public class FallenLogFeature extends Feature<FallenLogFeature.Config> {
    public record Config(BlockStateProvider log, BlockStateProvider cover, IntProvider length, float coverChance)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockStateProvider.CODEC.fieldOf("log").forGetter(Config::log),
                BlockStateProvider.CODEC.fieldOf("cover").forGetter(Config::cover),
                IntProvider.codec(2, 16).fieldOf("length").forGetter(Config::length),
                Codec.floatRange(0.0F, 1.0F).fieldOf("cover_chance").forGetter(Config::coverChance)
        ).apply(instance, Config::new));
    }

    public FallenLogFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        Config config = context.config();
        Direction direction = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        int length = config.length().sample(random);
        BlockPos start = context.origin();
        // Precisa de chão contínuo e livre: um tronco no ar entrega que é cenário.
        for (int i = 0; i < length; i++) {
            BlockPos pos = start.relative(direction, i);
            if (!level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty()
                    || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                return false;
            }
        }
        for (int i = 0; i < length; i++) {
            BlockPos pos = start.relative(direction, i);
            BlockState log = config.log().getState(random, pos);
            if (log.hasProperty(RotatedPillarBlock.AXIS)) {
                log = log.setValue(RotatedPillarBlock.AXIS, direction.getAxis());
            }
            level.setBlock(pos, log, 2);
            BlockPos above = pos.above();
            if (random.nextFloat() < config.coverChance() && level.getBlockState(above).canBeReplaced()) {
                BlockState cover = config.cover().getState(random, above);
                if (cover.canSurvive(level, above)) {
                    level.setBlock(above, Blocks.AIR.defaultBlockState(), 2);
                    level.setBlock(above, cover, 2);
                }
            }
        }
        return true;
    }
}
