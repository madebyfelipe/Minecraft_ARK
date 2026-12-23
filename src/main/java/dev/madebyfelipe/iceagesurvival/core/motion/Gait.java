package dev.madebyfelipe.iceagesurvival.core.motion;

/**
 * A andadura de uma espécie, em metros por segundo; um bloco é um metro. São os números da biomecânica (ver
 * {@code docs/design/paleontologia.md}), e é daqui que saem a velocidade do atributo e o modificador de cada objetivo:
 * nenhum objetivo escolhe multiplicador por conta própria.
 *
 * <p>No chão comum do Minecraft uma criatura com velocidade efetiva {@code s} anda {@link #GROUND}·s² blocos por
 * segundo: o vanilla multiplica o passo pela velocidade duas vezes. Sem classes do Minecraft (D10).
 *
 * @param walk o passo de quem não tem pressa
 * @param run  o máximo, na caçada e na fuga
 */
public record Gait(double walk, double run) {
    /** 20 ticks × a perda de 2% do passo ÷ (1 − atrito do chão, 0,6 × 0,91). */
    public static final double GROUND = 20.0 * 0.98 / (1.0 - 0.6 * 0.91);
    /** Quem espreita não passa disto: passo lento, sem barulho. */
    public static final double STALK_MAX = 1.2;
    /** Acompanhar o dono: um pouco mais que a corrida do jogador (5,6). */
    public static final double KEEP_UP = 6.6;

    public Gait {
        if (walk <= 0.0 || run < walk) {
            throw new IllegalArgumentException("Andadura inválida: passo " + walk + ", corrida " + run);
        }
    }

    /** A andadura de quem só tem o atributo de velocidade: corre nele e passeia a um quarto. */
    public static Gait ofAttribute(double attribute) {
        double run = Math.max(0.1, GROUND * attribute * attribute);
        return new Gait(run / 4.0, run);
    }

    /** O atributo de velocidade que dá a corrida. */
    public double attribute() {
        return Math.sqrt(run / GROUND);
    }

    /** O modificador de um objetivo para andar a {@code speed} m/s; nunca passa da corrida. */
    public double modifier(double speed) {
        return Math.sqrt(Math.min(speed, run) / run);
    }

    /** O trote de quem procura comida ou acompanha a manada. */
    public double trot() {
        return Math.min(run * 0.7, walk * 2.2);
    }

    public double stalk() {
        return Math.min(walk, STALK_MAX);
    }

    public double keepUp() {
        return Math.min(run, KEEP_UP);
    }

    /** Metros por segundo de um atributo de velocidade, com os modificadores que ele tiver. */
    public static double metersPerSecond(double attribute) {
        return GROUND * attribute * attribute;
    }

    /**
     * O atributo {@code forge:swim_speed} para nadar a {@code speed} m/s com esta velocidade: na água cada tick soma
     * 0,02 × nado × velocidade e perde um quinto.
     */
    public static double swimAttribute(double speed, double attribute) {
        return speed / 20.0 * (1.0 - 0.8) / (0.02 * attribute);
    }

    /** Montada, o passo entra uma vez só na conta do vanilla: a velocidade que dá os mesmos m/s. */
    public static double ridden(double attribute) {
        return attribute * attribute;
    }
}
