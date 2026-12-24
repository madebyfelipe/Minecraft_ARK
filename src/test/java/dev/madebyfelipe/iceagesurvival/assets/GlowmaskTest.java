package dev.madebyfelipe.iceagesurvival.assets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class GlowmaskTest {
    private static final Path TEXTURES = Path.of("src/main/resources/assets/iceagesurvival/textures");

    /** O GeckoLib derruba o jogo ao desenhar um modelo cuja máscara de brilho não tem nenhum pixel. */
    @Test
    void everyGlowmaskLightsSomething() throws IOException {
        List<Path> masks;
        try (Stream<Path> files = Files.walk(TEXTURES)) {
            masks = files.filter(file -> file.toString().endsWith("_glowmask.png")).toList();
        }
        assertFalse(masks.isEmpty(), "nenhuma máscara encontrada em " + TEXTURES);
        for (Path mask : masks) {
            assertTrue(lights(ImageIO.read(mask.toFile())), "máscara vazia: " + mask);
        }
    }

    private static boolean lights(BufferedImage image) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (image.getRGB(x, y) >>> 24 != 0) {
                    return true;
                }
            }
        }
        return false;
    }
}
