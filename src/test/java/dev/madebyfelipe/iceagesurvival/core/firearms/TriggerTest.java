package dev.madebyfelipe.iceagesurvival.core.firearms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TriggerTest {
    @Test
    void anEarlyClickIsKeptForAMoment() {
        Trigger trigger = new Trigger();
        trigger.press(10);
        trigger.release();
        assertFalse(trigger.pull(10, false, false));
        assertFalse(trigger.pull(12, false, false));
        assertTrue(trigger.pull(13, false, true), "o toque de 3 ticks atrás deveria valer");
        assertFalse(trigger.pull(14, false, true), "um toque, um tiro");
    }

    @Test
    void aClickTooEarlyIsForgotten() {
        Trigger trigger = new Trigger();
        trigger.press(10);
        assertFalse(trigger.pull(10 + Trigger.BUFFER + 1, false, true));
    }

    @Test
    void holdingOnlyRepeatsOnAnAutomatic() {
        assertEquals(1, shots(false, 20));
        assertEquals(20, shots(true, 20));
    }

    private static int shots(boolean automatic, int ticks) {
        Trigger trigger = new Trigger();
        trigger.press(0);
        int shots = 0;
        for (int tick = 0; tick < ticks; tick++) {
            shots += trigger.pull(tick, automatic, true) ? 1 : 0;
        }
        return shots;
    }

    @Test
    void aTapOnAnAutomaticFiresOnce() {
        Trigger trigger = new Trigger();
        trigger.press(0);
        trigger.release();
        assertTrue(trigger.pull(0, true, true));
        assertFalse(trigger.pull(1, true, true));
    }

    @Test
    void changingGunsForgetsTheClick() {
        Trigger trigger = new Trigger();
        trigger.press(0);
        trigger.reset();
        assertFalse(trigger.pull(0, true, true));
    }

    @Test
    void shellsGoInOneByOneAndMagazinesAllAtOnce() {
        Firearm shotgun = Firearm.SHOTGUN;
        assertEquals(0, shotgun.loaded(0, 8));
        assertEquals(8, shotgun.loaded(shotgun.reloadTicks(8), 8));
        assertTrue(shotgun.loaded(shotgun.reloadTicks() / 2, 8) >= 3, "a meio caminho já há cartucho dentro");
        assertTrue(shotgun.reloadTicks(2) < shotgun.reloadTicks(8), "faltando dois, é mais rápido");
        assertEquals(8, shotgun.loaded(shotgun.closesAt(8), 8), "a bomba só fecha com todos dentro");
        assertEquals(2, shotgun.loaded(shotgun.closesAt(2), 2));
        Firearm handgun = Firearm.HANDGUN;
        assertEquals(0, handgun.loaded(handgun.reloadTicks() / 2, 15), "sem o pente novo não há bala");
        assertEquals(15, handgun.loaded(handgun.reloadTicks(), 15));
        assertEquals(handgun.reloadTicks(), handgun.reloadTicks(3));
    }

    @Test
    void aimingIsAlwaysAtLeastAsPreciseAsTheHip() {
        for (Firearm gun : Firearm.values()) {
            assertTrue(gun.spread(true) <= gun.spread(false), gun + " abre mais mirando");
            assertTrue(gun.aimZoom() > 0.0 && gun.aimZoom() < 1.0, gun + " não aproxima");
            assertTrue(gun.aimPace() > 0.0 && gun.aimPace() < 1.0, gun + " não desacelera");
        }
    }
}
