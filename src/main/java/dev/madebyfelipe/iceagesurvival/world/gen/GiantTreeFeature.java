package dev.madebyfelipe.iceagesurvival.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.madebyfelipe.iceagesurvival.core.flora.TreePlan;
import dev.madebyfelipe.iceagesurvival.core.flora.TreeShape;
import dev.madebyfelipe.iceagesurvival.nature.block.ColumnPlantBlock;
import dev.madebyfelipe.iceagesurvival.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Planta no mundo uma árvore desenhada por {@link TreeShape}: escolhe a altura, desce as raízes até o chão firme e
 * pendura o que vive nela (cipó, líquen, joelhos, folhas caídas).
 */
public class GiantTreeFeature extends Feature<GiantTreeFeature.Config> {
    private static final Codec<TreeShape> SHAPE = Codec.STRING.xmap(name -> TreeShape.valueOf(name.toUpperCase(Locale.ROOT)),
            shape -> shape.name().toLowerCase(Locale.ROOT));
    /** Até onde uma raiz desce num barranco; passando disso, a árvore não fica ali. */
    private static final int DEEPEST_ROOT = 7;

    /** O que cresce em volta e em cima da árvore; tudo opcional. */
    public record Extras(float vines, Optional<BlockState> hanging, float hangingChance, Optional<BlockState> carpet,
                         int carpetRadius, Optional<BlockState> knee, int knees) {
        static final Extras NONE = new Extras(0, Optional.empty(), 0, Optional.empty(), 0, Optional.empty(), 0);
        static final Codec<Extras> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(0, 1).optionalFieldOf("vines", 0.0F).forGetter(Extras::vines),
                BlockState.CODEC.optionalFieldOf("hanging").forGetter(Extras::hanging),
                Codec.floatRange(0, 1).optionalFieldOf("hanging_chance", 0.0F).forGetter(Extras::hangingChance),
                BlockState.CODEC.optionalFieldOf("carpet").forGetter(Extras::carpet),
                Codec.intRange(0, 12).optionalFieldOf("carpet_radius", 6).forGetter(Extras::carpetRadius),
                BlockState.CODEC.optionalFieldOf("knee").forGetter(Extras::knee),
                Codec.intRange(0, 32).optionalFieldOf("knees", 0).forGetter(Extras::knees)
        ).apply(instance, Extras::new));
    }

    /** @param maxWater profundidade da água em que ela ainda cresce (0 = só no seco) */
    public record Config(TreeShape shape, IntProvider height, BlockState log, BlockState wood, Optional<BlockState> leaves,
                         int maxWater, Extras extras) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                SHAPE.fieldOf("shape").forGetter(Config::shape),
                IntProvider.codec(3, 72).fieldOf("height").forGetter(Config::height),
                BlockState.CODEC.fieldOf("log").forGetter(Config::log),
                BlockState.CODEC.fieldOf("wood").forGetter(Config::wood),
                BlockState.CODEC.optionalFieldOf("leaves").forGetter(Config::leaves),
                Codec.intRange(0, 8).optionalFieldOf("max_water", 0).forGetter(Config::maxWater),
                Extras.CODEC.optionalFieldOf("extras", Extras.NONE).forGetter(Config::extras)
        ).apply(instance, Config::new));
    }

    public GiantTreeFeature() {
        super(Config.CODEC);
    }

    /** O sorteio do Minecraft com a cara do sorteio do Java, para o desenho não depender do jogo. */
    private record Dice(RandomSource source) implements RandomGenerator {
        @Override
        public long nextLong() {
            return source.nextLong();
        }
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        Config config = context.config();
        BlockPos origin = context.origin();
        if (!standsAt(level, origin, config.maxWater())) {
            return false;
        }
        int height = config.height().sample(random);
        if (origin.getY() + height + 4 >= level.getMaxBuildHeight() || !hasRoom(level, origin, height)) {
            return false;
        }
        TreePlan plan = config.shape().grow(height, new Dice(random));
        List<BlockPos> leaves = new ArrayList<>();
        List<BlockPos> trunk = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        plan.forEach((x, y, z, part) -> {
            pos.setWithOffset(origin, x, y, z);
            if (part < TreePlan.LEAF) {
                BlockState there = level.getBlockState(pos);
                if (!yields(there) && !(y <= 1 && isSoil(there))) {
                    return;
                }
                level.setBlock(pos, trunk(config, part), 19);
                if (part == TreePlan.LOG_Y && y < height * 0.6) {
                    trunk.add(pos.immutable());
                }
                if (y == 0) {
                    root(level, pos.immutable(), trunk(config, TreePlan.LOG_Y));
                }
            } else if (config.leaves().isPresent() && level.getBlockState(pos).isAir()) {
                level.setBlock(pos, config.leaves().get().trySetValue(LeavesBlock.DISTANCE, part - TreePlan.LEAF), 19);
                leaves.add(pos.immutable());
            }
        });
        dress(level, random, config.extras(), origin, trunk, leaves);
        return true;
    }

    private static BlockState trunk(Config config, byte part) {
        return switch (part) {
            case TreePlan.LOG_X -> config.log().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            case TreePlan.LOG_Z -> config.log().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
            case TreePlan.WOOD -> config.wood();
            default -> config.log().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        };
    }

    private static boolean isSoil(BlockState state) {
        return state.is(ModTags.CRETACEOUS_SOIL) || state.is(BlockTags.DIRT);
    }

    /** O que uma árvore empurra ao crescer. */
    private static boolean yields(BlockState state) {
        return state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.is(BlockTags.REPLACEABLE_BY_TREES)
                || state.is(ModTags.UNDERGROWTH) || state.is(BlockTags.SAPLINGS);
    }

    private static boolean standsAt(WorldGenLevel level, BlockPos origin, int maxWater) {
        if (!isSoil(level.getBlockState(origin.below()))) {
            return false;
        }
        return level.getFluidState(origin).isEmpty() || level.getFluidState(origin).is(FluidTags.WATER)
                && level.getFluidState(origin.above(maxWater)).isEmpty();
    }

    /** O fuste precisa subir livre: nunca através do tronco de outra, de uma ruína ou do teto de uma gruta. */
    private static boolean hasRoom(WorldGenLevel level, BlockPos origin, int height) {
        for (int y = 0; y < height; y += y < 8 ? 1 : 3) {
            for (int side = 0; side < 4; side++) {
                BlockPos at = origin.offset(side % 2, y, side / 2);
                BlockState there = level.getBlockState(at);
                if (!yields(there) && !(y == 0 && isSoil(there))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void root(WorldGenLevel level, BlockPos foot, BlockState log) {
        for (int depth = 1; depth <= DEEPEST_ROOT; depth++) {
            BlockPos at = foot.below(depth);
            if (!yields(level.getBlockState(at))) {
                return;
            }
            level.setBlock(at, log, 19);
        }
    }

    private static void dress(WorldGenLevel level, RandomSource random, Extras extras, BlockPos origin, List<BlockPos> trunk,
                              List<BlockPos> leaves) {
        if (extras.vines() > 0) {
            for (BlockPos bark : trunk) {
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockPos at = bark.relative(side);
                    if (random.nextFloat() < extras.vines() && level.getBlockState(at).isAir()) {
                        level.setBlock(at, Blocks.VINE.defaultBlockState()
                                .setValue(VineBlock.getPropertyForFace(side.getOpposite()), true), 19);
                    }
                }
            }
        }
        extras.hanging().ifPresent(state -> {
            for (BlockPos leaf : leaves) {
                if (random.nextFloat() >= extras.hangingChance()) {
                    continue;
                }
                int length = 1 + random.nextInt(4);
                BlockPos at = leaf.below();
                while (length-- > 0 && level.getBlockState(at).isAir()) {
                    boolean tip = length == 0 || !level.getBlockState(at.below()).isAir();
                    level.setBlock(at, state.trySetValue(ColumnPlantBlock.TIP, tip), 19);
                    if (tip) {
                        break;
                    }
                    at = at.below();
                }
            }
        });
        extras.carpet().ifPresent(state -> {
            int radius = extras.carpetRadius();
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    double away = Math.sqrt(x * x + z * z) / (radius + 0.5);
                    if (random.nextDouble() > 0.85 - away * 0.75) {
                        continue;
                    }
                    BlockPos at = surface(level, origin.offset(x, 0, z));
                    if (at != null && level.getBlockState(at).isAir() && level.getFluidState(at.below()).isEmpty()
                            && isSoil(level.getBlockState(at.below()))) {
                        level.setBlock(at, state, 19);
                    }
                }
            }
        });
        extras.knee().ifPresent(state -> {
            for (int i = 0; i < extras.knees(); i++) {
                double azimuth = random.nextDouble() * Math.PI * 2;
                double away = 3.0 + random.nextDouble() * 4.5;
                BlockPos at = floor(level, origin.offset((int) Math.round(Math.sin(azimuth) * away), 0,
                        (int) Math.round(Math.cos(azimuth) * away)));
                if (at == null || !isSoil(level.getBlockState(at.below()))) {
                    continue;
                }
                boolean wet = level.getFluidState(at).is(FluidTags.WATER);
                if (wet || level.getBlockState(at).canBeReplaced()) {
                    level.setBlock(at, state.trySetValue(BlockStateProperties.WATERLOGGED, wet), 19);
                }
            }
        });
    }

    /** O primeiro bloco livre em cima do chão, perto desta altura. */
    private static BlockPos surface(WorldGenLevel level, BlockPos near) {
        for (int y = 4; y >= -4; y--) {
            BlockPos at = near.above(y);
            if (level.getBlockState(at).isAir() && !level.getBlockState(at.below()).isAir()) {
                return at;
            }
        }
        return null;
    }

    /** O fundo, contando a água como livre. */
    private static BlockPos floor(WorldGenLevel level, BlockPos near) {
        for (int y = 3; y >= -5; y--) {
            BlockPos at = near.above(y);
            if (level.getBlockState(at).canBeReplaced() && !level.getBlockState(at.below()).canBeReplaced()) {
                return at;
            }
        }
        return null;
    }
}
