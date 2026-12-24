package dev.madebyfelipe.iceagesurvival.nature.block;

import dev.madebyfelipe.iceagesurvival.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** O que fica largado no chão da mata: folhas de ginkgo caídas e os joelhos do cipreste. */
public class GroundPieceBlock extends Block implements Burns.Kindling {
    private static final VoxelShape CARPET = box(0, 0, 0, 16, 1, 16);

    public GroundPieceBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CARPET;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos,
                                  BlockPos from) {
        return canSurvive(state, level, pos) ? super.updateShape(state, side, neighbor, level, pos, from)
                : Blocks.AIR.defaultBlockState();
    }

    /** O joelho do cipreste: raiz que sobe da lama para respirar. Fica dentro da água. */
    public static class Knee extends Block implements SimpleWaterloggedBlock, Burns {
        public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
        private static final VoxelShape SHAPE = box(4, 0, 4, 12, 13, 12);

        public Knee(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(WATERLOGGED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(WATERLOGGED);
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            BlockState below = level.getBlockState(pos.below());
            return below.is(ModTags.CRETACEOUS_SOIL) || below.is(BlockTags.DIRT) || below.is(Blocks.CLAY);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(WATERLOGGED,
                    context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
        }

        @Override
        public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                      BlockPos pos, BlockPos from) {
            if (state.getValue(WATERLOGGED)) {
                level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            }
            return canSurvive(state, level, pos) ? super.updateShape(state, side, neighbor, level, pos, from)
                    : state.getFluidState().createLegacyBlock();
        }

        @Override
        public FluidState getFluidState(BlockState state) {
            return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
        }
    }
}
