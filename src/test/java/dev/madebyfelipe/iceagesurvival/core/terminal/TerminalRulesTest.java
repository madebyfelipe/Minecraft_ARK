package dev.madebyfelipe.iceagesurvival.core.terminal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** As contas do terminal de campo (D75): tratar, refazer um animal e o que fica no corpo. */
class TerminalRulesTest {
    @Test
    void treatmentCostsByMissingHealthAndOpenWounds() {
        assertEquals(0, TerminalRules.treatment(0.0, 0), "inteiro não paga");
        assertEquals(1, TerminalRules.treatment(0.5, 0));
        assertEquals(1, TerminalRules.treatment(5.0, 0));
        assertEquals(2, TerminalRules.treatment(5.1, 0));
        assertEquals(4, TerminalRules.treatment(19.0, 0));
        assertEquals(2, TerminalRules.treatment(0.0, 2), "ferida aberta se trata mesmo com a vida cheia");
        assertEquals(5, TerminalRules.treatment(12.0, 2));
        assertEquals(0, TerminalRules.treatment(-3.0, 0), "vida extra não dá troco");
    }

    @Test
    void bringingBackABiggerOrRicherAnimalCostsMore() {
        int compy = TerminalRules.revival(1, 0.003);
        int raptor = TerminalRules.revival(3, 0.02);
        int utah = TerminalRules.revival(8, 0.3);
        int trike = TerminalRules.revival(5, 8.0);
        int rex = TerminalRules.revival(60, 8.0);
        assertEquals(4, compy, "o menor preço");
        assertTrue(raptor >= compy && raptor < utah, "raptor " + raptor);
        assertTrue(utah < trike, "o corpo grande pesa mesmo em quem rende pouca amostra: " + utah + " e " + trike);
        assertTrue(trike < rex, trike + " e " + rex);
        assertEquals(90, rex);
        assertEquals(4, TerminalRules.revival(0, -1.0), "número estragado não sai de graça");
    }

    @Test
    void deathTakesHalfRoundedInFavorOfThePlayer() {
        assertEquals(0, TerminalRules.leftBehind(0));
        assertEquals(0, TerminalRules.leftBehind(1));
        assertEquals(1, TerminalRules.leftBehind(3));
        assertEquals(32, TerminalRules.leftBehind(64));
        assertEquals(0, TerminalRules.leftBehind(-5));
    }

    @Test
    void numbersHaveTwoDigitsAndVaryFromPlaceToPlace() {
        Set<Integer> seen = new HashSet<>();
        for (int x = -2000; x <= 2000; x += 250) {
            for (int z = -2000; z <= 2000; z += 250) {
                int number = TerminalRules.number(x, 70, z);
                assertTrue(number >= 10 && number <= 99, x + " " + z + " = " + number);
                assertEquals(number, TerminalRules.number(x, 70, z));
                seen.add(number);
            }
        }
        assertTrue(seen.size() > 60, "só " + seen.size() + " números diferentes");
    }
}
