package dev.madebyfelipe.iceagesurvival.core.hunted;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WindTest {
    @Test
    void turnsWithoutJumps() {
        double before = Wind.heading(0);
        double least = 360;
        double most = -360;
        for (long time = 1; time < 80_000; time++) {
            double now = Wind.heading(time);
            assertTrue(Math.abs(Wind.wrap(now - before)) < 0.5, "salto em " + time);
            before = now;
            least = Math.min(least, now);
            most = Math.max(most, now);
        }
        assertTrue(most - least > 90, "o vento nunca muda de rumo");
    }

    @Test
    void strengthStaysInRangeAndStormsBlowHarder() {
        for (long time = 0; time < 60_000; time += 37) {
            double calm = Wind.strength(time, false);
            assertTrue(calm >= 0.25 && calm <= 1.0, "força " + calm);
            assertTrue(Wind.strength(time, true) >= calm);
        }
    }

    @Test
    void downwindFollowsTheMinecraftCompass() {
        assertEquals(1.0, Wind.downwind(0, 0, 10), 1.0E-9); // sopra para o sul (+Z), caçador ao sul
        assertEquals(-1.0, Wind.downwind(0, 0, -10), 1.0E-9);
        assertEquals(1.0, Wind.downwind(90, -10, 0), 1.0E-9); // para o oeste (−X)
        assertEquals(0.0, Wind.downwind(90, 0, 10), 1.0E-9);
    }
}
