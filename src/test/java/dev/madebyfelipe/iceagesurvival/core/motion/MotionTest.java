package dev.madebyfelipe.iceagesurvival.core.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MotionTest {
    private static final Gait REX = new Gait(1.3, 8.0);

    @Test
    void theAttributeAndTheModifiersGiveBackTheMetersPerSecond() {
        assertEquals(8.0, Gait.metersPerSecond(REX.attribute()), 1e-9);
        assertEquals(1.3, Gait.metersPerSecond(REX.attribute() * REX.modifier(1.3)), 1e-9);
        assertEquals(1.0, REX.modifier(50.0), 1e-9);
        assertEquals(REX, new Gait(1.3, Gait.metersPerSecond(REX.attribute())));
    }

    @Test
    void slowAnimalsNeverOutrunThemselves() {
        Gait stegosaurus = new Gait(1.0, 2.0);
        assertTrue(stegosaurus.trot() <= stegosaurus.run());
        assertEquals(2.0, stegosaurus.keepUp(), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> new Gait(3.0, 2.0));
    }

    @Test
    void bigBodiesTurnSlowlyAndBrakeToTurn() {
        assertTrue(Turning.degreesPerTick(3.2) < Turning.degreesPerTick(0.9) / 2);
        assertEquals(1.0F, Turning.speedFactor(-10.0F));
        assertTrue(Turning.speedFactor(180.0F) < 0.4F);
        assertTrue(Turning.speedFactor(50.0F) > Turning.speedFactor(80.0F));
    }
}
