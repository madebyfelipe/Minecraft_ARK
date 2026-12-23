package dev.madebyfelipe.iceagesurvival.species;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.util.StringRepresentable;

/**
 * Características físicas de uma espécie.
 *
 * @param knockbackResistance de 0 a 1; espécies maiores que o jogador usam 1 (um golpe não as arremessa)
 * @param stepHeight          altura que sobe sem pular, em blocos; animais grandes usam 1 ou mais
 * @param breaksLeaves        atravessa copas de árvore destruindo as folhas, em vez de ficar presa
 * @param plowHardness        ao esbarrar, quebra blocos da superfície da tag {@code iceagesurvival:plowable}
 *                            (troncos, folhas, plantas, neve) com dureza até este valor; 0 = não quebra.
 *                            É o que impede os grandes predadores de ficarem presos no mato
 * @param amphibious          vive na beira d'água (Baryonyx): não se afoga, não evita a água no caminho nem no
 *                            passeio (prefere a beira e o raso), persegue presa dentro dela, nada baixo e, ferido,
 *                            foge para a água. O oposto do {@code behavior.fears_water}
 * @param swimSpeed           velocidade na água, em metros por segundo; 0 = a de qualquer bicho de terra
 * @param breaks              o que a criatura selvagem adulta quebra ({@code body.breaks}, D44): {@code none},
 *                            {@code plants} (folhas e plantas, ao esbarrar) ou {@code wood} (também madeira, a golpes,
 *                            para alcançar o alvo). Sem o campo vale o legado {@code breaks_leaves}
 *                            ({@code plants} ou {@code none}). Pedra, nenhuma
 * @param giant               gigante na quebra ({@code body.giant}): derruba madeira com menos golpes e o tronco de
 *                            árvore cai ao esbarrar
 */
public record BodyProfile(double knockbackResistance, double stepHeight, boolean breaksLeaves, float plowHardness,
                          boolean amphibious, double swimSpeed,
                          Optional<Breaks> breaks, boolean giant) {
    public static final BodyProfile DEFAULT = new BodyProfile(0.0, 0.6, false, 0.0F, false, 0.0,
            Optional.empty(), false);

    /** O que a criatura quebra: nada, só folhas e plantas, ou também madeira. */
    public enum Breaks implements StringRepresentable {
        NONE("none"),
        PLANTS("plants"),
        WOOD("wood");

        public static final Codec<Breaks> CODEC = StringRepresentable.fromEnum(Breaks::values);
        private final String id;

        Breaks(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    /** O que quebra, valendo o {@code breaks_leaves} legado quando {@code breaks} falta. */
    public Breaks breakLevel() {
        return breaks.orElse(breaksLeaves ? Breaks.PLANTS : Breaks.NONE);
    }

    /** Atravessa folhas e plantas quebrando ({@code plants} ou {@code wood}). */
    public boolean breaksPlants() {
        return breakLevel() != Breaks.NONE;
    }

    public static final Codec<BodyProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0, 1).optionalFieldOf("knockback_resistance", DEFAULT.knockbackResistance())
                    .forGetter(BodyProfile::knockbackResistance),
            Codec.doubleRange(0, 10).optionalFieldOf("step_height", DEFAULT.stepHeight())
                    .forGetter(BodyProfile::stepHeight),
            Codec.BOOL.optionalFieldOf("breaks_leaves", DEFAULT.breaksLeaves()).forGetter(BodyProfile::breaksLeaves),
            Codec.floatRange(0, 50).optionalFieldOf("plow_hardness", DEFAULT.plowHardness())
                    .forGetter(BodyProfile::plowHardness),
            Codec.BOOL.optionalFieldOf("amphibious", DEFAULT.amphibious()).forGetter(BodyProfile::amphibious),
            Codec.doubleRange(0, 20).optionalFieldOf("swim_speed", DEFAULT.swimSpeed())
                    .forGetter(BodyProfile::swimSpeed),
            Breaks.CODEC.optionalFieldOf("breaks").forGetter(BodyProfile::breaks),
            Codec.BOOL.optionalFieldOf("giant", false).forGetter(BodyProfile::giant)
    ).apply(instance, BodyProfile::new));
}
