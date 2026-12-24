package dev.madebyfelipe.iceagesurvival.entity;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** O sangue: é ele, e não uma marca na tela, que diz a quem atirou que acertou, e onde. */
public final class Blood {
    private static final ParticleOptions DROP =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHER_WART_BLOCK.defaultBlockState());

    private Blood() {
    }

    /** A saída do tiro: a maior parte segue a bala, um pouco volta para quem atirou. */
    public static void spray(Level level, Vec3 at, Vec3 direction, int drops) {
        RandomSource random = level.random;
        for (int i = 0; i < drops; i++) {
            boolean back = i % 3 == 0;
            double push = back ? -1.2 : 2.5 + random.nextDouble() * 2.5;
            level.addParticle(DROP, at.x, at.y, at.z,
                    direction.x * push + random.nextGaussian() * 0.7,
                    direction.y * push + 0.6 + random.nextDouble() * 0.8,
                    direction.z * push + random.nextGaussian() * 0.7);
        }
    }

    /** Mão no corte: sai do servidor, para todos verem. */
    public static void spill(net.minecraft.server.level.ServerLevel level, Vec3 at, int drops, double around) {
        level.sendParticles(DROP, at.x, at.y, at.z, drops, around, around * 0.4, around, 0.05);
    }

    /** Um pingo de quem anda ferido. */
    public static void drip(Level level, Vec3 at) {
        level.addParticle(DROP, at.x, at.y, at.z, 0.0, 0.0, 0.0);
    }
}
