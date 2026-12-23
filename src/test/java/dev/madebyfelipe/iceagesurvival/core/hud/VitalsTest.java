package dev.madebyfelipe.iceagesurvival.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.madebyfelipe.iceagesurvival.core.hud.Vitals.Condition;
import org.junit.jupiter.api.Test;

class VitalsTest {
    @Test
    void conditionFollowsHealth() {
        assertEquals(Condition.FINE, Vitals.condition(1.0));
        assertEquals(Condition.CAUTION, Vitals.condition(0.5));
        assertEquals(Condition.DANGER, Vitals.condition(0.1));
        assertEquals(Condition.DEAD, Vitals.condition(0.0));
    }

    @Test
    void heartRacesWithWoundsAndPredators() {
        double calm = Vitals.beatsPerMinute(1.0, false);
        assertTrue(Vitals.beatsPerMinute(0.2, false) > calm + 40);
        assertTrue(Vitals.beatsPerMinute(1.0, true) > calm);
        assertTrue(Vitals.beatsPerMinute(-3.0, true) < 200);
    }

    @Test
    void traceStaysInsideItsWindowAndPeaksOnce() {
        double highest = Double.NEGATIVE_INFINITY;
        double lowest = Double.POSITIVE_INFINITY;
        double peakAt = 0;
        for (double phase = 0; phase < 1; phase += 0.002) {
            double y = Vitals.trace(phase);
            if (y > highest) {
                highest = y;
                peakAt = phase;
            }
            lowest = Math.min(lowest, y);
        }
        assertTrue(highest > 0.8 && highest <= 1.0, "pico " + highest);
        assertTrue(lowest >= -0.35 && lowest < -0.1, "vale " + lowest);
        assertEquals(0.35, peakAt, 0.02);
        assertEquals(Vitals.trace(0.2), Vitals.trace(3.2), 1.0E-9);
    }

    @Test
    void beatFadesUntilTheNextPeak() {
        assertEquals(1.0, Vitals.beat(0.35), 1.0E-9);
        assertTrue(Vitals.beat(0.34) < 0.02);
        assertTrue(Vitals.beat(0.45) > Vitals.beat(0.6));
    }
}
