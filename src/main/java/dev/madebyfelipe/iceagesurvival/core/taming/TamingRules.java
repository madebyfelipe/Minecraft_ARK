package dev.madebyfelipe.iceagesurvival.core.taming;

/** Fórmulas da postura (o que o código chama de torpor) e da recompensa da captura. */
public final class TamingRules {
    /** Sem apanhar por este tempo, a criatura começa a recuperar a postura. */
    public static final int RECOVERY_DELAY_TICKS = 100;
    /** Da postura quase quebrada até inteira, sem apanhar. */
    public static final double RECOVERY_SECONDS = 40.0;
    /** Presa na rede, ela se levanta a este tanto do ritmo normal. */
    public static final double NETTED_FRACTION = 0.3;

    private TamingRules() {
    }

    /** Postura recuperada por segundo de pé; 0 enquanto o último golpe ainda pesa. */
    public static double recoveryPerSecond(double max, long ticksSinceHit) {
        return ticksSinceHit < RECOVERY_DELAY_TICKS ? 0.0 : Math.max(0.0, max) / RECOVERY_SECONDS;
    }

    /** Postura recuperada por segundo no chão: solta, levanta em {@code windowSeconds}. */
    public static double risePerSecond(double max, double windowSeconds, boolean netted) {
        return Math.max(0.0, max) / Math.max(1.0, windowSeconds) * (netted ? NETTED_FRACTION : 1.0);
    }

    /** Pontos de atributo extras que a criatura ganha ao ser capturada. */
    public static int bonusPoints(int level, double maxFractionOfLevel, double effectiveness) {
        return (int) Math.floor(level * maxFractionOfLevel * Math.max(0.0, Math.min(1.0, effectiveness)));
    }
}
