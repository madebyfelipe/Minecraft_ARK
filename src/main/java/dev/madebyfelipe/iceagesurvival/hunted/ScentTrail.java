package dev.madebyfelipe.iceagesurvival.hunted;

import java.util.ArrayDeque;
import java.util.Deque;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/** O rastro de cheiro que uma pessoa deixa no chão: um ponto a cada poucos passos, que some com o tempo e a chuva. */
public final class ScentTrail {
    static final double SPACING = 3.0;
    static final long LASTS = 20L * 60 * 4;
    /** Debaixo de chuva some neste tempo. */
    private static final long LASTS_IN_RAIN = 20L * 60;
    private static final int MOST = 160;

    /** Um ponto do rastro e quando foi deixado. */
    public record Mark(Vec3 pos, long at) {
    }

    private final Deque<Mark> marks = new ArrayDeque<>();

    public void leave(Vec3 pos, long now, boolean rain) {
        while (!marks.isEmpty() && (now - marks.peekFirst().at() > (rain ? LASTS_IN_RAIN : LASTS) || marks.size() > MOST)) {
            marks.pollFirst();
        }
        Mark last = marks.peekLast();
        if (last == null || last.pos().distanceToSqr(pos) >= SPACING * SPACING) {
            marks.addLast(new Mark(pos, now));
        }
    }

    void clear() {
        marks.clear();
    }

    /** O ponto mais fresco a esta distância de {@code nose}, mais novo que {@code after}. */
    @Nullable
    public Mark freshest(Vec3 nose, double radius, long after) {
        Mark best = null;
        for (Mark mark : marks) {
            if (mark.at() > after && mark.pos().distanceToSqr(nose) <= radius * radius
                    && (best == null || mark.at() > best.at())) {
                best = mark;
            }
        }
        return best;
    }

    /** O ponto deixado logo depois deste. */
    @Nullable
    public Mark next(Mark from) {
        for (Mark mark : marks) {
            if (mark.at() > from.at()) {
                return mark;
            }
        }
        return null;
    }
}
