package dev.madebyfelipe.iceagesurvival.core.firearms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.madebyfelipe.iceagesurvival.core.firearms.Ballistics.Target;
import dev.madebyfelipe.iceagesurvival.core.firearms.Ballistics.Zone;
import org.junit.jupiter.api.Test;

class BallisticsTest {
    private static final double CLOSE = 3.0;
    /** Longe para a escopeta, dentro do alcance cheio das outras. */
    private static final double FAR = 12.0;

    /** Tiros inteiros no corpo até a vida acabar, aplicando o dano convertido como o jogo aplica. */
    private static int shots(Firearm gun, double distance, Target target, double health) {
        int shots = 0;
        while (health > 0) {
            health -= (float) Ballistics.damage(gun, distance, target, false);
            shots++;
        }
        return shots;
    }

    @Test
    void eachGunTakesItsNumberOfShotsOnARaptor() {
        // Raptor marrom/verde do DC2: 800 de vida.
        Target raptor = new Target(16, 800, false);
        assertEquals(2, shots(Firearm.HANDGUN, FAR, raptor, 16));
        assertEquals(4, shots(Firearm.SUBMACHINE_GUN, FAR, raptor, 16));
        assertEquals(1, shots(Firearm.SHOTGUN, CLOSE, raptor, 16));
        assertEquals(2, shots(Firearm.HEAVY_MACHINE_GUN, FAR, raptor, 16));
        assertEquals(1, shots(Firearm.SOLID_CANNON, FAR, raptor, 16));
        assertEquals(1, shots(Firearm.ANTI_TANK_RIFLE, FAR, raptor, 16));
    }

    @Test
    void redRaptorTakesTwiceAsMany() {
        Target red = new Target(110, 1600, false);
        assertEquals(4, shots(Firearm.HANDGUN, FAR, red, 110));
        assertEquals(8, shots(Firearm.SUBMACHINE_GUN, FAR, red, 110));
        assertEquals(2, shots(Firearm.SHOTGUN, CLOSE, red, 110));
        assertEquals(4, shots(Firearm.HEAVY_MACHINE_GUN, FAR, red, 110));
        assertEquals(2, shots(Firearm.SOLID_CANNON, FAR, red, 110));
        assertEquals(1, shots(Firearm.ANTI_TANK_RIFLE, FAR, red, 110));
    }

    @Test
    void allosaurusHideHoldsTheLightWeapons() {
        // DC2: a pistola faz 80 no Alossauro (5000 de vida); o canhão e o antitanque passam inteiros.
        assertEquals(80.0, Ballistics.dc2Damage(Firearm.HANDGUN, FAR, true, false), 1e-9);
        assertEquals(63, Ballistics.hitsToKill(Firearm.HANDGUN, FAR, 5000, true));
        assertEquals(21, Ballistics.hitsToKill(Firearm.SHOTGUN, CLOSE, 5000, true));
        assertEquals(12, Ballistics.hitsToKill(Firearm.HEAVY_MACHINE_GUN, FAR, 5000, true));
        assertEquals(4, Ballistics.hitsToKill(Firearm.SOLID_CANNON, FAR, 5000, true));
        assertEquals(3, Ballistics.hitsToKill(Firearm.ANTI_TANK_RIFLE, FAR, 5000, true));
        Target allosaurus = new Target(160, 5000, true);
        assertEquals(12, shots(Firearm.HEAVY_MACHINE_GUN, FAR, allosaurus, 160));
        assertEquals(4, shots(Firearm.SOLID_CANNON, FAR, allosaurus, 160));
    }

    @Test
    void theShotgunIsTheBestUpCloseAndTheWorstFromAfar() {
        assertEquals(1200, Firearm.SHOTGUN.dc2Damage(2.0), 1e-9);
        for (Firearm gun : new Firearm[] {Firearm.HANDGUN, Firearm.SUBMACHINE_GUN, Firearm.HEAVY_MACHINE_GUN}) {
            assertTrue(perSecond(Firearm.SHOTGUN, 2.0) > 0.7 * perSecond(gun, 2.0) || gun.automatic(), gun.id());
            assertTrue(perSecond(Firearm.SHOTGUN, 26.0) < 0.5 * perSecond(gun, 26.0), gun.id());
        }
    }

    private static double perSecond(Firearm gun, double distance) {
        return gun.dc2Damage(distance) * 20.0 / gun.interval();
    }

    @Test
    void damageNeverGrowsWithDistanceAndEndsAtTheFarValue() {
        for (Firearm gun : Firearm.values()) {
            double last = gun.dc2Damage(0.0);
            for (double distance = 0.0; distance <= gun.range(); distance += 1.0) {
                double now = gun.dc2Damage(distance);
                assertTrue(now <= last + 1e-9, gun.id() + " cresce em " + distance);
                last = now;
            }
            assertEquals(gun.dc2Damage(0.0), gun.dc2Damage(gun.fullRange()), 1e-9, gun.id());
            assertEquals(gun.dc2Damage(gun.range()), gun.dc2Damage(gun.range() + 50.0), 1e-9, gun.id());
        }
    }

