package dev.madebyfelipe.iceagesurvival.core.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class PackTacticsTest {
    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private final UUID third = UUID.randomUUID();

    @Test
    void onlySoManyAttackAtOnce() {
        AttackTurns turns = new AttackTurns();
        assertTrue(turns.request(first, 0, 2));
        assertTrue(turns.request(second, 0, 2));
        assertFalse(turns.request(third, 0, 2));
        assertTrue(turns.request(first, 1, 2), "quem tem a vez continua com ela");
    }

    @Test
    void whoAttackedRestsAndTheNextTakesTheTurn() {
        AttackTurns turns = new AttackTurns();
        turns.request(first, 0, 1);
        turns.release(first, 10);
        assertFalse(turns.request(first, 11, 1));
        assertTrue(turns.request(second, 11, 1));
        turns.release(second, 12);
        assertTrue(turns.request(first, 10 + AttackTurns.REST_TICKS, 1));
    }

    @Test
    void aStuckAttackerLosesTheTurn() {
        AttackTurns turns = new AttackTurns();
        turns.request(first, 0, 1);
        assertFalse(turns.request(first, AttackTurns.TURN_TICKS, 1), "venceu a vez: descansa antes de pedir de novo");
        assertTrue(turns.request(second, AttackTurns.TURN_TICKS, 1));
    }

    @Test
    void thePackTakesTheFlanksFirst() {
        // Alvo olhando para +Z (yaw 0): os dois primeiros ficam dos lados, um pouco atrás.
        double[] left = Encirclement.offset(0, 0, 6);
        double[] right = Encirclement.offset(1, 0, 6);
        assertEquals(6, Math.hypot(left[0], left[1]), 1e-9);
        assertEquals(-left[0], right[0], 1e-9);
        assertTrue(left[1] < 0 && right[1] < 0, "atrás da linha do alvo");
        assertTrue(Encirclement.offset(2, 0, 6)[1] < left[1], "os seguintes, mais para as costas");
    }

    @Test
    void onlyAHardHitStaggers() {
        assertEquals(0, Reaction.staggerTicks(0.1, 0.12));
        assertTrue(Reaction.staggerTicks(0.12, 0.12) > 0);
        assertTrue(Reaction.staggerTicks(0.4, 0.12) > Reaction.staggerTicks(0.15, 0.12));
        assertEquals(0, Reaction.staggerTicks(1.0, 0.0), "limiar zero: nada a interrompe");
    }

    @Test
    void heavyWeaponsBreakThePostureWithMoreLifeLeft() {
        double lifeLeft = 1.0 - 1.0 / 1.8;
        assertEquals(1.0, Reaction.postureLoss(1.0 - lifeLeft, 1.8), 1e-9);
        assertTrue(Reaction.postureLoss(1.0 - lifeLeft, 1.1) < 1.0);
    }
}
