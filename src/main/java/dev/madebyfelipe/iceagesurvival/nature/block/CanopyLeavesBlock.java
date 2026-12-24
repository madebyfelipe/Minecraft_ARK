package dev.madebyfelipe.iceagesurvival.nature.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Folhas das árvores gigantes. O miolo da copa não é desenhado (só a face que dá para fora, com o tufo de ramos que sai
 * dela), e é isso que deixa uma árvore de cinco mil folhas caber na mata.
 */
public class CanopyLeavesBlock extends LeavesBlock implements Burns {
    /** Uma folha cai de cada bloco descoberto a cada tantos sorteios. */
    private final int shedding;

    public CanopyLeavesBlock(Properties properties, int shedding) {
        super(properties);
        this.shedding = shedding;
    }

    @Override
    public boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        return adjacent.is(this) || super.skipRendering(state, adjacent, side);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (random.nextInt(shedding) == 0 && level.getBlockState(pos.below()).isAir()) {
            level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, state), pos.getX() + random.nextDouble(),
                    pos.getY() - 0.05, pos.getZ() + random.nextDouble(), 0.0, 0.0, 0.0);
        }
    }

    @Override
    public int flammability() {
        return 60;
    }

    @Override
    public int spread() {
        return 30;
    }
}