    @Test
    void onlyThePelletsThatHitCount() {
        assertEquals(1200.0 * 3 / 8, Firearm.SHOTGUN.dc2Damage(2.0, 3), 1e-9);
        assertEquals(1200.0, Firearm.SHOTGUN.dc2Damage(2.0, 20), 1e-9);
        assertEquals(400.0, Firearm.HANDGUN.dc2Damage(2.0, 1), 1e-9);
    }

    @Test
    void whereTheShotLandsMatters() {
        Target raptor = new Target(16, 800, false);
        double body = part(Firearm.HANDGUN, Zone.BODY, 1.0, raptor);
        assertEquals(1.75 * body, part(Firearm.HANDGUN, Zone.HEAD, 1.0, raptor), 1e-9);
        assertTrue(part(Firearm.HANDGUN, Zone.NECK, 1.0, raptor) > body);
        assertTrue(part(Firearm.HANDGUN, Zone.LIMB, 1.0, raptor) < body);
        // Na cabeça do Alossauro o couro segura menos a arma leve.
        Target allosaurus = new Target(160, 5000, true);
        assertEquals(1.75 * 2.0 * part(Firearm.HANDGUN, Zone.BODY, 1.0, allosaurus),
                part(Firearm.HANDGUN, Zone.HEAD, 1.0, allosaurus), 1e-9);
        // O crânio do Triceratops é o pior lugar para mirar.
        assertTrue(part(Firearm.ANTI_TANK_RIFLE, Zone.HEAD, 0.35, allosaurus)
                < part(Firearm.ANTI_TANK_RIFLE, Zone.BODY, 0.35, allosaurus));
    }

    private static double part(Firearm gun, Zone zone, double skull, Target target) {
        return Ballistics.damage(gun, CLOSE, 1, zone, skull, target, false);
    }

    @Test
    void theZoneComesFromTheNameOfThePart() {
        assertEquals(Zone.HEAD, Zone.of("head"));
        assertEquals(Zone.NECK, Zone.of("neck_upper"));
        assertEquals(Zone.LIMB, Zone.of("tail_base"));
        assertEquals(Zone.BODY, Zone.of("torso"));
    }

    @Test
    void rageHoldsThreeQuartersOfEveryShot() {
        Target raptor = new Target(16, 800, false);
        double calm = Ballistics.damage(Firearm.ANTI_TANK_RIFLE, FAR, raptor, false);
        double enraged = Ballistics.damage(Firearm.ANTI_TANK_RIFLE, FAR, raptor, true);
        assertEquals(calm * 0.25, enraged, 1e-9);
    }

    @Test
    void creaturesWithoutTheBlockUseTheRaptorScale() {
        Target generic = Target.generic();
        assertEquals(8.0, Ballistics.damage(Firearm.HANDGUN, FAR, generic, false), 1e-9);
        assertEquals(40.0, Ballistics.damage(Firearm.ANTI_TANK_RIFLE, FAR, generic, false), 1e-9);
    }

    @Test
    void strongerIndividualsTakeMoreShots() {
        Target raptor = new Target(16, 800, false, 16 * 1.6);
        // Um raptor de nível alto com 60% a mais de vida aguenta mais que os 2 tiros de pistola do nível 1.
        assertTrue(shots(Firearm.HANDGUN, FAR, raptor, 16 * 1.6) > 2);
    }

    @Test
    void levelGrowsShotsByTheSquareRootOfHealth() {
        // Raptor com 4× a vida base: o tiro dobra, e ele aguenta o dobro dos tiros do nível 1 (4), não o quádruplo.
        Target strong = new Target(16, 800, false, 64);
        assertEquals(2.0, strong.levelFactor(), 1e-9);
        assertEquals(4, shots(Firearm.HANDGUN, FAR, strong, 64));
        // Compsognathus de nível alto (34 de vida, base 8): três tiros de pistola em vez de cinco.
        assertEquals(3, shots(Firearm.HANDGUN, FAR, new Target(8, 400, false, 34), 34));
        // Vida abaixo da base (filhote) não enfraquece o tiro.
        assertEquals(1.0, new Target(16, 800, false, 8).levelFactor(), 1e-9);
    }

    @Test
    void onlyTheLightWeaponsAreHeldByTheHide() {
        for (Firearm gun : Firearm.values()) {
            boolean held = Ballistics.dc2Damage(gun, FAR, true, false) < gun.dc2Damage(FAR);
            assertEquals(gun.light(), held, gun.id());
        }
        assertTrue(Firearm.HANDGUN.light() && Firearm.SHOTGUN.light() && Firearm.SUBMACHINE_GUN.light());
    }
}
