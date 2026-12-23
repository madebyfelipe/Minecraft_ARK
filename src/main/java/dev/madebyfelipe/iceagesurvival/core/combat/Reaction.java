package dev.madebyfelipe.iceagesurvival.core.combat;

/** Como o corpo reage a um golpe recebido: quanto cambaleia e quanto da postura perde. */
public final class Reaction {
    private static final int MIN_STAGGER = 6;
    private static final int MAX_STAGGER = 26;

    private Reaction() {
    }

    /**
     * Ticks cambaleando; 0 se o golpe não chega ao limiar da espécie.
     *
     * @param damageFraction dano ÷ vida máxima
     * @param threshold      menor fração que interrompe a espécie; 0 = nunca
     */
    public static int staggerTicks(double damageFraction, double threshold) {
        if (threshold <= 0.0 || damageFraction < threshold) {
            return 0;
        }
        return (int) Math.min(MAX_STAGGER, MIN_STAGGER + 10.0 * (damageFraction / threshold - 1.0));
    }

    /**
     * Fração da postura que um golpe tira. O fator diz quanto o golpe desequilibra em relação ao que fere: com 1,8 a
     * postura quebra quando a criatura ainda tem 44% da vida; com 1,0, só morrendo.
     */
    public static double postureLoss(double damageFraction, double factor) {
        return Math.max(0.0, damageFraction) * Math.max(0.0, factor);
    }
}
