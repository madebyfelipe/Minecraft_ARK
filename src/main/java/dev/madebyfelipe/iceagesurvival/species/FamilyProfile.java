package dev.madebyfelipe.iceagesurvival.species;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Família no spawn de uma espécie solitária: a maioria nasce sozinha; às vezes uma mãe com
 * filhote; mais raro, o casal com o filhote. Sem filhote, {@code pairChance} de nascer em casal.
 *
 * @param calfChance chance de um adulto selvagem nascer acompanhado de um filhote
 * @param mateChance com filhote, chance de o outro adulto também estar junto
 * @param pairChance sem filhote, chance de nascer junto do parceiro do outro sexo — o casal não
 *                   disputa território, que só acontece entre machos
 * @param youngBand  chance de, em vez do adulto, nascer um bando de 3 a 5 jovens sem adulto nenhum
 * @param youngShare em espécie de grupo, chance de cada membro depois do primeiro nascer jovem
 */
public record FamilyProfile(double calfChance, double mateChance, double pairChance, double youngBand,
                            double youngShare) {
    /** O bando de jovens tem de 3 a 5. */
    public static final int YOUNG_BAND_MIN = 3;
    public static final int YOUNG_BAND_MAX = 5;

    public static final Codec<FamilyProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0, 1).optionalFieldOf("calf_chance", 0.0).forGetter(FamilyProfile::calfChance),
            Codec.doubleRange(0, 1).optionalFieldOf("mate_chance", 0.0).forGetter(FamilyProfile::mateChance),
            Codec.doubleRange(0, 1).optionalFieldOf("pair_chance", 0.0).forGetter(FamilyProfile::pairChance),
            Codec.doubleRange(0, 1).optionalFieldOf("young_band", 0.0).forGetter(FamilyProfile::youngBand),
            Codec.doubleRange(0, 1).optionalFieldOf("young_share", 0.0).forGetter(FamilyProfile::youngShare)
    ).apply(instance, FamilyProfile::new));
}
