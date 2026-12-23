package dev.madebyfelipe.iceagesurvival.core.motion;

/**
 * O fôlego das esquivas: três seguidas, e depois é preciso respirar. Tempos em ticks, no relógio de quem chama; o
 * cliente e o servidor rodam a mesma conta.
 */
public final class DodgeBreath {
    public static final int MAX = 3;
    /** Quanto o passo dura. */
    public static final int STEP_TICKS = 5;
    /** Ticks em que um golpe não pega: 0,3 s, do começo do passo ao pé no chão. */
    public static final int SAFE_TICKS = 6;
    /** Ticks até poder dar outro passo. */
    public static final int INTERVAL = 9;
    /** Ticks para recuperar um passo. */
    public static final int RECOVERY = 50;
    /** Blocos por tick durante o passo: três blocos no total. */
    public static final double SPEED = 0.58;

    private double steps = MAX;
    private long last = Long.MIN_VALUE / 2;

    /** Passos disponíveis agora, com a fração do próximo. */
    public double steps(long now) {
        return Math.min(MAX, steps + Math.max(0L, now - last) / (double) RECOVERY);
    }

    public boolean ready(long now) {
        return now - last >= INTERVAL && steps(now) >= 1.0;
    }

    /** Dá o passo, se der; devolve se deu. */
    public boolean dodge(long now) {
        if (!ready(now)) {
            return false;
        }
        steps = steps(now) - 1.0;
        last = now;
        return true;
    }

    /** Se o corpo ainda está no passo, fora do alcance de um golpe. */
    public boolean safe(long now) {
        return now >= last && now - last < SAFE_TICKS;
    }

    /** Se o passo ainda empurra. */
    public boolean stepping(long now) {
        return now >= last && now - last < STEP_TICKS;
    }
}
