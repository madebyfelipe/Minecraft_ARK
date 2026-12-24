package dev.madebyfelipe.iceagesurvival.core.biotech;

/**
 * Colher num animal: primeiro a amostra, com a seringa que todo sobrevivente carrega; depois, com lâmina, a carne e os
 * materiais. Leva alguns segundos de costas para a mata, mais quanto maior o bicho. Só contas (D10).
 */
public final class FieldDressing {
    /** Soltou o botão: em tanto tempo o que já tinha andado se perde. */
    public static final int FORGET_TICKS = 30;
    /** Quem dorme acorda com pressa: a mão vai devagar. */
    public static final double ASLEEP = 1.6;
    /** Quanto a faca de garra adianta o corte. */
    public static final double CLAW_KNIFE = 1.7;
    /** Um corpo ensina um tanto; o animal vivo na rede ensina o dobro, e rende o dobro. */
    public static final int STUDY = 1;
    public static final int CAPTURE = 2;

    private static final double SHORTEST = 28.0;
    private static final double LONGEST = 100.0;
    private static final double CUT = 1.35;

    private FieldDressing() {
    }

    /** Quanto demora a amostra, em ticks. @param mass massa do adulto, em toneladas */
    public static int sampleTicks(double mass) {
        return (int) Math.round(Math.min(LONGEST, SHORTEST + 14.0 * Math.log1p(Math.max(0.0, mass) * 10.0)));
    }

    /** Quanto demora carnear, em ticks. */
    public static int cutTicks(double mass, boolean clawKnife) {
        return (int) Math.round(sampleTicks(mass) * CUT / (clawKnife ? CLAW_KNIFE : 1.0));
    }

    /** Quantas amostras saem: o filhote dá metade, nunca zero. */
    public static int samples(int value, boolean baby, int times) {
        return Math.max(1, baby ? value / 2 : value) * times;
    }
}
