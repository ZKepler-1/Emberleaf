package dev.emberleaf.client.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies JSON persistence, clamping, preset application, and schema auto-migration.
 */
final class ConfigPersistenceTest {

    @Test
    void loadsDefaultsAndRoundTripsCustomConfig(@TempDir Path tempDir) {
        EmberleafConfig cfg = EmberleafConfig.loadOrCreate(tempDir);
        assertEquals(EmberleafPreset.SUBTLE_VANILLA.id, cfg.preset);
        assertTrue(cfg.masterEnabled);
        assertTrue(Files.isRegularFile(tempDir.resolve("emberleaf.json")));

        cfg.applyPreset(EmberleafPreset.LOW_END_POTATO);
        cfg.fallingLeavesEnabled = false;
        cfg.save(tempDir);

        EmberleafConfig reloaded = EmberleafConfig.loadOrCreate(tempDir);
        assertEquals(EmberleafPreset.LOW_END_POTATO.id, reloaded.preset);
        assertEquals(768, reloaded.maxParticles);
        assertFalse(reloaded.fallingLeavesEnabled);
        assertFalse(reloaded.waterfallMistEnabled);
    }

    @Test
    void autoMigratesLegacySchemaAndClampsOutOfRangeValues(@TempDir Path tempDir) throws IOException {
        Files.writeString(tempDir.resolve("emberleaf.json"), """
                {
                  "schemaVersion": 0,
                  "preset": "cinematic",
                  "maxParticles": 999999,
                  "maxDistance": 2.0,
                  "densityMultiplier": 99.0
                }
                """, StandardCharsets.UTF_8);

        EmberleafConfig migrated = EmberleafConfig.loadOrCreate(tempDir);
        assertEquals(EmberleafConfig.CURRENT_SCHEMA_VERSION, migrated.schemaVersion);
        assertEquals(8192, migrated.maxParticles);
        assertEquals(12.0f, migrated.maxDistance);
        assertEquals(2.5f, migrated.densityMultiplier);
    }
}
