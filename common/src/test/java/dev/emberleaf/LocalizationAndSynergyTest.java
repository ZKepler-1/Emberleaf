package dev.emberleaf;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.emberleaf.client.compat.SynergyDetector;
import dev.emberleaf.platform.EmberleafPlatform;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies full en_us / pt_br localization key parity and clean Ferrum / visual-overlap detection.
 */
final class LocalizationAndSynergyTest {

    @Test
    void enUsAndPtBrHaveExactKeyParity() throws IOException {
        Path langDir = projectRoot().resolve("common/src/main/resources/assets/emberleaf/lang");
        JsonObject en = JsonParser.parseString(Files.readString(langDir.resolve("en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject pt = JsonParser.parseString(Files.readString(langDir.resolve("pt_br.json"), StandardCharsets.UTF_8)).getAsJsonObject();

        Set<String> enKeys = en.keySet();
        Set<String> ptKeys = pt.keySet();
        assertTrue(enKeys.size() >= 25, "Expected complete localization table");
        assertEquals(enKeys, ptKeys, "en_us.json and pt_br.json must have identical translation keys");

        for (String key : enKeys) {
            assertFalse(en.get(key).getAsString().isBlank(), "Blank en_us entry: " + key);
            assertFalse(pt.get(key).getAsString().isBlank(), "Blank pt_br entry: " + key);
        }
    }

    @Test
    void synergyDetectorReportsFerrumAndVisualOverlapsCleanly() {
        EmberleafPlatform previous = EmberleafPlatform.get();
        try {
            EmberleafPlatform.register(new StubPlatform(Set.of("ferrum", "fallingleaves", "visuality", "sodium")));
            assertTrue(SynergyDetector.isFerrumLoaded());
            assertTrue(SynergyDetector.isSodiumLoaded());
            assertTrue(SynergyDetector.isFallingLeavesModLoaded());
            assertEquals(List.of("Falling Leaves", "Visuality"), SynergyDetector.detectOverlappingVisualMods());

            EmberleafPlatform.register(new StubPlatform(Set.of("sodium", "iris")));
            assertFalse(SynergyDetector.isFerrumLoaded());
            assertTrue(SynergyDetector.isIrisLoaded());
            assertTrue(SynergyDetector.detectOverlappingVisualMods().isEmpty());
        } finally {
            EmberleafPlatform.register(previous);
        }
    }

    private static Path projectRoot() {
        String prop = System.getProperty("emberleaf.projectRoot");
        if (prop != null && !prop.isBlank()) {
            return Path.of(prop);
        }
        Path cwd = Path.of("").toAbsolutePath();
        return Files.isDirectory(cwd.resolve("common")) ? cwd : cwd.getParent();
    }

    private record StubPlatform(Set<String> mods) implements EmberleafPlatform {
        @Override public String loaderName() { return "stub"; }
        @Override public boolean isModLoaded(String modId) { return mods.contains(modId); }
        @Override public Path configDir() { return Path.of("config"); }
        @Override public boolean isDevelopmentEnvironment() { return true; }
    }
}
