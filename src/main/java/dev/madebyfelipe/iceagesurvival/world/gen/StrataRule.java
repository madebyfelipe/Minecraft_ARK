package dev.madebyfelipe.iceagesurvival.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraftforge.registries.DeferredRegister;

/**
 * Regras de superfície próprias, para o relevo do Cretáceo ({@code noise_settings}): as camadas de rocha que aparecem em
 * todo barranco e a mistura de blocos do chão.
 */
public final class StrataRule extends SurfaceRules {
    public static final DeferredRegister<Codec<? extends SurfaceRules.RuleSource>> RULES =
            DeferredRegister.create(Registries.MATERIAL_RULE, IceAgeSurvival.MODID);
    private static final SimplexNoise FOLDS = new SimplexNoise(new WorldgenRandom(new LegacyRandomSource(6612L)));

    static {
        RULES.register("strata", () -> Strata.CODEC.codec());
        RULES.register("scatter", () -> Scatter.CODEC.codec());
    }

    private StrataRule() {
    }

    /** Uma camada: o bloco e quantos blocos ela tem de espessura. */
    public record Bed(BlockState state, int thickness) {
        static final Codec<Bed> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockState.CODEC.fieldOf("state").forGetter(Bed::state),
                Codec.intRange(1, 32).fieldOf("thickness").forGetter(Bed::thickness)
        ).apply(instance, Bed::new));
    }

    /**
     * Camadas empilhadas que se repetem para cima. {@code warp}: quantos blocos elas ondulam; é a mesma onda para todo
     * bioma, então uma faixa atravessa o vale e reaparece do outro lado.
     */
    public record Strata(List<Bed> beds, float warp) implements SurfaceRules.RuleSource {
        static final KeyDispatchDataCodec<Strata> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(
                instance -> instance.group(
                        Bed.CODEC.listOf().fieldOf("beds").forGetter(Strata::beds),
                        Codec.floatRange(0, 32).optionalFieldOf("warp", 6.0F).forGetter(Strata::warp)
                ).apply(instance, Strata::new)));

        @Override
        public KeyDispatchDataCodec<? extends SurfaceRules.RuleSource> codec() {
            return CODEC;
        }

        @Override
        public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
            List<BlockState> column = new ArrayList<>();
            for (Bed bed : beds) {
                for (int i = 0; i < bed.thickness(); i++) {
                    column.add(bed.state());
                }
            }
            BlockState[] states = column.toArray(BlockState[]::new);
            return new SurfaceRules.SurfaceRule() {
                private int lastX = Integer.MIN_VALUE;
                private int lastZ = Integer.MIN_VALUE;
                private int shift;

                @Override
                public BlockState tryApply(int x, int y, int z) {
                    if (x != lastX || z != lastZ) {
                        lastX = x;
                        lastZ = z;
                        shift = (int) Math.round(warp * FOLDS.getValue(x / 260.0, z / 260.0)
                                + warp * 0.18 * FOLDS.getValue(x / 34.0, z / 34.0));
                    }
                    return states[Math.floorMod(y + shift, states.length)];
                }
            };
        }
    }

    /** Sorteia o bloco por posição, com pesos: chão de cinza, basalto e escória misturados. */
    public record Scatter(List<Bed> entries) implements SurfaceRules.RuleSource {
        static final KeyDispatchDataCodec<Scatter> CODEC = KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(
                instance -> instance.group(Bed.CODEC.listOf().fieldOf("entries").forGetter(Scatter::entries))
                        .apply(instance, Scatter::new)));

        @Override
        public KeyDispatchDataCodec<? extends SurfaceRules.RuleSource> codec() {
            return CODEC;
        }

        @Override
        public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
            int total = entries.stream().mapToInt(Bed::thickness).sum();
            return (x, y, z) -> {
                int pick = (int) Math.floorMod(Mth.getSeed(x, y, z) >> 8, (long) total);
                for (Bed entry : entries) {
                    pick -= entry.thickness();
                    if (pick < 0) {
                        return entry.state();
                    }
                }
                return entries.get(0).state();
            };
        }
    }
}
