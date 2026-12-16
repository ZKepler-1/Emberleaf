import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Deterministic pixel-art asset generator for Emberleaf (strictly Vanilla+ aesthetic, zero blur).
 * Run via: java tools/GenerateEmberleafAssets.java
 */
public final class GenerateEmberleafAssets {
    public static void main(String[] args) throws IOException {
        Path particleDir = Path.of("common/src/main/resources/assets/emberleaf/textures/particle");
        Path iconPath = Path.of("common/src/main/resources/assets/emberleaf/icon.png");
        Files.createDirectories(particleDir);

        // 1. Falling Leaves (8x8 crisp silhouettes, grayscale for biome tinting except cherry & pale)
        writeGrid(particleDir.resolve("leaf_oak.png"), new String[]{
                "........",
                "...21...",
                "..2112..",
                ".21131..",
                ".11322..",
                "..223...",
                "...3....",
                "........"
        }, new int[]{0, 0xFFF4F4F4, 0xFFD4D4D4, 0xFFA6A6A6});

        writeGrid(particleDir.resolve("leaf_birch.png"), new String[]{
                "........",
                "....1...",
                "...112..",
                "..1132..",
                "..232...",
                ".232....",
                "..3.....",
                "........"
        }, new int[]{0, 0xFFF7F7F7, 0xFFD9D9D9, 0xFFB0B0B0});

        writeGrid(particleDir.resolve("leaf_spruce.png"), new String[]{
                "........",
                "....2...",
                "...12...",
                "..213...",
                "..32....",
                ".32.....",
                "........",
                "........"
        }, new int[]{0, 0xFFEFEFEF, 0xFFCCCCCC, 0xFF9C9C9C});

        writeGrid(particleDir.resolve("leaf_cherry.png"), new String[]{
                "........",
                "..11....",
                ".1122...",
                ".1223...",
                "..233...",
                "...3....",
                "........",
                "........"
        }, new int[]{0, 0xFFFCE0EA, 0xFFF4A9C7, 0xFFDC7FA5});

        writeGrid(particleDir.resolve("leaf_pale.png"), new String[]{
                "........",
                "...21...",
                "..2112..",
                "..1322..",
                "..232...",
                "...3....",
                "........",
                "........"
        }, new int[]{0, 0xFFD8DAD2, 0xFFB5B9B0, 0xFF8C9087});

        // 2. Hearth Embers (8x8 crisp glowing sparks)
        writeGrid(particleDir.resolve("ember_warm_0.png"), new String[]{
                "........",
                "........",
                "...3....",
                "..212...",
                "..323...",
                "........",
                "........",
                "........"
        }, new int[]{0, 0xFFFFF6CC, 0xFFFF9E33, 0xB8E64E12});

        writeGrid(particleDir.resolve("ember_warm_1.png"), new String[]{
                "........",
                "...3....",
                "...2....",
                "...1....",
                "...2....",
                "...3....",
                "........",
                "........"
        }, new int[]{0, 0xFFFFF3B8, 0xFFFF8822, 0xA8DF4510});

        writeGrid(particleDir.resolve("ember_soul.png"), new String[]{
                "........",
                "........",
                "...3....",
                "..212...",
                "..323...",
                "........",
                "........",
                "........"
        }, new int[]{0, 0xFFE8FFFF, 0xFF5AE8F7, 0xB81AA5CA});

        // 3. Living Fireflies & Cave Motes (8x8)
        writeGrid(particleDir.resolve("firefly_glow.png"), new String[]{
                "........",
                "...33...",
                "..3223..",
                ".321123.",
                ".321123.",
                "..3223..",
                "...33...",
                "........"
        }, new int[]{0, 0xFFFCFFD0, 0x82D8FF75, 0x32B5F058});

        writeGrid(particleDir.resolve("cave_mote.png"), new String[]{
                "........",
                "........",
                "........",
                "...12...",
                "...21...",
                "........",
                "........",
                "........"
        }, new int[]{0, 0xB8EAE4D5, 0x6ECAC2B2});

        writeGrid(particleDir.resolve("cave_spore.png"), new String[]{
                "........",
                "........",
                "...2....",
                "..212...",
                "...2....",
                "........",
                "........",
                "........"
        }, new int[]{0, 0xD8D2F5AE, 0x729ED678});

        // 4. Water Rain Ripples (16x16 concentric pixel rings, 3 animation frames)
        writeRing(particleDir.resolve("rain_ripple_0.png"), 16, 2.5, 0.85, 0xAADDF0FF);
        writeRing(particleDir.resolve("rain_ripple_1.png"), 16, 4.6, 0.80, 0x82D8ECFF);
        writeRing(particleDir.resolve("rain_ripple_2.png"), 16, 6.5, 0.78, 0x4ED2E8FF);

        // 5. Waterfall Mist (16x16 crisp Vanilla+ stepped pixel cloud, low opacity)
        writeGrid(particleDir.resolve("waterfall_mist.png"), new String[]{
                "................",
                "................",
                ".....3333.......",
                "...33222233.....",
                "..3222112223....",
                "..32111111233...",
                ".322111111223...",
                ".3211111111223..",
                ".3211111111223..",
                ".322111111223...",
                "..32211112223...",
                "..3322222223....",
                "....3322233.....",
                "......333.......",
                "................",
                "................"
        }, new int[]{0, 0x56F2F8FF, 0x34E4F1FF, 0x1AD6E8FF});

        // 6. Snow Drift (8x8)
        writeGrid(particleDir.resolve("snow_drift_0.png"), new String[]{
                "........",
                "........",
                "........",
                "...11...",
                "...12...",
                "........",
                "........",
                "........"
        }, new int[]{0, 0xF0F7FCFF, 0xB8DCEEFF});

        writeGrid(particleDir.resolve("snow_drift_1.png"), new String[]{
                "........",
                "........",
                "...2....",
                "..212...",
                "...2....",
                "........",
                "........",
                "........"
        }, new int[]{0, 0xF8FFFFFF, 0xB0D8F0FF});

        // 7. Clean pixel-art icon (16x16 design upscaled 8x to 128x128 with nearest-neighbor, zero text)
        writeIcon(iconPath, 8);

        System.out.println("Generated 17 Emberleaf particle sprites + 128x128 pixel-art icon.");
    }

