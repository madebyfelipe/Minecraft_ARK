package dev.madebyfelipe.iceagesurvival.nature.block;

import java.util.function.Supplier;
import dev.madebyfelipe.iceagesurvival.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.IForgeShearable;
import org.jetbrains.annotations.Nullable;

/** Planta baixa do sub-bosque: samambaia, arbusto, bennettite. Cresce em qualquer chão do Cretáceo. */
public class UndergrowthBlock extends BushBlock implements BonemealableBlock, IForgeShearable, Burns.Kindling {
    private final VoxelShape shape;
    /** No que vira com farinha de osso, ou {@code null} se só se espalha para o lado. */
    @Nullable
    private final Supplier<? extends Block> taller;

    public UndergrowthBlock(Properties properties, double width, double height, @Nullable Supplier<? extends Block> taller) {
        super(properties);
        this.shape = box(8 - width / 2, 0, 8 - width / 2, 8 + width / 2, height, 8 + width / 2);
        this.taller = taller;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(ModTags.CRETACEOUS_SOIL) || super.mayPlaceOn(state, level, pos);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var offset = state.getOffset(level, pos);
        return shape.move(offset.x, offset.y, offset.z);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean client) {
        return taller != null && level.getBlockState(pos.above()).isAir();
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (taller != null && taller.get() instanceof DoublePlantBlock tall) {
            DoublePlantBlock.placeAt(level, tall.defaultBlockState(), pos, 2);
        }
    }

    /** Samambaia mais alta que uma pessoa: dois blocos, desenhados pelo de baixo. */
    public static class Tall extends DoublePlantBlock implements IForgeShearable, Kindling {
        public Tall(Properties properties) {
            super(properties);
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return state.is(ModTags.CRETACEOUS_SOIL) || super.mayPlaceOn(state, level, pos);
        }
    }
}
