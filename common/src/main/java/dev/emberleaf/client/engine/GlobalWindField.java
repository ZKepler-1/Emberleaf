package dev.emberleaf.client.engine;

/**
 * Deterministic, zero-allocation global wind field shared across falling leaves, embers, and snow drift.
 * Smoothly rotates direction over time, gusts organically, intensifies during rain/thunder, and calms indoors.
 */
public final class GlobalWindField {
    private float baseWindX;
    private float baseWindZ;
    private float gustStrength;
    private float timeSeconds;

    public void update(long gameTimeTicks, float rainLevel, float thunderLevel) {
        this.timeSeconds = (gameTimeTicks & 0xFFFFFL) * 0.05f;

        // Slow-drifting prevailing direction (~4 minute full rotation) + secondary cross-breeze
        double dirAngle = timeSeconds * 0.026 + Math.sin(timeSeconds * 0.007) * 0.9;
        double gustWave = 0.55 + 0.45 * Math.sin(timeSeconds * 0.37) * Math.cos(timeSeconds * 0.19 + 0.7);
        float weatherBoost = 1.0f + rainLevel * 0.75f + thunderLevel * 0.95f;

        this.gustStrength = (float) gustWave * weatherBoost;
        float speed = 0.014f * this.gustStrength;
        this.baseWindX = (float) Math.cos(dirAngle) * speed;
        this.baseWindZ = (float) Math.sin(dirAngle) * speed;
    }

    public float sampleWindX(double worldX, double worldZ, float skyExposure) {
        if (skyExposure <= 0.001f) {
            return 0.0f;
        }
        float localEddy = (float) Math.sin(worldX * 0.07 + worldZ * 0.05 + timeSeconds * 0.85) * 0.0045f * gustStrength;
        return (baseWindX + localEddy) * skyExposure;
    }

    public float sampleWindZ(double worldX, double worldZ, float skyExposure) {
        if (skyExposure <= 0.001f) {
            return 0.0f;
        }
        float localEddy = (float) Math.cos(worldX * 0.05 - worldZ * 0.07 + timeSeconds * 0.78) * 0.0045f * gustStrength;
        return (baseWindZ + localEddy) * skyExposure;
    }

    public float baseWindX() {
        return baseWindX;
    }

    public float baseWindZ() {
        return baseWindZ;
    }

    public float gustStrength() {
        return gustStrength;
    }
}
