package dev.madebyfelipe.iceagesurvival.nature.block;

import dev.madebyfelipe.iceagesurvival.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.IForgeShearable;

/**
 * Planta que se empilha: a cavalinha sobe da margem, o líquen-barba desce dos galhos. {@link #TIP} marca a ponta, que tem
 * desenho próprio; tirar um pedaço derruba o que dependia dele.
 */
public class ColumnPlantBlock extends Block implements IForgeShearable, Burns.Kindling {
    public static final BooleanProperty TIP = BooleanProperty.create("tip");
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 16, 14);
    private static final VoxelShape TIP_UP = box(2, 0, 2, 14, 13, 14);
    private static final VoxelShape TIP_DOWN = box(2, 5, 2, 14, 16, 14);

    /** Para onde cresce: UP ou DOWN. */
    private final Direction grows;
    private final int longest;

    public ColumnPlantBlock(Properties properties, Direction grows, int longest) {
        super(properties);
        this.grows = grows;
        this.longest = longest;
        registerDefaultState(stateDefinition.any().setValue(TIP, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TIP);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return !state.getValue(TIP) ? SHAPE : grows == Direction.UP ? TIP_UP : TIP_DOWN;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos root = pos.relative(grows.getOpposite());
        BlockState holder = level.getBlockState(root);
        if (holder.is(this)) {
            return true;
        }
        return grows == Direction.UP
                ? (holder.is(ModTags.CRETACEOUS_SOIL) || holder.is(BlockTags.DIRT)) && level.getFluidState(pos).isEmpty()
                : holder.is(BlockTags.LEAVES) || holder.isFaceSturdy(level, root, Direction.DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(TIP,
                !context.getLevel().getBlockState(context.getClickedPos().relative(grows)).is(this));
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos,
                                  BlockPos from) {
        if (side == grows.getOpposite() && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return side == grows ? state.setValue(TIP, !neighbor.is(this)) : state;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos next = pos.relative(grows);
        if (!state.getValue(TIP) || random.nextInt(14) != 0 || !level.getBlockState(next).isAir()) {
            return;
        }
        int length = 1;
        while (length < longest && level.getBlockState(pos.relative(grows.getOpposite(), length)).is(this)) {
            length++;
        }
        if (length < longest && (grows == Direction.DOWN || nearWater(level, pos.below(length)))) {
            level.setBlockAndUpdate(next, defaultBlockState());
        }
    }

    /** A cavalinha só cresce com o pé na umidade. */
    private static boolean nearWater(LevelReader level, BlockPos soil) {
        for (BlockPos near : BlockPos.betweenClosed(soil.offset(-3, -1, -3), soil.offset(3, 0, 3))) {
            if (level.getFluidState(near).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }
}
