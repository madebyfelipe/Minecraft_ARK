package dev.madebyfelipe.iceagesurvival.nature.block;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.tags.FluidTags;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;
import org.jetbrains.annotations.Nullable;

/** Terra do Cretáceo: a enxada lavra e a pá faz trilha, como na do Minecraft. */
public class SoilBlock extends Block {
    public SoilBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockState getToolModifiedState(BlockState state, UseOnContext context, ToolAction action, boolean simulate) {
        if (context.getItemInHand().canPerformAction(action)
                && context.getLevel().getBlockState(context.getClickedPos().above()).isAir()) {
            if (action == ToolActions.HOE_TILL) {
                return Blocks.FARMLAND.defaultBlockState();
            }
            if (action == ToolActions.SHOVEL_FLATTEN) {
                return Blocks.DIRT_PATH.defaultBlockState();
            }
        }
        return super.getToolModifiedState(state, context, action, simulate);
    }

    /**
     * O tapete de samambaia miúda, que faz aqui o papel da grama: grama quase não havia no Cretáceo. Alastra pela terra com
     * luz e morre debaixo de um bloco; com farinha de osso, brotam samambaias.
     */
    public static class Turf extends SoilBlock implements BonemealableBlock {
        private static final int GROWTH = 24;
        private final Supplier<? extends Block> bare;
        private final Supplier<? extends Block> sprout;

        public Turf(Properties properties, Supplier<? extends Block> bare, Supplier<? extends Block> sprout) {
            super(properties);
            this.bare = bare;
            this.sprout = sprout;
        }

        private static boolean alive(BlockState state, LevelReader level, BlockPos pos) {
            BlockPos above = pos.above();
            BlockState cover = level.getBlockState(above);
            if (cover.getFluidState().is(FluidTags.WATER) && cover.getFluidState().getAmount() == 8) {
                return false;
            }
            return LightEngine.getLightBlockInto(level, state, pos, cover, above, net.minecraft.core.Direction.UP,
                    cover.getLightBlock(level, above)) < level.getMaxLightLevel();
        }

        @Override
        public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (!level.isAreaLoaded(pos, 3)) {
                return;
            }
            if (!alive(state, level, pos)) {
                level.setBlockAndUpdate(pos, bare.get().defaultBlockState());
                return;
            }
            if (level.getMaxLocalRawBrightness(pos.above()) < 9) {
                return;
            }
            for (int i = 0; i < 4; i++) {
                BlockPos next = pos.offset(random.nextInt(3) - 1, random.nextInt(5) - 3, random.nextInt(3) - 1);
                BlockState there = level.getBlockState(next);
                if ((there.is(bare.get()) || there.is(Blocks.DIRT)) && alive(state, level, next)) {
                    level.setBlockAndUpdate(next, defaultBlockState());
                }
            }
        }

        @Override
        public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean client) {
            return level.getBlockState(pos.above()).isAir();
        }

        @Override
        public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
            return true;
        }

        @Override
        public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
            for (int i = 0; i < GROWTH; i++) {
                BlockPos at = pos.offset(random.nextInt(7) - 3, 1 + random.nextInt(3) - 1, random.nextInt(7) - 3);
                BlockState plant = sprout.get().defaultBlockState();
                if (level.getBlockState(at).isAir() && level.getBlockState(at.below()).is(this)
                        && plant.canSurvive(level, at)) {
                    level.setBlock(at, plant, 3);
                }
            }
        }
    }
}
