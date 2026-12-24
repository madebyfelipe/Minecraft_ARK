package dev.madebyfelipe.iceagesurvival.core.hunted;

/**
 * O ritmo do medo de uma pessoa: um valor escondido de 0 a 100 e quatro fases. Não cria predador nenhum; só decide
 * quando os que já estão por perto podem começar uma caçada. Conta de segundo em segundo. Só contas (D10).
 */
public final class Dread {
    public enum Phase {
        /** Respiro: os que estão por perto não começam nada. */
        RESPITE,
        /** Calma que pode acabar. */
        CALM,
        /** Alguém espreita: a mata cala. */
        RISING,
        /** O ataque. */
        PEAK,
        /** Acabou agora: quem sobrou recua. */
        FALLING
    }

    /** Segundos de espreita antes do bote, no mínimo: o tempo de a pessoa perceber que a mata calou. */
    static final int LEAST_STALK = 14;
    private static final int LET_GO = 6;
    static final int FALLING_SECONDS = 25;
    static final int LEAST_RESPITE = 150;
    static final int MOST_RESPITE = 280;

    private Phase phase = Phase.CALM;
    private double value;
    private int seconds;
    private int respite;
    private int idle;

    /** Um começo tranquilo: tantos segundos de respiro. */
    public void rest(int seconds) {
        respite = seconds;
        enter(seconds > 0 ? Phase.RESPITE : Phase.CALM);
    }

    /** Perto de um terminal aceso: quem não caça ninguém não começa, e quem só espreitava desiste. O ataque segue. */
    public void shelter(int least) {
        if (phase == Phase.CALM || phase == Phase.RISING || phase == Phase.RESPITE && respite - seconds < least) {
            rest(least);
        }
    }

    /** Um barulho alto da própria pessoa encurta o respiro: tantos segundos a menos. */
    public void disturb(int less) {
        if (phase == Phase.RESPITE) {
            seconds += less;
        }
    }

    /**
     * Passa um segundo.
     *
     * @param stalkers quantos espreitam
     * @param chasers  quantos perseguem ou atacam
     * @param hurt     fração da vida perdida neste segundo
     * @param chance   sorteio de 0 a 1, para a duração do respiro
     */
    public void second(int stalkers, int chasers, double hurt, double chance) {
        seconds++;
        double change = chasers > 0 ? 2.5 + Math.min(3, chasers) * 0.5 : stalkers > 0 ? 0.9 : -1.4;
        value = Math.max(0.0, Math.min(100.0, value + change + hurt * 70.0));
        if (chasers > 0) {
            idle = 0;
            if (phase != Phase.PEAK) {
                enter(Phase.PEAK);
            }
            return;
        }
        switch (phase) {
            case PEAK -> {
                if (++idle >= LET_GO) {
                    enter(Phase.FALLING);
                }
            }
            case FALLING -> {
                if (seconds >= FALLING_SECONDS) {
                    // Uma perseguição longa ou sangrenta dá um respiro maior.
                    double weight = 0.5 * chance + 0.5 * value / 100.0;
                    rest((int) Math.round(LEAST_RESPITE + (MOST_RESPITE - LEAST_RESPITE) * weight));
                }
            }
            case RESPITE -> {
                if (seconds >= respite) {
                    enter(Phase.CALM);
                }
            }
            case CALM -> {
                if (stalkers > 0) {
                    enter(Phase.RISING);
                }
            }
            case RISING -> {
                if (stalkers == 0 && ++idle >= LET_GO) {
                    enter(Phase.CALM);
                } else if (stalkers > 0) {
                    idle = 0;
                }
            }
        }
    }

    /** Se um predador que não foi provocado pode escolher esta pessoa agora. */
    public boolean mayBegin() {
        return phase != Phase.RESPITE && phase != Phase.FALLING;
    }

    /** Se quem espreita já pode dar o bote por conta própria (visto, ferido ou encostado, pode sempre). */
    public boolean mayPounce() {
        return phase == Phase.PEAK || phase == Phase.RISING && seconds >= LEAST_STALK;
    }

    /** Quanto a mata se cala, de 0 a 1. */
    public double hush() {
        return switch (phase) {
            case RESPITE, CALM -> 0.0;
            case RISING -> Math.min(1.0, 0.4 + seconds * 0.1);
            case PEAK -> 1.0;
            case FALLING -> Math.max(0.0, 1.0 - seconds / (double) FALLING_SECONDS);
        };
    }

    public Phase phase() {
        return phase;
    }

    public double value() {
        return value;
    }

    private void enter(Phase next) {
        phase = next;
        seconds = 0;
        idle = 0;
    }
}
