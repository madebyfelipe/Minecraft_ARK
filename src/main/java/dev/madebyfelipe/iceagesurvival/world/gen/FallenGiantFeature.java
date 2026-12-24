package dev.madebyfelipe.iceagesurvival.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.madebyfelipe.iceagesurvival.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/**
 * Um gigante tombado, oco de podre e coberto de musgo: dá para andar por dentro, e um raptor não cabe em pé. Fica meio
 * afundado no chão, com as pontas quebradas.
 */
public class FallenGiantFeature extends Feature<FallenGiantFeature.Config> {
    /** Meia espessura do tronco. */
    private static final int RADIUS = 2;
    /** Desnível que ele ainda vence deitado. */
    private static final int STEEPEST = 3;

    public record Config(BlockState log, BlockStateProvider cover, IntProvider length) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockState.CODEC.fieldOf("log").forGetter(Config::log),
                BlockStateProvider.CODEC.fieldOf("cover").forGetter(Config::cover),
                IntProvider.codec(6, 28).fieldOf("length").forGetter(Config::length)
        ).apply(instance, Config::new));
    }

    public FallenGiantFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        Direction along = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        Direction across = along.getClockWise();
        int length = context.config().length().sample(random);
        // Do meio para as pontas, para não passar do chunk vizinho.
        BlockPos start = context.origin().relative(along, -length / 2);
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int i = 0; i < length; i += 3) {
            BlockPos at = start.relative(along, i);
            int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, at.getX(), at.getZ());
            if (!level.getBlockState(new BlockPos(at.getX(), y - 1, at.getZ())).is(ModTags.CRETACEOUS_SOIL)) {
                return false;
            }
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        if (high - low > STEEPEST) {
            return false;
        }
        // Afundado um bloco: o miolo oco fica no nível do chão.
        int axis = (low + high) / 2 + 1;
        BlockState log = context.config().log().setValue(RotatedPillarBlock.AXIS, along.getAxis());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < length; i++) {
            boolean end = i < 2 || i > length - 3;
            for (int side = -RADIUS; side <= RADIUS; side++) {
                for (int up = -RADIUS; up <= RADIUS; up++) {
                    double away = Math.sqrt(side * side + up * up);
                    if (away > 2.4) {
                        continue;
                    }
                    pos.set(start).move(along, i).move(across, side).setY(axis + up);
                    BlockState there = level.getBlockState(pos);
                    boolean free = there.canBeReplaced() || there.is(BlockTags.LEAVES);
                    if (away < 1.5) {
                        // O oco: só ar, sem abrir buraco no chão.
                        if (up >= 0 && !free && there.is(ModTags.CRETACEOUS_SOIL)) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                        }
                        continue;
                    }
                    if (end && random.nextFloat() < 0.45F || up > 0 && random.nextFloat() < 0.06F
                            || !free && !there.is(ModTags.CRETACEOUS_SOIL)) {
                        continue;
                    }
                    level.setBlock(pos, log, 2);
                }
            }
            pos.set(start).move(along, i).setY(axis + RADIUS + 1);
            for (int side = -1; side <= 1; side++) {
                BlockPos top = pos.immutable().relative(across, side);
                if (random.nextFloat() < 0.6F && level.getBlockState(top).isAir()
                        && level.getBlockState(top.below()).is(log.getBlock())) {
                    level.setBlock(top, context.config().cover().getState(random, top), 2);
                }
            }
        }
        return true;
    }
}
