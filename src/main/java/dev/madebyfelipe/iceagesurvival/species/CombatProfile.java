package dev.madebyfelipe.iceagesurvival.species;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.madebyfelipe.iceagesurvival.core.combat.StrikeMove;
import java.util.List;
import java.util.Locale;

/**
 * Como a espécie luta. Bloco {@code combat} do JSON; ausente = o golpe simples de encostar e morder.
 *
 * @param attacksOnSight ataca o jogador que vê, com fome ou sem
 * @param flinch         dano ÷ vida máxima que a faz cambalear e perder o golpe; 0 = nada a interrompe
 * @param attackers      quantos do bando investem ao mesmo tempo contra um jogador ou uma criatura dele
 * @param ring           a que distância do alvo os outros esperam, em blocos
 * @param disengage      selvagem, chance de abrir distância depois de um golpe que acertou: morde e recua
 * @param moves          os golpes
 */
public record CombatProfile(boolean attacksOnSight, double flinch, int attackers, double ring, double disengage,
                            List<StrikeMove> moves) {
    private static final Codec<StrikeMove.Shape> SHAPE_CODEC = Codec.STRING.comapFlatMap(id -> {
        for (StrikeMove.Shape shape : StrikeMove.Shape.values()) {
            if (shape.name().equalsIgnoreCase(id)) {
                return DataResult.success(shape);
            }
        }
        return DataResult.error(() -> "Forma de golpe desconhecida: " + id);
    }, shape -> shape.name().toLowerCase(Locale.ROOT));

    /** O impulso do golpe e o que ele faz em quem é atingido. */
    private record Impact(double damage, double speed, double lift, double knockback, boolean knockdown) {
        static final Impact PLAIN = new Impact(1.0, 0.0, 0.0, 0.0, false);
        static final Codec<Impact> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.doubleRange(0, 10).optionalFieldOf("damage", 1.0).forGetter(Impact::damage),
                Codec.doubleRange(0, 3).optionalFieldOf("speed", 0.0).forGetter(Impact::speed),
                Codec.doubleRange(0, 2).optionalFieldOf("lift", 0.0).forGetter(Impact::lift),
                Codec.doubleRange(0, 5).optionalFieldOf("knockback", 0.0).forGetter(Impact::knockback),
                Codec.BOOL.optionalFieldOf("knockdown", false).forGetter(Impact::knockdown)
        ).apply(instance, Impact::new));
    }

    private static final Codec<StrikeMove> MOVE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(StrikeMove::id),
            SHAPE_CODEC.fieldOf("shape").forGetter(StrikeMove::shape),
            Codec.doubleRange(0, 32).optionalFieldOf("min_range", 0.0).forGetter(StrikeMove::minRange),
            Codec.doubleRange(0, 32).fieldOf("reach").forGetter(StrikeMove::reach),
            Codec.doubleRange(1, 360).optionalFieldOf("arc", 100.0).forGetter(StrikeMove::arc),
            Codec.intRange(0, 100).fieldOf("windup").forGetter(StrikeMove::windup),
            Codec.intRange(1, 100).optionalFieldOf("active", 2).forGetter(StrikeMove::active),
            Codec.intRange(0, 100).fieldOf("recovery").forGetter(StrikeMove::recovery),
            Codec.intRange(0, 1200).optionalFieldOf("cooldown", 10).forGetter(StrikeMove::cooldown),
            Impact.CODEC.optionalFieldOf("impact", Impact.PLAIN).forGetter(move -> new Impact(move.damage(), move.speed(),
                    move.lift(), move.knockback(), move.knockdown())),
            Codec.doubleRange(0, 100).optionalFieldOf("weight", 1.0).forGetter(StrikeMove::weight)
    ).apply(instance, (id, shape, minRange, reach, arc, windup, active, recovery, cooldown, impact, weight) ->
            new StrikeMove(id, shape, minRange, reach, arc, windup, active, recovery, cooldown, impact.damage(),
                    impact.speed(), impact.lift(), impact.knockback(), impact.knockdown(), weight)));

    public static final Codec<CombatProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("attacks_on_sight", false).forGetter(CombatProfile::attacksOnSight),
            Codec.doubleRange(0, 1).optionalFieldOf("flinch", 0.15).forGetter(CombatProfile::flinch),
            Codec.intRange(1, 8).optionalFieldOf("attackers", 1).forGetter(CombatProfile::attackers),
            Codec.doubleRange(1, 24).optionalFieldOf("ring", 6.0).forGetter(CombatProfile::ring),
            Codec.doubleRange(0, 1).optionalFieldOf("disengage", 0.0).forGetter(CombatProfile::disengage),
            MOVE_CODEC.listOf().fieldOf("moves").forGetter(CombatProfile::moves)
    ).apply(instance, CombatProfile::new));
}
