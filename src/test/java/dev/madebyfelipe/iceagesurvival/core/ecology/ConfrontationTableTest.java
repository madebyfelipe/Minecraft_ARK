package dev.madebyfelipe.iceagesurvival.core.ecology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.madebyfelipe.iceagesurvival.core.ecology.ThreatResponse.Reaction;
import dev.madebyfelipe.iceagesurvival.core.ecology.ThreatResponse.Situation;
import dev.madebyfelipe.iceagesurvival.core.ecology.ThreatResponse.Tuning;
import java.util.function.DoubleSupplier;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Os confrontos que o jogo deve produzir, com a massa real de cada espécie (a da ficha). Os dois lados são avaliados pela mesma conta de força — porte relativo ×
 * grupo ÷ grupo —, então a tabela é o contrato: mudar um limiar que vire uma linha é decisão de
 * design, não ajuste de teste.
 *
 * <p>Colunas: o herbívoro e quantos dele; o predador, quantos dele e se está com fome (caçando o
 * herbívoro) ou saciado (só de passagem); se o herbívoro foge; se o predador cede só de ser
 * encarado; se cede a uma investida. Sem fuga, o herbívoro encara, blefa ou investe.
 */
class ConfrontationTableTest {
    /** Ameaça já perto, sem chegar ao raio de investida: o caso em que a força decide. */
    private static final double DISTANCE = 8.0;
    private static final Tuning HERBIVORE = new Tuning(32, 4, 0.6, 0.2, 0.0, 1.0, 32);
    private static final DoubleSupplier NO_LUCK = () -> 0.99;

    @ParameterizedTest(name = "{1} {0} × {3} {2} (fome {4})")
    @CsvSource({
            // herbívoro,    n, predador,      n, fome,  herbívoro foge, cede ao bufo, cede à investida
            "stegosaurus,   1, velociraptor,  4, true,  false, true,  true",
            "stegosaurus,   1, velociraptor,  1, false, false, true,  true",
            // A vértebra furada: com fome, o Alossauro insiste; saciado, a cauda o afasta.
            "stegosaurus,   1, allosaurus,    1, true,  false, false, false",
            "stegosaurus,   1, allosaurus,    1, false, false, false, true",
            "stegosaurus,   1, inostrancevia, 1, true,  false, true,  true",
            "stegosaurus,   1, tyrannosaurus, 1, true,  true,  false, false",
            "triceratops,   1, utahraptor,    1, true,  false, true,  true",
            "triceratops,   1, utahraptor,    4, true,  false, false, false",
            "triceratops,   1, allosaurus,    1, true,  false, true,  true",
            // O T-Rex e o Tricerátopo se equivalem; dois juntos ele respeita.
            "triceratops,   1, tyrannosaurus, 1, true,  false, false, false",
            "triceratops,   1, tyrannosaurus, 1, false, false, false, true",
            "triceratops,   2, tyrannosaurus, 1, true,  false, true,  true",
            "compsognathus, 6, inostrancevia, 1, true,  true,  false, false",
    })
    void confrontation(String herbivore, int herd, String predator, int pack, boolean committed,
                       boolean herbivoreFlees, boolean staredDown, boolean chargedOff) {
        // Do lado do herbívoro: o caçador e o bando dele contra a manada. Com fome, ele está caçando.
        Situation hunted = new Situation(DISTANCE, true, false, false, false,
                Masses.ratio(herbivore, predator), committed, pack, 0.0);
        Tuning tuning = herbivore.equals("compsognathus") ? new Tuning(16, 0, 0, 0, 0, 0.4, 16) : HERBIVORE;
        Reaction reaction = ThreatResponse.reactToHunter(hunted, tuning, herd, NO_LUCK);
        assertEquals(herbivoreFlees, reaction == Reaction.FLEE, "reação do herbívoro: " + reaction);

        // Do lado do predador: a mesma conta, invertida.
        double power = ThreatResponse.confrontationPower(Masses.ratio(predator, herbivore), herd, pack);
        assertEquals(staredDown, ThreatResponse.deters(power, false, committed), "bufo, força " + power);
        assertEquals(chargedOff, ThreatResponse.deters(power, true, committed), "investida, força " + power);
    }
}
