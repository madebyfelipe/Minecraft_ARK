package dev.madebyfelipe.iceagesurvival.core.taming;

/**
 * A captura em curso de uma criatura caída: as redes que a prendem, quanto falta e o quanto ela apanhou no chão.
 *
 * <p>A captura anda sozinha enquanto quem a prendeu está por perto; segurando o cabo, anda em dobro e a criatura não
 * recupera terreno quando se debate — mas quem segura não atira.
 */
public final class CaptureHold {
    /** Mais redes que isto não ajudam. */
    public static final int MAX_NETS = 3;
    /** Quanto cada rede além da primeira acelera a captura. */
    private static final double NET_BONUS = 0.35;
    /** Segurar o cabo dobra o ritmo. */
    private static final double HOLD_MULTIPLIER = 2.0;
    /** Longe de quem a prendeu, a criatura vai se soltando a esta fração do ritmo. */
    private static final double LOOSEN_FRACTION = 0.5;
    /** O que cada repelão desfaz da captura, sem ninguém no cabo. */
    public static final double STRUGGLE_LOSS = 0.08;
    /** Uma criatura quase morta se rende neste tanto do tempo de uma sã. */
    private static final double WEAKEST_FRACTION = 0.35;
    private static final double PER_LEVEL = 0.01;

    private int nets;
    private double progress;
    private double damageFraction;

    public CaptureHold() {
    }

    public CaptureHold(int nets, double progress, double damageFraction) {
        this.nets = Math.max(0, Math.min(MAX_NETS, nets));
        this.progress = clamp(progress);
        this.damageFraction = Math.max(0.0, damageFraction);
    }

    /**
     * Segundos para prender de vez, com uma rede e sem segurar o cabo.
     *
     * @param base           segundos da espécie, no nível 1 e com a vida cheia
     * @param healthFraction vida atual ÷ máxima: enfraquecida, ela cede mais rápido
     */
    public static double secondsRequired(double base, int level, double healthFraction) {
        return base * (1.0 + PER_LEVEL * (Math.max(1, level) - 1))
                * (WEAKEST_FRACTION + (1.0 - WEAKEST_FRACTION) * clamp(healthFraction));
    }

    /** @return se a rede somou */
    public boolean addNet() {
        if (nets >= MAX_NETS) {
            return false;
        }
        nets++;
        return true;
    }

    /** Um tick de captura; devolve se ela se completou. */
    public boolean tick(double secondsRequired, boolean captorNear, boolean held) {
        if (nets == 0) {
            return false;
        }
        double step = 1.0 / Math.max(1.0, secondsRequired * 20.0);
        if (!captorNear) {
            progress = clamp(progress - step * LOOSEN_FRACTION);
            return false;
        }
        progress = clamp(progress + step * (1.0 + NET_BONUS * (nets - 1)) * (held ? HOLD_MULTIPLIER : 1.0));
        return progress >= 1.0;
    }

    /** A criatura se debate; com alguém no cabo, não ganha nada. */
    public void struggle(boolean held) {
        if (!held) {
            progress = clamp(progress - STRUGGLE_LOSS);
        }
    }

    /** Dano sofrido no chão, como fração da vida máxima: estraga o vínculo. */
    public void recordDamage(double fractionOfMaxHealth) {
        damageFraction += Math.max(0.0, fractionOfMaxHealth);
    }

    /** De 0 a 1: 1 = capturada sem apanhar caída. */
    public double effectiveness() {
        return 1.0 - Math.min(1.0, damageFraction);
    }

    public boolean netted() {
        return nets > 0;
    }

    public int nets() {
        return nets;
    }

    public double progress() {
        return progress;
    }

    public double damageFraction() {
        return damageFraction;
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