    private static void writeGrid(Path path, String[] rows, int[] palette) throws IOException {
        int h = rows.length;
        int w = rows[0].length();
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            String row = rows[y];
            for (int x = 0; x < w; x++) {
                char c = row.charAt(x);
                int idx = (c >= '1' && c <= '9') ? (c - '0') : 0;
                img.setRGB(x, y, idx < palette.length ? palette[idx] : 0);
            }
        }
        ImageIO.write(img, "PNG", path.toFile());
    }

    private static void writeRing(Path path, int size, double radius, double halfWidth, int argb) throws IOException {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        double center = (size - 1) * 0.5;
        int alpha = (argb >>> 24) & 0xFF;
        int rgb = argb & 0x00FFFFFF;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double dist = Math.hypot(x - center, y - center);
                double delta = Math.abs(dist - radius);
                if (delta <= halfWidth) {
                    int a = delta <= halfWidth * 0.55 ? alpha : (alpha * 55) / 100;
                    img.setRGB(x, y, (a << 24) | rgb);
                } else {
                    img.setRGB(x, y, 0);
                }
            }
        }
        ImageIO.write(img, "PNG", path.toFile());
    }

    private static void writeIcon(Path path, int scale) throws IOException {
        // 16x16 crisp Vanilla+ emblem:
        // Deep night-blue backdrop (#0E1525 / #080D18 border) for high contrast at 48x48,
        // emerald leaf with subtle dark outline, glowing ember tip (#FF6A1A -> #FFD166 -> #FFF6CE)
        // at upper-right, and 4 floating spark/firefly pixels around it. Zero text.
        String[] design = {
                "0000000000000000",
                "0111111111111110",
                "011111111112B110",
                "011C11112268A210",
                "0111112235678210",
                "0111123445662110",
                "0111234543521190",
                "0112345434211110",
                "0112344342111110",
                "0112334321111C10",
                "0111233211111110",
                "0111222111111110",
                "0112321111911110",
                "0123211111111110",
                "0111111111111110",
                "0000000000000000"
        };
        int w = 16 * scale;
        int h = 16 * scale;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int gy = 0; gy < 16; gy++) {
            for (int gx = 0; gx < 16; gx++) {
                int c = switch (design[gy].charAt(gx)) {
                    case '0' -> 0xFF080D18; // outer night-blue border
                    case '1' -> 0xFF0E1525; // deep night-blue backdrop
                    case '2' -> 0xFF0B2219; // subtle dark leaf outline
                    case '3' -> 0xFF246E3C; // deep emerald shadow
                    case '4' -> 0xFF3EA854; // vibrant leaf mid green
                    case '5' -> 0xFF72DA6E; // crisp leaf highlight
                    case '6' -> 0xFFFF6A1A; // warm ember edge
                    case '7' -> 0xFFFFA834; // bright ember orange-gold
                    case '8' -> 0xFFFFD166; // golden ember glow
                    case 'A' -> 0xFFFFF6CE; // incandescent tip core
                    case 'B' -> 0xFFFF9638; // floating hot spark near tip
                    case '9' -> 0xFFFFB84D; // floating ember spark
                    case 'C' -> 0xFFE8FF7A; // floating firefly spark
                    default -> 0xFF0E1525;
                };
                for (int dy = 0; dy < scale; dy++) {
                    for (int dx = 0; dx < scale; dx++) {
                        img.setRGB(gx * scale + dx, gy * scale + dy, c);
                    }
                }
            }
        }
        ImageIO.write(img, "PNG", path.toFile());
    }
}
