package dev.madebyfelipe.iceagesurvival.core.motion;

/**
 * O giro do corpo. Um terópode de toneladas não vira no lugar: a massa longe do quadril resiste, e ele abre a curva ou
 * freia. É a chance de quem é pequeno — correr em volta e sair de lado. Sem classes do Minecraft (D10).
 */
public final class Turning {
    private static final double DEGREES_PER_WIDTH = 16.0;
    private static final float SLOWEST = 4.0F;
    private static final float FASTEST = 30.0F;
    /** Até este desvio, corre sem frear. */
    private static final float FREE = 25.0F;
    /** De lado ou de costas para onde quer ir, sobra esta fração da velocidade. */
    private static final float PIVOT = 0.35F;

    private Turning() {
    }

    /** Graus por tick que um corpo desta largura gira. */
    public static float degreesPerTick(double width) {
        return (float) Math.max(SLOWEST, Math.min(FASTEST, DEGREES_PER_WIDTH / Math.max(width, 0.1)));
    }

    /** Quanto da velocidade sobra quando falta girar {@code degrees} até o rumo. */
    public static float speedFactor(float degrees) {
        float off = Math.min(90.0F, Math.abs(degrees));
        return off <= FREE ? 1.0F : 1.0F - (1.0F - PIVOT) * (off - FREE) / (90.0F - FREE);
    }
}
