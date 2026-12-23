package dev.madebyfelipe.iceagesurvival.core.hunted;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.madebyfelipe.iceagesurvival.core.hunted.Senses.Look;
import dev.madebyfelipe.iceagesurvival.core.hunted.Senses.Odor;
import org.junit.jupiter.api.Test;

class SensesTest {
    @Test
    void scentRidesTheWind() {
        double with = Senses.scentReach(40, Odor.PLAIN, 1.0, 1.0);
        double across = Senses.scentReach(40, Odor.PLAIN, 1.0, 0.0);
        double against = Senses.scentReach(40, Odor.PLAIN, 1.0, -1.0);
        assertEquals(40, with, 1.0E-9);
        assertTrue(across < with / 2 && against < across / 2, with + " " + across + " " + against);
        assertEquals(Senses.scentReach(40, Odor.PLAIN, 0.0, 1.0), Senses.scentReach(40, Odor.PLAIN, 0.0, -1.0), 1.0E-9);
    }

    @Test
    void bloodCarriesAndWaterWashes() {
        Odor blood = new Odor(true, false, false, false);
        Odor river = new Odor(false, false, true, false);
        Odor mud = new Odor(false, true, false, true);
        assertTrue(blood.strength() > 1.5);
        assertTrue(river.strength() < 0.5 && mud.strength() < 0.6);
        assertTrue(new Odor(true, false, false, true).strength() >= 1.0, "a lama não esconde sangue");
    }

    @Test
    void hidingInTheFernsWorksBestStill() {
        double open = Look.OPEN.visibility();
        double walking = new Look(false, false, true, 1.0).visibility();
        double hidden = new Look(true, true, true, 1.0).visibility();
        assertEquals(1.0, open, 1.0E-9);
        assertTrue(walking < open && hidden < 0.12, walking + " " + hidden);
        assertTrue(new Look(false, false, false, 0.0).visibility() < 0.5);
    }
}
