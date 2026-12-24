package dev.madebyfelipe.iceagesurvival.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.madebyfelipe.iceagesurvival.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/** Um caule com uma coroa de frondes em cima: samambaia arbórea e cicadácea. */
public class StemPlantFeature extends Feature<StemPlantFeature.Config> {
    public record Config(BlockState stem, BlockState crown, IntProvider height) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockState.CODEC.fieldOf("stem").forGetter(Config::stem),
                BlockState.CODEC.fieldOf("crown").forGetter(Config::crown),
                IntProvider.codec(0, 12).fieldOf("height").forGetter(Config::height)
        ).apply(instance, Config::new));
    }

    public StemPlantFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        int height = context.config().height().sample(context.random());
        if (!level.getBlockState(origin.below()).is(ModTags.CRETACEOUS_SOIL) || !level.getFluidState(origin).isEmpty()) {
            return false;
        }
        for (int y = 0; y <= height; y++) {
            if (!level.getBlockState(origin.above(y)).canBeReplaced()) {
                return false;
            }
        }
        for (int y = 0; y < height; y++) {
            level.setBlock(origin.above(y), context.config().stem(), 2);
        }
        level.setBlock(origin.above(height), context.config().crown(), 2);
        return true;
    }
}
