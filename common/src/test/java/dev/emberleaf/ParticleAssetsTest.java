package dev.emberleaf;

import dev.emberleaf.client.render.EmberleafSpriteRegistry;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies every Emberleaf pixel-art particle sprite and the mod icon exist, are valid PNGs,
 * and have crisp Vanilla+ dimensions with visible alpha pixels.
 */
final class ParticleAssetsTest {

    @Test
    void allParticleSpritesExistAndAreCrispPixelArt() throws IOException {
        Path root = projectRoot();
        Path dir = root.resolve("common/src/main/resources/assets/emberleaf/textures/particle");
        assertTrue(Files.isDirectory(dir), "Missing particle textures directory: " + dir);

        for (String name : EmberleafSpriteRegistry.SPRITE_NAMES) {
            Path png = dir.resolve(name + ".png");
            assertTrue(Files.isRegularFile(png), "Missing particle sprite: " + png);
            BufferedImage img = ImageIO.read(png.toFile());
            assertNotNull(img, "Failed to decode PNG: " + png);
            assertTrue(img.getWidth() == 8 || img.getWidth() == 16,
                    "Sprite must be crisp 8x8 or 16x16 pixel-art: " + name + " was " + img.getWidth());
            assertEquals(img.getWidth(), img.getHeight(), "Sprite must be square: " + name);

            int opaqueOrVisible = 0;
            for (int y = 0; y < img.getHeight(); y++) {
                for (int x = 0; x < img.getWidth(); x++) {
                    if (((img.getRGB(x, y) >>> 24) & 0xFF) > 0) {
                        opaqueOrVisible++;
                    }
                }
            }
            assertTrue(opaqueOrVisible > 0, "Sprite must not be completely empty: " + name);
        }
    }

    @Test
    void modIconExistsAndIsValidSquarePng() throws IOException {
        Path icon = projectRoot().resolve("common/src/main/resources/assets/emberleaf/icon.png");
        assertTrue(Files.isRegularFile(icon), "Missing mod icon: " + icon);
        BufferedImage img = ImageIO.read(icon.toFile());
        assertNotNull(img);
        assertEquals(128, img.getWidth());
        assertEquals(128, img.getHeight());
    }

    private static Path projectRoot() {
        String prop = System.getProperty("emberleaf.projectRoot");
        if (prop != null && !prop.isBlank()) {
            return Path.of(prop);
        }
        Path cwd = Path.of("").toAbsolutePath();
        return Files.isDirectory(cwd.resolve("common")) ? cwd : cwd.getParent();
    }
}
