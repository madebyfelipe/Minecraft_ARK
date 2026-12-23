package dev.madebyfelipe.iceagesurvival.core.ecology;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** As massas que valem no jogo: a da ficha da espécie, ou a real de quem é do vanilla. */
final class Masses {
    private static final Path SPECIES = Path.of("src/main/resources/data/iceagesurvival/iceagesurvival/species");

    private Masses() {
    }

    static double of(String name) {
        return switch (name) {
            case "player", "pig", "rabbit", "chicken", "frog", "salmon" ->
                    VanillaMass.of("minecraft:" + name, 1.0, 1.0);
            default -> {
                try (Reader reader = Files.newBufferedReader(SPECIES.resolve(name + ".json"))) {
                    yield JsonParser.parseReader(reader).getAsJsonObject().get("mass").getAsDouble();
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        };
    }

    /** Porte de {@code other} diante de {@code own}. */
    static double ratio(String own, String other) {
        return ThreatResponse.sizeRatio(of(own), of(other));
    }
}
