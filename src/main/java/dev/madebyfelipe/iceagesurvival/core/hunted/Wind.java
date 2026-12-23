package dev.madebyfelipe.iceagesurvival.core.hunted;

/**
 * O vento, igual para o servidor e para quem olha as folhas: sai só do relógio do mundo. Gira devagar, muda de rumo de
 * verdade a cada poucos minutos e aperta na tempestade. Sem classes do Minecraft (D10).
 */
public final class Wind {
    /** Tempo entre dois rumos sorteados, em ticks (6 minutos). */
    private static final long SHIFT = 7200;
    private static final double CALMEST = 0.25;
    private static final double STORM = 0.35;

    private Wind() {
    }

    /** Para onde o vento sopra, em graus de giro do Minecraft (0 = sul, 90 = oeste). */
    public static double heading(long gameTime) {
        long step = Math.floorDiv(gameTime, SHIFT);
        double t = smooth(Math.floorMod(gameTime, SHIFT) / (double) SHIFT);
        double from = 360.0 * noise(step, 17);
        double turn = wrap(360.0 * noise(step + 1, 17) - from);
        // Por cima da virada longa, um vaivém curto.
        return wrap(from + turn * t + 12.0 * Math.sin(gameTime / 190.0));
    }

    /** Força, de 0,25 (calmaria) a 1. */
    public static double strength(long gameTime, boolean storm) {
        long step = Math.floorDiv(gameTime, SHIFT / 2);
        double t = smooth(Math.floorMod(gameTime, SHIFT / 2) / (SHIFT / 2.0));
        double base = noise(step, 91) * (1.0 - t) + noise(step + 1, 91) * t;
        return Math.min(1.0, CALMEST + (1.0 - CALMEST) * base + (storm ? STORM : 0.0));
    }

    /**
     * Cosseno do ângulo entre o vento e o caminho da presa até o caçador: 1 com o caçador a sotavento (o cheiro vai
     * direto nele), −1 com ele a barlavento.
     */
    public static double downwind(double heading, double dx, double dz) {
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-6) {
            return 1.0;
        }
        double radians = Math.toRadians(heading);
        return (-Math.sin(radians) * dx + Math.cos(radians) * dz) / length;
    }

    private static double smooth(double t) {
        return t * t * (3.0 - 2.0 * t);
    }

    static double wrap(double degrees) {
        double wrapped = degrees % 360.0;
        return wrapped >= 180.0 ? wrapped - 360.0 : wrapped < -180.0 ? wrapped + 360.0 : wrapped;
    }

    /** Sorteio fixo de 0 a 1 para um passo. */
    private static double noise(long step, long salt) {
        long h = step * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 11) / (double) (1L << 53);
    }
}
