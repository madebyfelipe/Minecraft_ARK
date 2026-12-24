package dev.madebyfelipe.iceagesurvival.core.biotech;

/**
 * O rastreador de movimento: sente quem se mexe à volta, a qualquer altura, e não vê quem fica parado. O bipe aperta
 * conforme o mais perto chega. Só contas (D10).
 */
public final class MotionSense {
    public static final double RANGE = 40.0;
    /** Menos que isto por tick é ficar parado: quem espreita devagar quase não aparece. */
    public static final double STILL = 0.035;
    /** Uma varredura a cada tanto, e quanto o ponto demora a apagar. */
    public static final int SWEEP_TICKS = 20;
    public static final int FADE_TICKS = 30;

    private static final int SLOWEST = 34;
    private static final int FASTEST = 5;

    private MotionSense() {
    }

    public static boolean senses(double distance, double step) {
        return distance <= RANGE && step >= STILL;
    }

    /** De quantos em quantos ticks ele apita, com o mais próximo a esta distância. */
    public static int beepInterval(double nearest) {
        double near = Math.max(0.0, Math.min(1.0, nearest / RANGE));
        return (int) Math.round(FASTEST + (SLOWEST - FASTEST) * near);
    }

    /** O tom sobe quando ele está em cima. */
    public static double beepPitch(double nearest) {
        return 1.35 - 0.5 * Math.max(0.0, Math.min(1.0, nearest / RANGE));
    }

    /**
     * Onde um ponto cai na tela, de −1 a 1: {@code x} à direita de quem segura, {@code y} à frente.
     *
     * @param yaw a guinada de quem segura, em graus, como o Minecraft a conta (0 é o sul)
     */
    public static double[] onScreen(double dx, double dz, double yaw) {
        double angle = Math.toRadians(yaw);
        double ahead = -Math.sin(angle) * dx + Math.cos(angle) * dz;
        double right = -Math.cos(angle) * dx - Math.sin(angle) * dz;
        return new double[] {right / RANGE, ahead / RANGE};
    }
}
