package dev.madebyfelipe.iceagesurvival.core.biotech;

import java.util.Locale;

/** As linhas da árvore de biotecnologia: para que serve o que se fabrica. A ordem é a da tela. */
public enum ResearchLine {
    HUNT, HIDE, TAME, WEAR, BASE;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static ResearchLine byId(String id) {
        for (ResearchLine line : values()) {
            if (line.id().equals(id)) {
                return line;
            }
        }
        throw new IllegalArgumentException("linha desconhecida: " + id);
    }
}
