package dev.madebyfelipe.iceagesurvival.core.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DodgeBreathTest {
    @Test
    void threeInARowAndThenBreathe() {
        DodgeBreath breath = new DodgeBreath();
        long now = 100;
        for (int i = 0; i < DodgeBreath.MAX; i++) {
            assertTrue(breath.dodge(now), "passo " + i);
            now += DodgeBreath.INTERVAL;
        }
        assertFalse(breath.dodge(now), "o quarto seguido não deveria sair");
        assertTrue(breath.dodge(now + DodgeBreath.RECOVERY));
    }

    @Test
    void breathComesBackWhole() {
        DodgeBreath breath = new DodgeBreath();
        breath.dodge(0);
        assertEquals(DodgeBreath.MAX, breath.steps(DodgeBreath.RECOVERY), 1.0E-9);
        assertEquals(DodgeBreath.MAX, breath.steps(100_000), 1.0E-9);
    }

    @Test
    void theBodyIsOnlySafeDuringTheStep() {
        DodgeBreath breath = new DodgeBreath();
        assertFalse(breath.safe(50));
        breath.dodge(50);
        assertTrue(breath.safe(50));
        assertTrue(breath.safe(50 + DodgeBreath.SAFE_TICKS - 1));
        assertFalse(breath.safe(50 + DodgeBreath.SAFE_TICKS));
    }

    @Test
    void oneStepCannotFollowAnotherAtOnce() {
        DodgeBreath breath = new DodgeBreath();
        breath.dodge(0);
        assertFalse(breath.dodge(DodgeBreath.INTERVAL - 1));
        assertTrue(DodgeBreath.INTERVAL > DodgeBreath.SAFE_TICKS, "encadear não pode deixar o corpo sempre a salvo");
    }
}
