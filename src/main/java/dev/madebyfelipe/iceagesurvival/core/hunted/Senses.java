package dev.madebyfelipe.iceagesurvival.core.hunted;

/**
 * Até onde um predador percebe uma pessoa, por sentido. O faro desce com o vento; a visão pega movimento e perde quem
 * fica parado no mato; o ouvido, o passo. {@code reach} é o faro de caça da espécie. Só contas (D10).
 */
public final class Senses {
    /** Sem vento o cheiro se espalha igual, a esta fração do alcance. */
    private static final double STILL_AIR = 0.4;
    /** Contra o vento sobra isto. */
    private static final double UPWIND = 0.12;
    /** Cosseno do meio campo de visão: 80° para cada lado. */
    public static final double FIELD_OF_VIEW = Math.cos(Math.toRadians(80.0));
    /** Já de olho na pessoa, o predador a acompanha até mais longe do que a notaria. */
    public static final double ALERT = 1.35;

    private Senses() {
    }

    /**
     * @param bleeding sangue no corpo
     * @param meat     carne crua na mochila
     * @param wet      dentro d'água ou encharcado
     * @param masked   coberto de lama ou esterco
     */
    public record Odor(boolean bleeding, boolean meat, boolean wet, boolean masked) {
        public static final Odor PLAIN = new Odor(false, false, false, false);

        public double strength() {
            double strength = 1.0;
            if (meat) {
                strength *= 1.35;
            }
            if (wet) {
                strength *= 0.4;
            }
            if (masked) {
                strength *= 0.35;
            }
            // O sangue passa por cima da lama.
            return bleeding ? Math.max(strength * 1.6, 1.0) : strength;
        }
    }

    /**
     * @param sneaking agachado
     * @param still    parado há alguns segundos
     * @param covered  no meio do mato alto
     * @param light    claridade no lugar, de 0 a 1
     * @param disguised vestido de folhagem: quebra a silhueta, e no mato some
     */
    public record Look(boolean sneaking, boolean still, boolean covered, double light, boolean disguised) {
        public static final Look OPEN = new Look(false, false, false, 1.0);

        public Look(boolean sneaking, boolean still, boolean covered, double light) {
            this(sneaking, still, covered, light, false);
        }

        public double visibility() {
            double visibility = 0.35 + 0.65 * Math.max(0.0, Math.min(1.0, light));
            if (sneaking) {
                visibility *= 0.65;
            }
            if (still) {
                visibility *= 0.6;
            }
            if (covered) {
                visibility *= sneaking || still ? 0.25 : 0.55;
            }
            if (disguised) {
                // Mexendo-se em campo aberto, ninguém confunde um arbusto que anda.
                visibility *= covered ? 0.6 : sneaking || still ? 0.5 : 0.85;
            }
            return visibility;
        }
    }

    /** Alcance do faro no rumo do caçador, dada a força do vento e o cosseno de {@link Wind#downwind}. */
    public static double scentReach(double reach, Odor odor, double wind, double downwind) {
        double half = (1.0 + Math.max(-1.0, Math.min(1.0, downwind))) / 2.0;
        double carried = UPWIND + (1.0 - UPWIND) * half * half;
        return reach * odor.strength() * (STILL_AIR + (carried - STILL_AIR) * Math.max(0.0, Math.min(1.0, wind)));
    }

    public static double sightReach(double reach, Look look) {
        return reach * look.visibility();
    }
}
