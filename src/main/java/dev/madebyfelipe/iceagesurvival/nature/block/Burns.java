package dev.madebyfelipe.iceagesurvival.nature.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.extensions.IForgeBlock;

/** Pega fogo, com os números do Minecraft para cada tipo de coisa. */
public interface Burns extends IForgeBlock {
    /** Chance de o fogo comer o bloco. */
    default int flammability() {
        return 20;
    }

    /** Chance de o fogo passar para ele. */
    default int spread() {
        return 5;
    }

    @Override
    default int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability();
    }

    @Override
    default int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return spread();
    }

    /** Planta de chão: some em segundos. */
    interface Kindling extends Burns {
        @Override
        default int flammability() {
            return 100;
        }

        @Override
        default int spread() {
            return 60;
        }
    }
}
