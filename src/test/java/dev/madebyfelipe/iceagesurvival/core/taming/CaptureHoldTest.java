package dev.madebyfelipe.iceagesurvival.core.taming;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CaptureHoldTest {
    private static int ticksToCapture(int nets, double seconds, boolean held) {
        CaptureHold hold = new CaptureHold(nets, 0, 0);
        int ticks = 1;
        while (!hold.tick(seconds, true, held)) {
            ticks++;
        }
        return ticks;
    }

    @Test
    void nothingHappensWithoutANet() {
        CaptureHold hold = new CaptureHold();
        assertFalse(hold.tick(1, true, true));
        assertEquals(0.0, hold.progress());
    }

    @Test
    void moreNetsAndHoldingTheCableAreFaster() {
        int single = ticksToCapture(1, 10, false);
        assertEquals(200, single, 1);
        assertEquals(100, ticksToCapture(1, 10, true), 1);
        assertTrue(ticksToCapture(3, 10, false) < single * 0.62);
    }

    @Test
    void aFourthNetIsWasted() {
        CaptureHold hold = new CaptureHold();
        for (int i = 0; i < CaptureHold.MAX_NETS; i++) {
            assertTrue(hold.addNet());
        }
        assertFalse(hold.addNet());
    }

    @Test
    void theCreatureWorksLooseWhenItsCaptorLeaves() {
        CaptureHold hold = new CaptureHold(1, 0.5, 0);
        hold.tick(10, false, false);
        assertTrue(hold.progress() < 0.5);
    }

    @Test
    void strugglingOnlyCostsWhenNobodyHolds() {
        CaptureHold hold = new CaptureHold(1, 0.5, 0);
        hold.struggle(true);
        assertEquals(0.5, hold.progress(), 1e-9);
        hold.struggle(false);
        assertEquals(0.5 - CaptureHold.STRUGGLE_LOSS, hold.progress(), 1e-9);
    }

    @Test
    void aWeakenedCreatureYieldsSoonerAndAHighLevelOneLater() {
        double fresh = CaptureHold.secondsRequired(20, 1, 1.0);
        assertEquals(20, fresh, 1e-9);
        assertTrue(CaptureHold.secondsRequired(20, 1, 0.2) < fresh * 0.5);
        assertTrue(CaptureHold.secondsRequired(20, 100, 1.0) > fresh * 1.9);
    }

    @Test
    void damageOnTheGroundSpoilsTheBond() {
        CaptureHold hold = new CaptureHold();
        hold.recordDamage(0.3);
        assertEquals(0.7, hold.effectiveness(), 1e-9);
        hold.recordDamage(5);
        assertEquals(0.0, hold.effectiveness(), 1e-9);
    }
}
