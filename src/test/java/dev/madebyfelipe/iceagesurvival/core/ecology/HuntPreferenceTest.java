package dev.madebyfelipe.iceagesurvival.core.ecology;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.madebyfelipe.iceagesurvival.core.ecology.HuntChoice.Prey;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tabela de dieta e manada que se defende na escolha de presa. */
class HuntPreferenceTest {
    private static final double RADIUS = 64.0;

    /** Porte de uma criatura diante de um Alossauro. */
    private static double vsAllosaurus(String other) {
        return Masses.ratio("allosaurus", other);
    }

    @Test
    void theFavouriteBeatsTheEasiest() {
        // O Compsognathus está mais perto e é mais fácil, mas o Galimimo é a presa preferida do Alossauro.
        Prey compy = new Prey(8, vsAllosaurus("compsognathus"), false, 1.0, true, 0, 1);
        Prey gallimimus = new Prey(30, vsAllosaurus("gallimimus"), false, 1.0, true, 3, 1);
        assertEquals(1, HuntChoice.choose(List.of(compy, gallimimus), RADIUS, 2, Hunger.Drive.HUNTING));
    }

    @Test
    void theLastResortIsTakenWhenNothingElseIsNear() {
        Prey compy = new Prey(8, vsAllosaurus("compsognathus"), false, 1.0, true, 0, 1);
        assertEquals(0, HuntChoice.choose(List.of(compy), RADIUS, 2, Hunger.Drive.HUNTING));
    }

    @Test
    void aDefendedHerdIsTooMuchForThePack() {
        double bronto = vsAllosaurus("brontosaurus");
        Prey inHerd = new Prey(20, bronto, false, 1.0, false, 2, 3);
        assertTrue(HuntChoice.score(inHerd, RADIUS, 3) < 0, "a manada de brontos não é presa do bando");
        Prey triceratopsPair = new Prey(20, vsAllosaurus("triceratops"), false, 1.0, false, 1, 2);
        assertTrue(HuntChoice.score(triceratopsPair, RADIUS, 3) < 0, "nem dois tricerátopos juntos");
    }

    @Test
    void aLoneStegosaurusIsOnTheMenuButTwoAreNot() {
        // A vértebra furada: um Alossauro enfrenta um Estegossauro sozinho; dois juntos, não.
        Prey alone = new Prey(20, vsAllosaurus("stegosaurus"), false, 1.0, true, 3, 1);
        assertTrue(HuntChoice.score(alone, RADIUS, 1) > 0);
        Prey together = new Prey(20, vsAllosaurus("stegosaurus"), false, 1.0, false, 3, 2);
        assertTrue(HuntChoice.score(together, RADIUS, 1) < 0);
    }

    @Test
    void theTyrannosaurusTakesALoneTriceratops() {
        double triceratops = Masses.ratio("tyrannosaurus", "triceratops");
        assertTrue(HuntChoice.score(new Prey(20, triceratops, false, 1.0, true, 3, 1), RADIUS, 1) > 0);
        assertTrue(HuntChoice.score(new Prey(20, triceratops, false, 1.0, false, 3, 2), RADIUS, 1) < 0);
    }

    @Test
    void aLoneHunterShadowsAHerdItWouldNotAttack() {
        // Sozinho, o Alossauro não ataca o Galimimo no meio da manada, mas o acompanha esperando que se desgarre.
        Prey inHerd = new Prey(30, vsAllosaurus("gallimimus"), false, 1.0, false, 3, 3);
        assertEquals(-1, HuntChoice.choose(List.of(inHerd), RADIUS, 1, Hunger.Drive.HUNTING));
        assertEquals(0, HuntChoice.chooseToStalk(List.of(inHerd), RADIUS, 1));
    }

    @Test
    void nothingIsShadowedThatWouldBeTooMuchEvenAlone() {
        // Um Brontossauro, nem desgarrado, é presa do Alossauro sozinho: não vale acompanhar a manada.
        Prey bronto = new Prey(30, vsAllosaurus("brontosaurus"), false, 1.0, false, 2, 3);
        assertEquals(-1, HuntChoice.chooseToStalk(List.of(bronto), RADIUS, 1));
    }

    @Test
    void aStragglerIsHuntedNotShadowed() {
        Prey straggler = new Prey(30, vsAllosaurus("gallimimus"), false, 1.0, true, 3, 1);
        assertEquals(-1, HuntChoice.chooseToStalk(List.of(straggler), RADIUS, 1));
    }

    @Test
    void aPlayerWithAlliesIsDefendedLikeAHerd() {
        double player = vsAllosaurus("player");
        Prey alone = new Prey(10, player, false, 1.0, true, 1, 1);
        Prey withFriends = new Prey(10, player, false, 1.0, false, 1, 6);
        assertTrue(HuntChoice.score(alone, RADIUS, 1) > 0, "sozinho, é presa");
        assertTrue(HuntChoice.score(withFriends, RADIUS, 1) < 0, "com o bando dele por perto, o Alossauro solitário não arrisca");
    }
}
