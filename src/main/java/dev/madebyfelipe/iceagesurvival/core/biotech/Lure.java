package dev.madebyfelipe.iceagesurvival.core.biotech;

import dev.madebyfelipe.iceagesurvival.core.hunted.Senses;

/**
 * A isca: carne podre com cheiro de glândula. Quem está a sotavento sente de muito longe, quem está a barlavento quase
 * não sente ({@link Senses#scentReach}). Só contas (D10).
 */
public final class Lure {
    /** O alcance do cheiro sem o reforço do sangue e da carne, em blocos. */
    public static final double REACH = 36.0;
    /** O mais longe que alguém vem: a favor do vento forte. */
    public static final int FARTHEST = 72;
    public static final int BITES = 3;
    public static final int BITE_TICKS = 45;

    private static final Senses.Odor STENCH = new Senses.Odor(true, true, false, false);

    private Lure() {
    }

    public static boolean smelt(double distance, double wind, double downwind) {
        return distance <= Math.min(FARTHEST, Senses.scentReach(REACH, STENCH, wind, downwind));
    }
}
