package dev.madebyfelipe.iceagesurvival.core.hunted;

/**
 * O alvoroço que uma pessoa faz na mata, de 0 a 100: tiro, explosão e bicho grande andando com ela. O poder não é de
 * graça: passado {@link #ANSWER}, algo do porte dele ouve e vem. A pé, calado ou com um bando pequeno, nunca chega lá.
 * Conta de segundo em segundo. Só contas (D10).
 */
public final class Commotion {
    /** Daqui para cima, alguma coisa grande responde. */
    public static final double ANSWER = 60.0;
    /** O que se ouve só até aqui (o tiro com silenciador, o bloco quebrado) não soma nada. */
    static final double QUIET = 40.0;
    /** Quem responde pesa ao menos isto, em toneladas. */
    public static final double LEAST_MASS = 1.5;
    /** Acima do maior predador não há quem responda ao bicho do mesmo porte: vem o maior que houver. */
    static final double MOST_MASS = 6.5;
    /** Segundos entre uma resposta e a próxima, no mínimo: o barulho não vira onda. */
    static final int LULL = 420;
    /** Sem ninguém por perto que possa vir, tenta de novo depois. */
    static final int RETRY = 45;
    private static final double SPENT = 45.0;
    private static final double FADE = 0.5;
    private static final double TREAD = 0.35;
    /** Toneladas de companhia que levam o alvoroço a 63 de 100, só de andar. */
    private static final double HERD = 9.0;

    private double value;
    private double loudest;
    private int lull;

    /** Um barulho que se ouve até {@code reach} blocos. Só o mais alto de cada segundo conta: rajada é um barulho só. */
    public void noise(double reach) {
        loudest = Math.max(loudest, reach);
    }

    /** Quanto um segundo com este barulho soma: 56 blocos (pistola) dá 1,9; 88 (metralhadora) 7,5; 112 (antitanque) 15,5. */
    public static double weight(double reach) {
        return reach <= QUIET ? 0.0 : 11.0 * Math.pow(reach / 100.0, 3.0);
    }

    /** Até onde o alvoroço sobe só de andar com tantas toneladas: 0,4 dá 4; um T-Rex 54; dois 79. */
    public static double tread(double tonnes) {
        return tonnes <= 0.0 ? 0.0 : 100.0 * (1.0 - Math.exp(-tonnes / HERD));
    }

    /**
     * Passa um segundo.
     *
     * @param tonnes massa dos bichos que andam com a pessoa
     * @param moving se ela anda: parado, o bicho grande não treme o chão
     */
    public void second(double tonnes, boolean moving) {
        double shot = weight(loudest);
        loudest = 0.0;
        double level = moving ? tread(tonnes) : 0.0;
        if (shot > 0.0) {
            value += shot;
        } else if (value < level) {
            value = Math.min(level, value + TREAD);
        } else {
            value = Math.max(level, value - FADE);
        }
        value = Math.min(100.0, value);
        if (lull > 0) {
            lull--;
        }
    }

    /** Se é hora de alguma coisa grande responder. */
    public boolean calls() {
        return value >= ANSWER && lull == 0;
    }

    /** Alguém respondeu, ou não havia quem. */
    public void answered(boolean came) {
        if (came) {
            value = Math.max(0.0, value - SPENT);
        }
        lull = came ? LULL : RETRY;
    }

    /** O porte de quem responde, em toneladas: do maior companheiro para cima. */
    public static double answerMass(double heaviest) {
        return Math.max(LEAST_MASS, Math.min(MOST_MASS, heaviest));
    }

    public void hush() {
        value = 0.0;
        loudest = 0.0;
    }

    public double value() {
        return value;
    }
}
