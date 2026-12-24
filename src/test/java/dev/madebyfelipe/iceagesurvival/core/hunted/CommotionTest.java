package dev.madebyfelipe.iceagesurvival.core.hunted;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.madebyfelipe.iceagesurvival.core.firearms.Firearm;
import org.junit.jupiter.api.Test;

class CommotionTest {
    /** Quantos segundos até alguém responder; −1 se em dez minutos ninguém vem. */
    private static int until(double tonnes, double reach, int every) {
        Commotion commotion = new Commotion();
        for (int second = 1; second <= 600; second++) {
            if (reach > 0.0 && second % every == 0) {
                commotion.noise(reach);
            }
            commotion.second(tonnes, true);
            if (commotion.calls()) {
                return second;
            }
        }
        return -1;
    }

    @Test
    void onFootAndQuietNothingComes() {
        assertEquals(-1, until(0.0, 0.0, 1));
        assertEquals(-1, until(0.0, Firearm.HANDGUN.loudness() * 0.3, 1), "a pistola com silenciador chamou");
        assertEquals(-1, until(1.2, 0.0, 1), "três raptores chamaram");
    }

    @Test
    void theHeavierTheGunTheSoonerItComes() {
        int rifle = until(0.0, Firearm.ANTI_TANK_RIFLE.loudness(), 2);
        int machineGun = until(0.0, Firearm.HEAVY_MACHINE_GUN.loudness(), 1);
        int handgun = until(0.0, Firearm.HANDGUN.loudness(), 1);
        assertTrue(rifle >= 8 && rifle <= 12, "antitanque " + rifle);
        assertTrue(machineGun > 5 && machineGun < 12, "metralhadora " + machineGun);
        assertTrue(handgun > 2 * machineGun, "pistola " + handgun);
        assertEquals(-1, until(0.0, Firearm.HANDGUN.loudness(), 8), "um tiro de pistola de vez em quando chamou");
    }

    @Test
    void oneGiantIsBearableTwoAreNot() {
        assertEquals(-1, until(7.0, 0.0, 1), "um T-Rex só andando já chamou");
        assertTrue(until(14.0, 0.0, 1) > 60, "dois chamam, mas não na hora");
        assertTrue(until(7.0, Firearm.SHOTGUN.loudness(), 4) > 0, "um T-Rex e alguns tiros não chamaram");
    }

    @Test
    void standingStillItFades() {
        Commotion commotion = new Commotion();
        for (int i = 0; i < 300; i++) {
            commotion.second(7.0, true);
        }
        double walking = commotion.value();
        assertTrue(walking > 50, "valor " + walking);
        for (int i = 0; i < 60; i++) {
            commotion.second(7.0, false);
        }
        assertTrue(commotion.value() < walking - 20);
    }

    @Test
    void anAnswerIsFollowedByALull() {
        Commotion commotion = new Commotion();
        for (int i = 0; i < 20; i++) {
            commotion.noise(112.0);
            commotion.second(0.0, false);
        }
        assertTrue(commotion.calls());
        commotion.answered(true);
        for (int i = 0; i < Commotion.LULL - 1; i++) {
            commotion.noise(112.0);
            commotion.second(0.0, false);
            assertFalse(commotion.calls(), "veio outro logo atrás");
        }
        commotion.second(0.0, false);
        assertTrue(commotion.calls());
    }

    @Test
    void whatComesIsAtLeastAsBig() {
        assertEquals(1.5, Commotion.answerMass(0.0));
        assertEquals(2.0, Commotion.answerMass(2.0));
        assertEquals(6.5, Commotion.answerMass(16.0), "nenhum predador pesa como o Brontossauro");
    }
}
