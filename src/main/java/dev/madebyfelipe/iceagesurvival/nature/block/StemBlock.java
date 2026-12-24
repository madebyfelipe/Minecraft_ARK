package dev.madebyfelipe.iceagesurvival.nature.block;

import java.util.function.Supplier;
import dev.madebyfelipe.iceagesurvival.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** O caule fino da samambaia arbórea (xaxim) e da cicadácea: mais estreito que um tronco. */
public class StemBlock extends RotatedPillarBlock implements Burns {
    private static final VoxelShape X = box(0, 3, 3, 16, 13, 13);
    private static final VoxelShape Y = box(3, 0, 3, 13, 16, 13);
    private static final VoxelShape Z = box(3, 3, 0, 13, 13, 16);

    public StemBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(AXIS)) {
            case X -> X;
            case Y -> Y;
            case Z -> Z;
        };
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    /**
     * A coroa de frondes no alto do caule. É também a muda: plantada no chão, sobe um caule de tempos em tempos (ou com
     * farinha de osso) até a altura da espécie. Sem caule embaixo, cai.
     */
    public static class Crown extends BushBlock implements BonemealableBlock, Kindling {
        private static final VoxelShape SHAPE = box(3, 0, 3, 13, 9, 13);
        private final Supplier<? extends Block> stem;
        private final int tallest;

        public Crown(Properties properties, Supplier<? extends Block> stem, int tallest) {
            super(properties);
            this.stem = stem;
            this.tallest = tallest;
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return state.is(stem.get()) && state.getValue(AXIS) == Direction.Axis.Y || state.is(ModTags.CRETACEOUS_SOIL)
                    || super.mayPlaceOn(state, level, pos);
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        private int height(LevelReader level, BlockPos pos) {
            int height = 0;
            while (height <= tallest && level.getBlockState(pos.below(height + 1)).is(stem.get())) {
                height++;
            }
            return height;
        }

        private boolean canGrow(LevelReader level, BlockPos pos) {
            return height(level, pos) < tallest && level.getBlockState(pos.above()).isAir();
        }

        @Override
        public boolean isRandomlyTicking(BlockState state) {
            return true;
        }

        @Override
        public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            // Só a muda, no chão, cresce sozinha até o tamanho: a que já tem caule está adulta.
            if (random.nextInt(20) == 0 && !level.getBlockState(pos.below()).is(stem.get()) && canGrow(level, pos)) {
                performBonemeal(level, random, pos, state);
            }
        }

        @Override
        public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean client) {
            return canGrow(level, pos);
        }

        @Override
        public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
            return random.nextFloat() < 0.45F;
        }

        @Override
        public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
            level.setBlock(pos.above(), state, 2);
            level.setBlock(pos, stem.get().defaultBlockState(), 3);
        }
    }
}
