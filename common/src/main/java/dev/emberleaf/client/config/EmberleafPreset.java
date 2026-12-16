package dev.emberleaf.client.config;

/**
 * The four built-in Emberleaf visual & performance profiles.
 */
public enum EmberleafPreset {
    SUBTLE_VANILLA(
            "subtle_vanilla",
            true,
            2048,
            28.0f,
            150,
            1.0f,
            1.0f,
            true,
            true,
            true,
            true,
            true,
            true,
            true,
            true
    ),
    CINEMATIC(
            "cinematic",
            true,
            4096,
            36.0f,
            240,
            1.65f,
            1.25f,
            true,
            true,
            true,
            true,
            true,
            true,
            true,
            true
    ),
    LOW_END_POTATO(
            "low_end_potato",
            true,
            768,
            20.0f,
            72,
            0.65f,
            0.85f,
            true,
            true,
            true,
            true,
            true,
            false,
            true,
            true
    ),
    DISABLED(
            "disabled",
            false,
            0,
            16.0f,
            0,
            0.0f,
            0.0f,
            false,
            false,
            false,
            false,
            false,
            false,
            false,
            false
    );

    public final String id;
    public final boolean masterEnabled;
    public final int maxParticles;
    public final float maxDistance;
    public final int scanSamplesPerTick;
    public final float densityMultiplier;
    public final float windStrength;
    public final boolean fallingLeaves;
    public final boolean hearthEmbers;
    public final boolean fireflies;
    public final boolean caveMotes;
    public final boolean rainRipples;
    public final boolean waterfallMist;
    public final boolean snowDrift;
    public final boolean autoGovernor;

    EmberleafPreset(
            String id,
            boolean masterEnabled,
            int maxParticles,
            float maxDistance,
            int scanSamplesPerTick,
            float densityMultiplier,
            float windStrength,
            boolean fallingLeaves,
            boolean hearthEmbers,
            boolean fireflies,
            boolean caveMotes,
            boolean rainRipples,
            boolean waterfallMist,
            boolean snowDrift,
            boolean autoGovernor
    ) {
        this.id = id;
        this.masterEnabled = masterEnabled;
        this.maxParticles = maxParticles;
        this.maxDistance = maxDistance;
        this.scanSamplesPerTick = scanSamplesPerTick;
        this.densityMultiplier = densityMultiplier;
        this.windStrength = windStrength;
        this.fallingLeaves = fallingLeaves;
        this.hearthEmbers = hearthEmbers;
        this.fireflies = fireflies;
        this.caveMotes = caveMotes;
        this.rainRipples = rainRipples;
        this.waterfallMist = waterfallMist;
        this.snowDrift = snowDrift;
        this.autoGovernor = autoGovernor;
    }

    public String translationKey() {
        return "emberleaf.preset." + this.id;
    }

    public EmberleafPreset next() {
        EmberleafPreset[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }

    public static EmberleafPreset byId(String id) {
        if (id == null) {
            return SUBTLE_VANILLA;
        }
        for (EmberleafPreset p : values()) {
            if (p.id.equalsIgnoreCase(id) || p.name().equalsIgnoreCase(id)) {
                return p;
            }
        }
        return SUBTLE_VANILLA;
    }
}
