package dev.madebyfelipe.iceagesurvival.core.hud;

/**
 * A leitura do monitor vital: o estado do jogador numa palavra e o traçado do eletrocardiograma. Só contas, sem nada
 * do Minecraft.
 */
public final class Vitals {
    /** Abaixo desta fração da vida, cuidado; abaixo da outra, perigo. */
    public static final double CAUTION_BELOW = 0.65;
    public static final double DANGER_BELOW = 0.30;

    private static final double RESTING_RATE = 62.0;
    private static final double DYING_RATE = 148.0;

    public enum Condition {
        FINE, CAUTION, DANGER, DEAD
    }

    private Vitals() {
    }

    public static Condition condition(double healthFraction) {
        if (healthFraction <= 0.0) {
            return Condition.DEAD;
        }
        if (healthFraction < DANGER_BELOW) {
            return Condition.DANGER;
        }
        return healthFraction < CAUTION_BELOW ? Condition.CAUTION : Condition.FINE;
    }

    /** Batimentos por minuto: o coração dispara com a perda de vida e com predador no encalço. */
    public static double beatsPerMinute(double healthFraction, boolean hunted) {
        double lost = 1.0 - clamp(healthFraction);
        return RESTING_RATE + (DYING_RATE - RESTING_RATE) * lost * lost + (hunted ? 22.0 : 0.0);
    }

    /**
     * Altura do traçado numa fase do batimento (0 a 1), de −0,35 a 1: onda P, complexo QRS e onda T.
     */
    public static double trace(double phase) {
        double t = phase - Math.floor(phase);
        return bump(t, 0.18, 0.045, 0.14)
                - bump(t, 0.315, 0.016, 0.22)
                + bump(t, 0.35, 0.020, 1.0)
                - bump(t, 0.39, 0.020, 0.34)
                + bump(t, 0.60, 0.070, 0.24);
    }

    /** Força do pulso (0 a 1) numa fase do batimento: sobe de uma vez no pico e some devagar. */
    public static double beat(double phase) {
        double since = phase - 0.35 - Math.floor(phase - 0.35);
        return Math.exp(-since * 5.0);
    }

    private static double bump(double t, double center, double width, double height) {
        double d = (t - center) / width;
        return height * Math.exp(-d * d / 2.0);
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
