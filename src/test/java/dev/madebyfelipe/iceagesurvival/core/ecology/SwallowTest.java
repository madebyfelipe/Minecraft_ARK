package dev.madebyfelipe.iceagesurvival.core.ecology;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** O Quetzalcoatlus engole inteira a presa pequena e só bica a maior. */
class SwallowTest {
    @ParameterizedTest
    @ValueSource(strings = {"compsognathus", "ornitholestes", "rabbit", "chicken", "frog", "salmon"})
    void smallPreyFitsInTheBeak(String prey) {
        assertTrue(Swallow.swallows(Masses.ratio("quetzalcoatlus", prey), false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"oviraptor", "velociraptor", "gallimimus", "pteranodon", "pig"})
    void biggerPreyOnlyGetsThePeck(String prey) {
        assertFalse(Swallow.swallows(Masses.ratio("quetzalcoatlus", prey), false));
    }

    @Test
    void neverAYoungOne() {
        assertFalse(Swallow.swallows(0.01, true));
    }
}
