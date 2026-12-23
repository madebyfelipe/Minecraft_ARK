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
    void heartRacesWithWounds() {
        double calm = Vitals.beatsPerMinute(1.0);
        assertTrue(Vitals.beatsPerMinute(0.2) > calm + 40);
        assertTrue(Vitals.beatsPerMinute(-3.0) < 200);
    }

    @Test
    void beatFadesUntilTheNextPeak() {
        assertEquals(1.0, Vitals.beat(0.35), 1.0E-9);
        assertTrue(Vitals.beat(0.34) < 0.02);
        assertTrue(Vitals.beat(0.45) > Vitals.beat(0.6));
    }
}
