package dev.madebyfelipe.iceagesurvival.core.hud;

/**
 * O corpo do sobrevivente em números: o estado dele e o ritmo do coração. Só contas, sem nada do Minecraft.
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

    /** Batimentos por minuto: o coração dispara com a perda de vida. */
    public static double beatsPerMinute(double healthFraction) {
        double lost = 1.0 - clamp(healthFraction);
        return RESTING_RATE + (DYING_RATE - RESTING_RATE) * lost * lost;
    }

    /** Força do pulso (0 a 1) numa fase do batimento: sobe de uma vez no pico e some devagar. */
    public static double beat(double phase) {
        double since = phase - 0.35 - Math.floor(phase - 0.35);
        return Math.exp(-since * 5.0);
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
