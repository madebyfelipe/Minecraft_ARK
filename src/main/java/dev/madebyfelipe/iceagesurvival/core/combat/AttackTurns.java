package dev.madebyfelipe.iceagesurvival.core.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A vez de atacar num bando: só alguns investem ao mesmo tempo; os outros cercam. Sem isso, cinco raptores mordem no
 * mesmo segundo e não há luta, só morte. A vez vence sozinha, para um animal preso no mato não travar o bando.
 */
public final class AttackTurns {
    /** Quanto dura uma vez sem ser renovada. */
    public static final int TURN_TICKS = 70;
    /** Quem acabou de atacar deixa a vez para os outros por este tempo. */
    public static final int REST_TICKS = 30;

    private final Map<UUID, Long> holders = new HashMap<>();
    private final Map<UUID, Long> resting = new HashMap<>();

    /** Pede a vez; quem já a tem continua com ela até o prazo dela. */
    public boolean request(UUID attacker, long now, int maxAttackers) {
        resting.values().removeIf(until -> until <= now);
        holders.entrySet().removeIf(turn -> {
            if (turn.getValue() > now) {
                return false;
            }
            // Não atacou a tempo: também descansa, senão tomaria a vez de novo antes dos outros.
            resting.put(turn.getKey(), now + REST_TICKS);
            return true;
        });
        if (holders.containsKey(attacker)) {
            return true;
        }
        if (resting.containsKey(attacker) || holders.size() >= Math.max(1, maxAttackers)) {
            return false;
        }
        holders.put(attacker, now + TURN_TICKS);
        return true;
    }

    /** Atacou, caiu ou desistiu: passa a vez. */
    public void release(UUID attacker, long now) {
        if (holders.remove(attacker) != null) {
            resting.put(attacker, now + REST_TICKS);
        }
    }

    public boolean idle(long now) {
        return holders.values().stream().allMatch(until -> until <= now)
                && resting.values().stream().allMatch(until -> until <= now);
    }
}
