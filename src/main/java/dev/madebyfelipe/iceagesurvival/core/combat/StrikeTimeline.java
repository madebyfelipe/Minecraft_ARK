package dev.madebyfelipe.iceagesurvival.core.combat;

import java.util.List;
import java.util.function.DoubleSupplier;
import javax.annotation.Nullable;

/** O golpe em curso de uma criatura e a espera de cada um dos golpes dela. */
public final class StrikeTimeline {
    public enum Phase { IDLE, WINDUP, ACTIVE, RECOVERY, STAGGER }

    private final List<StrikeMove> moves;
    private final int[] cooldowns;
    @Nullable
    private StrikeMove current;
    private int elapsed;
    private int stagger;

    public StrikeTimeline(List<StrikeMove> moves) {
        this.moves = List.copyOf(moves);
        this.cooldowns = new int[this.moves.size()];
    }

    public Phase phase() {
        if (stagger > 0) {
            return Phase.STAGGER;
        }
        if (current == null) {
            return Phase.IDLE;
        }
        if (elapsed < current.windup()) {
            return Phase.WINDUP;
        }
        return elapsed < current.windup() + current.active() ? Phase.ACTIVE : Phase.RECOVERY;
    }

    @Nullable
    public StrikeMove current() {
        return current;
    }

    /** Ticks que faltam para o golpe sair; 0 fora do preparo. */
    public int windupLeft() {
        return phase() == Phase.WINDUP ? current.windup() - elapsed : 0;
    }

    /** O primeiro tick em que o golpe pode acertar: é quando sai o impulso. */
    public boolean launching() {
        return phase() == Phase.ACTIVE && elapsed == current.windup();
    }

    /** O golpe a dar agora, sorteado pelo peso entre os que alcançam e não estão em espera; nulo se nenhum. */
    @Nullable
    public StrikeMove choose(double gap, DoubleSupplier random) {
        double total = 0.0;
        for (int i = 0; i < moves.size(); i++) {
            total += usable(i, gap) ? moves.get(i).weight() : 0.0;
        }
        double pick = random.getAsDouble() * total;
        for (int i = 0; i < moves.size(); i++) {
            if (usable(i, gap)) {
                pick -= moves.get(i).weight();
                if (pick < 0.0) {
                    return moves.get(i);
                }
            }
        }
        return null;
    }

    private boolean usable(int index, double gap) {
        return cooldowns[index] <= 0 && moves.get(index).inRange(gap);
    }

    /** Começa o golpe; falha se outro está em curso ou a criatura cambaleia. */
    public boolean start(StrikeMove move) {
        if (phase() != Phase.IDLE) {
            return false;
        }
        current = move;
        elapsed = 0;
        return true;
    }

    /** Um golpe forte interrompe o que estiver em curso e a deixa cambaleando. Já no ar, o bote não para. */
    public boolean stagger(int ticks) {
        if (phase() == Phase.ACTIVE) {
            return false;
        }
        endCurrent();
        stagger = Math.max(stagger, ticks);
        return true;
    }

    /** Larga o golpe em curso (caiu, morreu, foi montada). */
    public void cancel() {
        endCurrent();
        stagger = 0;
    }

    public void tick() {
        for (int i = 0; i < cooldowns.length; i++) {
            if (cooldowns[i] > 0) {
                cooldowns[i]--;
            }
        }
        if (stagger > 0) {
            stagger--;
            return;
        }
        if (current != null && ++elapsed >= current.totalTicks()) {
            endCurrent();
        }
    }

    private void endCurrent() {
        if (current != null) {
            int index = moves.indexOf(current);
            if (index >= 0) {
                cooldowns[index] = current.cooldown();
            }
        }
        current = null;
        elapsed = 0;
    }
}
