package dev.madebyfelipe.iceagesurvival.core.biotech;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BiotechRulesTest {
    @Test
    void theBiggerTheBodyTheLongerYouTurnYourBack() {
        int compy = FieldDressing.sampleTicks(0.003);
        int raptor = FieldDressing.sampleTicks(0.5);
        int rex = FieldDressing.sampleTicks(8.0);
        assertTrue(compy < raptor && raptor < rex, compy + ", " + raptor + ", " + rex);
        assertTrue(rex <= 100, "ninguém fica mais de 5 s na amostra: " + rex);
        assertTrue(FieldDressing.cutTicks(8.0, false) > rex);
        assertTrue(FieldDressing.cutTicks(8.0, true) < FieldDressing.cutTicks(8.0, false));
    }

    @Test
    void aBabyGivesHalfButNeverNothing() {
        assertEquals(60, FieldDressing.samples(60, false, 1));
        assertEquals(30, FieldDressing.samples(60, true, 1));
        assertEquals(1, FieldDressing.samples(1, true, 1));
        assertEquals(16, FieldDressing.samples(8, false, FieldDressing.CAPTURE));
    }

    @Test
    void theBaitCarriesDownwind() {
        assertTrue(Lure.smelt(60.0, 1.0, 1.0), "a favor do vento forte se sente de 60 blocos");
        assertFalse(Lure.smelt(60.0, 1.0, -1.0), "contra o vento, não");
        assertTrue(Lure.smelt(5.0, 1.0, -1.0), "de perto, sempre");
        assertFalse(Lure.smelt(Lure.FARTHEST + 1.0, 1.0, 1.0));
    }

    @Test
    void theTrackerOnlySeesWhatMoves() {
        assertTrue(MotionSense.senses(30.0, 0.2));
        assertFalse(MotionSense.senses(30.0, 0.0), "parado, some");
        assertFalse(MotionSense.senses(MotionSense.RANGE + 1.0, 0.5));
        assertTrue(MotionSense.beepInterval(2.0) < MotionSense.beepInterval(35.0));
        assertTrue(MotionSense.beepPitch(2.0) > MotionSense.beepPitch(35.0));
    }

    @Test
    void theTrackerScreenTurnsWithWhoHoldsIt() {
        // Olhando para o sul (0°), quem está ao sul aparece em cima, e a oeste, à direita.
        double[] south = MotionSense.onScreen(0.0, MotionSense.RANGE, 0.0);
        assertEquals(0.0, south[0], 1.0E-9);
        assertEquals(1.0, south[1], 1.0E-9);
        assertEquals(1.0, MotionSense.onScreen(-MotionSense.RANGE, 0.0, 0.0)[0], 1.0E-9);
        // Virando para o oeste (90°), o mesmo bicho a oeste passa a ficar à frente.
        assertEquals(1.0, MotionSense.onScreen(-MotionSense.RANGE, 0.0, 90.0)[1], 1.0E-9);
    }

    @Test
    void noShieldStopsARex() {
        assertEquals(6.0, ShieldRule.held(6.0, false));
        assertEquals(16.0, ShieldRule.held(16.0, true));
        assertTrue(ShieldRule.held(16.0, false) < 16.0);
        assertTrue(ShieldRule.held(40.0, true) < 40.0);
    }

    @Test
    void everyLineHasAnId() {
        for (ResearchLine line : ResearchLine.values()) {
            assertEquals(line, ResearchLine.byId(line.id()));
        }
    }
}
