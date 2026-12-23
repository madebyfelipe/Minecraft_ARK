package dev.madebyfelipe.iceagesurvival.core.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.madebyfelipe.iceagesurvival.core.combat.StrikeTimeline.Phase;
import java.util.List;
import org.junit.jupiter.api.Test;

class StrikeTimelineTest {
    private static final StrikeMove BITE = new StrikeMove("bite", StrikeMove.Shape.BITE, 0, 1.5, 100, 6, 2, 8, 10,
            1, 0, 0, 0, false, 1);
    private static final StrikeMove LUNGE = new StrikeMove("lunge", StrikeMove.Shape.LUNGE, 3, 8, 100, 12, 10, 14, 80,
            1.4, 1.1, 0.4, 0.3, true, 2);

    private final StrikeTimeline timeline = new StrikeTimeline(List.of(BITE, LUNGE));

    private void tick(int times) {
        for (int i = 0; i < times; i++) {
            timeline.tick();
        }
    }

    @Test
    void picksTheMoveThatReaches() {
        assertSame(BITE, timeline.choose(0.5, () -> 0.99));
        assertSame(LUNGE, timeline.choose(5, () -> 0.0));
        assertNull(timeline.choose(2, () -> 0.5), "entre a mordida e o bote não há golpe");
        assertNull(timeline.choose(20, () -> 0.5));
    }

    @Test
    void goesThroughWindupStrikeAndRecovery() {
        assertTrue(timeline.start(BITE));
        assertEquals(Phase.WINDUP, timeline.phase());
        assertEquals(6, timeline.windupLeft());
        assertFalse(timeline.start(LUNGE), "não emenda um golpe no outro");
        tick(6);
        assertTrue(timeline.launching());
        tick(1);
        assertEquals(Phase.ACTIVE, timeline.phase());
        assertFalse(timeline.launching());
        tick(1);
        assertEquals(Phase.RECOVERY, timeline.phase());
        tick(8);
        assertEquals(Phase.IDLE, timeline.phase());
    }

    @Test
    void theSameMoveWaitsItsCooldown() {
        timeline.start(BITE);
        tick(BITE.totalTicks());
        assertNull(timeline.choose(0.5, () -> 0.0));
        tick(BITE.cooldown());
        assertSame(BITE, timeline.choose(0.5, () -> 0.0));
    }

    @Test
    void aHardHitInterruptsTheWindupButNotTheLeap() {
        timeline.start(LUNGE);
        assertTrue(timeline.stagger(10));
        assertEquals(Phase.STAGGER, timeline.phase());
        assertFalse(timeline.start(BITE));
        tick(10);
        assertEquals(Phase.IDLE, timeline.phase());
        assertNull(timeline.choose(5, () -> 0.0), "o bote interrompido também espera");

        StrikeTimeline airborne = new StrikeTimeline(List.of(LUNGE));
        airborne.start(LUNGE);
        for (int i = 0; i < LUNGE.windup(); i++) {
            airborne.tick();
        }
        assertFalse(airborne.stagger(10));
        assertEquals(Phase.ACTIVE, airborne.phase());
    }

    @Test
    void theArcIsMeasuredFromTheFront() {
        assertTrue(BITE.inArc(49));
        assertTrue(BITE.inArc(-49));
        assertTrue(BITE.inArc(359));
        assertFalse(BITE.inArc(51));
        assertFalse(BITE.inArc(180));
    }
}
