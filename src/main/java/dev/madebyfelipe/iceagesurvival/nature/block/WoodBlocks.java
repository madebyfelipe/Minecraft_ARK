package dev.madebyfelipe.iceagesurvival.nature.block;

import java.util.function.Supplier;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;
import org.jetbrains.annotations.Nullable;

/** Os blocos de madeira do Minecraft que queimam e descascam. Só isso muda: o resto é o de sempre. */
public final class WoodBlocks {
    private WoodBlocks() {
    }

    /** Tronco. {@code stripped} é o que sobra quando o machado tira a casca ({@code null} = já descascado). */
    public static class Log extends RotatedPillarBlock implements Burns {
        @Nullable
        private final Supplier<? extends Block> stripped;

        public Log(Properties properties, @Nullable Supplier<? extends Block> stripped) {
            super(properties);
            this.stripped = stripped;
        }

        @Override
        public int flammability() {
            return 5;
        }

        @Nullable
        @Override
        public BlockState getToolModifiedState(BlockState state, UseOnContext context, ToolAction action, boolean simulate) {
            if (action == ToolActions.AXE_STRIP && stripped != null && context.getItemInHand().canPerformAction(action)) {
                return stripped.get().defaultBlockState().setValue(AXIS, state.getValue(AXIS));
            }
            return super.getToolModifiedState(state, context, action, simulate);
        }
    }

    public static class Planks extends Block implements Burns {
        public Planks(Properties properties) {
            super(properties);
        }
    }

    public static class Stairs extends StairBlock implements Burns {
        public Stairs(Supplier<BlockState> planks, Properties properties) {
            super(planks, properties);
        }
    }

    public static class Slab extends SlabBlock implements Burns {
        public Slab(Properties properties) {
            super(properties);
        }
    }

    public static class Fence extends FenceBlock implements Burns {
        public Fence(Properties properties) {
            super(properties);
        }
    }

    public static class Gate extends FenceGateBlock implements Burns {
        public Gate(Properties properties, WoodType type) {
            super(properties, type);
        }
    }
}
