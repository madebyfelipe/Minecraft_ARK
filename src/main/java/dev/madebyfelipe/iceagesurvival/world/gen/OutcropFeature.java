package dev.madebyfelipe.iceagesurvival.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.madebyfelipe.iceagesurvival.registry.ModTags;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Um afloramento: a rocha das camadas de baixo que a chuva deixou de fora, em degraus, mais larga que alta. Quebra a
 * planície e dá de onde olhar — e atrás de que se esconder.
 */
public class OutcropFeature extends Feature<OutcropFeature.Config> {
    /** @param layers as camadas, de baixo para cima; repetem se ele for mais alto */
    public record Config(List<BlockState> layers, IntProvider radius, float flatness) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockState.CODEC.listOf().fieldOf("layers").forGetter(Config::layers),
                IntProvider.codec(1, 10).fieldOf("radius").forGetter(Config::radius),
                Codec.floatRange(0.2F, 2.0F).optionalFieldOf("flatness", 0.6F).forGetter(Config::flatness)
        ).apply(instance, Config::new));
    }

    public OutcropFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        Config config = context.config();
        BlockPos origin = context.origin();
        if (!level.getBlockState(origin.below()).is(ModTags.CRETACEOUS_SOIL)) {
            return false;
        }
        int radius = config.radius().sample(random);
        double stretch = 0.7 + random.nextDouble() * 0.6;
        double turn = random.nextDouble() * Math.PI;
        int height = Math.max(1, Math.round(radius * config.flatness()));
        for (int y = -3; y <= height; y++) {
            // Cada degrau encolhe de uma vez, como camada que quebra na borda.
            double step = y <= 0 ? 1.0 : 1.0 - 0.75 * Mth.square((double) (y / 2 * 2) / (height + 1));
            for (int x = -radius - 1; x <= radius + 1; x++) {
                for (int z = -radius - 1; z <= radius + 1; z++) {
                    double u = (x * Math.cos(turn) + z * Math.sin(turn)) / stretch;
                    double v = (z * Math.cos(turn) - x * Math.sin(turn)) * stretch;
                    double ragged = 0.18 * Math.sin(x * 1.7 + z * 0.9 + turn * 5) + 0.10 * Math.sin(z * 2.3 - y);
                    if (Math.sqrt(u * u + v * v) / (radius * step + 0.4) + ragged > 1.0) {
                        continue;
                    }
                    BlockPos at = origin.offset(x, y, z);
                    BlockState there = level.getBlockState(at);
                    if (there.canBeReplaced() || there.is(ModTags.CRETACEOUS_SOIL)) {
                        level.setBlock(at, config.layers().get(Math.floorMod(y + 3, config.layers().size())), 2);
                    }
                }
            }
        }
        return true;
    }
}
