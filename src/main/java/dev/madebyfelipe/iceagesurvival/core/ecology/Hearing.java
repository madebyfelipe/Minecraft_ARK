package dev.madebyfelipe.iceagesurvival.core.ecology;

/** Até onde o passo de uma pessoa acorda quem dorme, em blocos. Sem classes do Minecraft (D10). */
public final class Hearing {
    public static final double SNEAKING = 1.5;
    public static final double STANDING = 3.0;
    public static final double WALKING = 7.0;
    public static final double RUNNING = 14.0;
    /** Acordada pelo barulho, demora este tanto para tentar dormir de novo (40 s). */
    public static final int AWAKE_TICKS = 800;

    private Hearing() {
    }

    /** @param speed metros por segundo no chão */
    public static double radius(double speed, boolean sneaking) {
        if (sneaking) {
            return SNEAKING;
        }
        return speed < 0.5 ? STANDING : speed < 5.0 ? WALKING : RUNNING;
    }
}
