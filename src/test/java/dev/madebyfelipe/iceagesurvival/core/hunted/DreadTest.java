package dev.madebyfelipe.iceagesurvival.core.hunted;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.madebyfelipe.iceagesurvival.core.hunted.Dread.Phase;
import org.junit.jupiter.api.Test;

class DreadTest {
    @Test
    void theJungleGoesQuietBeforeThePounce() {
        Dread dread = new Dread();
        assertTrue(dread.mayBegin());
        assertEquals(0.0, dread.hush());
        dread.second(1, 0, 0.0, 0.5);
        assertEquals(Phase.RISING, dread.phase());
        assertFalse(dread.mayPounce(), "o bote veio sem aviso nenhum");
        for (int i = 0; i < Dread.LEAST_STALK; i++) {
            dread.second(1, 0, 0.0, 0.5);
        }
        assertTrue(dread.mayPounce());
        assertEquals(1.0, dread.hush(), 1.0E-9);
    }

    @Test
    void afterTheAttackComesRest() {
        Dread dread = new Dread();
        for (int i = 0; i < 20; i++) {
            dread.second(0, 2, 0.05, 0.5);
        }
        assertEquals(Phase.PEAK, dread.phase());
        assertTrue(dread.value() > 60, "valor " + dread.value());
        int waited = 0;
        while (dread.phase() != Phase.RESPITE) {
            dread.second(0, 0, 0.0, 0.5);
            assertTrue(++waited < 60, "a caçada não acaba");
        }
        assertFalse(dread.mayBegin());
        int rest = 0;
        while (!dread.mayBegin()) {
            dread.second(0, 0, 0.0, 0.5);
            rest++;
        }
        assertTrue(rest >= Dread.LEAST_RESPITE && rest <= Dread.MOST_RESPITE, "respiro " + rest);
        assertEquals(0.0, dread.value());
    }

    @Test
    void aStalkerThatLeavesDoesNotCount() {
        Dread dread = new Dread();
        dread.second(1, 0, 0.0, 0.5);
        for (int i = 0; i < 10; i++) {
            dread.second(0, 0, 0.0, 0.5);
        }
        assertEquals(Phase.CALM, dread.phase());
    }

    @Test
    void aTerminalCallsOffTheStalkButNotTheAttack() {
        Dread stalked = new Dread();
        stalked.second(1, 0, 0.0, 0.5);
        stalked.shelter(30);
        assertEquals(Phase.RESPITE, stalked.phase());
        assertFalse(stalked.mayBegin(), "ao lado do terminal, ninguém começa");

        Dread attacked = new Dread();
        for (int i = 0; i < 20; i++) {
            attacked.second(0, 2, 0.05, 0.5);
        }
        Phase before = attacked.phase();
        attacked.shelter(30);
        assertEquals(before, attacked.phase(), "o terminal não segura quem já atacou");
    }
}
