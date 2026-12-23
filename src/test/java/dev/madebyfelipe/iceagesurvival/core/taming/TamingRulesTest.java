package dev.madebyfelipe.iceagesurvival.core.taming;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TamingRulesTest {
    @Test
    void bonusPointsScaleWithLevelAndEffectiveness() {
        assertEquals(50, TamingRules.bonusPoints(100, 0.5, 1.0));
        assertEquals(25, TamingRules.bonusPoints(100, 0.5, 0.5));
        assertEquals(0, TamingRules.bonusPoints(100, 0.5, 0.0));
        assertEquals(2, TamingRules.bonusPoints(10, 0.5, 0.5));
    }

    @Test
    void bonusPointsClampEffectiveness() {
        assertEquals(50, TamingRules.bonusPoints(100, 0.5, 3.0));
        assertEquals(0, TamingRules.bonusPoints(100, 0.5, -1.0));
    }

    @Test
    void postureOnlyRecoversAfterARespite() {
        assertEquals(0.0, TamingRules.recoveryPerSecond(200, TamingRules.RECOVERY_DELAY_TICKS - 1));
        assertEquals(200 / TamingRules.RECOVERY_SECONDS,
                TamingRules.recoveryPerSecond(200, TamingRules.RECOVERY_DELAY_TICKS), 1e-9);
    }

    @Test
    void aNetKeepsTheCreatureDownLonger() {
        assertEquals(10.0, TamingRules.risePerSecond(120, 12, false), 1e-9);
        assertEquals(3.0, TamingRules.risePerSecond(120, 12, true), 1e-9);
    }
}
