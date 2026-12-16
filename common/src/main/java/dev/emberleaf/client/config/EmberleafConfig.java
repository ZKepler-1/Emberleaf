package dev.emberleaf.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.emberleaf.EmberleafConstants;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Persistent, auto-migrating JSON configuration for Emberleaf stored at {@code config/emberleaf.json}.
 */
public final class EmberleafConfig {
    public static final int CURRENT_SCHEMA_VERSION = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public int schemaVersion = CURRENT_SCHEMA_VERSION;
    public String preset = EmberleafPreset.SUBTLE_VANILLA.id;
    public boolean masterEnabled = EmberleafPreset.SUBTLE_VANILLA.masterEnabled;
    public int maxParticles = EmberleafPreset.SUBTLE_VANILLA.maxParticles;
    public float maxDistance = EmberleafPreset.SUBTLE_VANILLA.maxDistance;
    public int scanSamplesPerTick = EmberleafPreset.SUBTLE_VANILLA.scanSamplesPerTick;
    public float densityMultiplier = EmberleafPreset.SUBTLE_VANILLA.densityMultiplier;
    public float windStrength = EmberleafPreset.SUBTLE_VANILLA.windStrength;

    // Module toggles
    public boolean fallingLeavesEnabled = true;
    public boolean hearthEmbersEnabled = true;
    public boolean firefliesEnabled = true;
    public boolean caveMotesEnabled = true;
    public boolean rainRipplesEnabled = true;
    public boolean waterfallMistEnabled = true;
    public boolean snowDriftEnabled = true;

    // Governor & QoL
    public boolean autoGovernorEnabled = true;
    public boolean compareToastEnabled = true;
    public boolean dismissedOverlapNotice = false;

    public void applyPreset(EmberleafPreset target) {
        this.preset = target.id;
        this.masterEnabled = target.masterEnabled;
        this.maxParticles = target.maxParticles;
        this.maxDistance = target.maxDistance;
        this.scanSamplesPerTick = target.scanSamplesPerTick;
        this.densityMultiplier = target.densityMultiplier;
        this.windStrength = target.windStrength;
        this.fallingLeavesEnabled = target.fallingLeaves;
        this.hearthEmbersEnabled = target.hearthEmbers;
        this.firefliesEnabled = target.fireflies;
        this.caveMotesEnabled = target.caveMotes;
        this.rainRipplesEnabled = target.rainRipples;
        this.waterfallMistEnabled = target.waterfallMist;
        this.snowDriftEnabled = target.snowDrift;
        this.autoGovernorEnabled = target.autoGovernor;
    }

    public EmberleafPreset currentPreset() {
        return EmberleafPreset.byId(this.preset);
    }

    public void sanitizeAndMigrate() {
        if (this.schemaVersion < CURRENT_SCHEMA_VERSION) {
            // Auto-migrate older configs cleanly while preserving user intent
            this.schemaVersion = CURRENT_SCHEMA_VERSION;
        }
        EmberleafPreset p = EmberleafPreset.byId(this.preset);
        this.preset = p.id;
        this.maxParticles = Math.max(0, Math.min(8192, this.maxParticles));
        this.maxDistance = Math.max(12.0f, Math.min(48.0f, this.maxDistance));
        this.scanSamplesPerTick = Math.max(0, Math.min(256, this.scanSamplesPerTick));
        this.densityMultiplier = Math.max(0.0f, Math.min(2.5f, this.densityMultiplier));
        this.windStrength = Math.max(0.0f, Math.min(2.5f, this.windStrength));
    }

    public static EmberleafConfig loadOrCreate(Path configDir) {
        Path file = configDir.resolve("emberleaf.json");
        if (Files.isRegularFile(file)) {
            try {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                EmberleafConfig parsed = GSON.fromJson(raw, EmberleafConfig.class);
                if (parsed != null) {
                    int originalVersion = parsed.schemaVersion;
                    parsed.sanitizeAndMigrate();
                    if (originalVersion != CURRENT_SCHEMA_VERSION) {
                        parsed.save(configDir);
                    }
                    return parsed;
                }
            } catch (Exception e) {
                EmberleafConstants.LOGGER.warn("Failed to read {}, restoring defaults: {}", file, e.getMessage());
            }
        }
        EmberleafConfig fresh = new EmberleafConfig();
        fresh.sanitizeAndMigrate();
        fresh.save(configDir);
        return fresh;
    }

    public void save(Path configDir) {
        sanitizeAndMigrate();
        try {
            Files.createDirectories(configDir);
            Path file = configDir.resolve("emberleaf.json");
            Path tmp = configDir.resolve("emberleaf.json.tmp");
            Files.writeString(tmp, GSON.toJson(this) + "\n", StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicFallback) {
            try {
                Path file = configDir.resolve("emberleaf.json");
                Files.writeString(file, GSON.toJson(this) + "\n", StandardCharsets.UTF_8);
            } catch (IOException e) {
                EmberleafConstants.LOGGER.warn("Failed to save Emberleaf config: {}", e.getMessage());
            }
        }
    }
}
