package dev.madebyfelipe.iceagesurvival.core.terminal;

/** As contas do terminal de campo, em amostras biológicas: tratar, refazer um animal e o que a morte leva. Só contas (D10). */
public final class TerminalRules {
    /** Até onde o som do terminal afasta quem ainda não caça ninguém, em blocos. */
    public static final int REPEL_RADIUS = 9;

    private static final double HEALTH_PER_SAMPLE = 5.0;
    private static final int LEAST_REVIVAL = 4;
    private static final double REVIVAL = 1.5;
    /** Quanto o tamanho pesa no preço de um corpo novo: 10 vezes a raiz das toneladas. */
    private static final double BODY = 10.0;

    private TerminalRules() {
    }

    /**
     * O preço do tratamento completo.
     *
     * @param missing vida que falta, em pontos
     * @param wounds  ferimentos abertos: sangramento, perna quebrada, veneno
     * @return 0 se não há o que tratar
     */
    public static int treatment(double missing, int wounds) {
        return (int) Math.ceil(Math.max(0.0, missing) / HEALTH_PER_SAMPLE) + Math.max(0, wounds);
    }

    /**
     * O preço de refazer um animal a partir do implante: pesa o que ele rende em amostras ou o tamanho do corpo, o que for
     * maior.
     *
     * @param samples quantas amostras um animal desta espécie rende
     * @param mass    massa do adulto, em toneladas
     */
    public static int revival(int samples, double mass) {
        return Math.max(LEAST_REVIVAL, (int) Math.round(REVIVAL * Math.max(samples, BODY * Math.sqrt(Math.max(0.0, mass)))));
    }

    /** Quantas amostras ficam no corpo de quem morre: a metade, arredondada para baixo. */
    public static int leftBehind(int samples) {
        return Math.max(0, samples) / 2;
    }

    /** O número pintado no terminal, de 10 a 99: sempre o mesmo para o mesmo lugar. */
    public static int number(int x, int y, int z) {
        int hash = x * 73_428_767 ^ z * 912_931 ^ y * 19_349_663;
        return 10 + Math.floorMod(hash ^ hash >>> 15, 90);
    }
}
