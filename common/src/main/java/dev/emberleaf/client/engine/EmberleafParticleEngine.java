package dev.emberleaf.client.engine;

import dev.emberleaf.client.render.EmberleafQuadRenderState;
import dev.emberleaf.client.render.EmberleafSpriteRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.joml.Quaternionfc;

/**
 * Zero-allocation Struct-of-Arrays (SoA) ambient particle engine with O(1) swap-remove,
 * staggered lightmap caching, frustum/distance culling, and global wind integration.
 */
public final class EmberleafParticleEngine {
    public static final int DEFAULT_CAPACITY = 4096;

    // Particle module kinds
    public static final byte KIND_LEAF = 0;
    public static final byte KIND_EMBER = 1;
    public static final byte KIND_FIREFLY = 2;
    public static final byte KIND_CAVE_MOTE = 3;
    public static final byte KIND_RAIN_RIPPLE = 4;
    public static final byte KIND_WATERFALL_MIST = 5;
    public static final byte KIND_SNOW_DRIFT = 6;

    // Bit flags
    public static final byte FLAG_TRANSLUCENT = 1;
    public static final byte FLAG_EMISSIVE = 1 << 1;
    public static final byte FLAG_FLAT_XZ = 1 << 2;
    public static final byte FLAG_GROUNDED = 1 << 3;
    public static final byte FLAG_WIND = 1 << 4;
    public static final byte FLAG_PULSING = 1 << 5;
    public static final byte FLAG_EXPANDING = 1 << 6;

    // Flat horizontal quaternion (-sqrt(2)/2, 0, 0, +sqrt(2)/2) so quad faces +Y (upward)
    public static final float FLAT_QX = -0.70710677f;
    public static final float FLAT_QY = 0.0f;
    public static final float FLAT_QZ = 0.0f;
    public static final float FLAT_QW = 0.70710677f;

    private final int capacity;
    private int effectiveCapacity;
    private int activeCount;
    private int tickCounter;

    // SoA primitive arrays
    private final double[] x;
    private final double[] y;
    private final double[] z;
    private final double[] prevX;
    private final double[] prevY;
    private final double[] prevZ;

    private final float[] vx;
    private final float[] vy;
    private final float[] vz;
    private final float[] gravity;
    private final float[] drag;
    private final float[] size;
    private final float[] baseSize;
    private final float[] roll;
    private final float[] prevRoll;
    private final float[] rollSpeed;
    private final float[] phase;

    private final int[] argb;
    private final int[] packedLight;
    private final short[] age;
    private final short[] maxAge;
    private final byte[] kind;
    private final byte[] spriteId;
    private final byte[] flags;

    // Reusable scratch state (strictly zero allocation in tick/extract)
    private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();
    private final GlobalWindField windField = new GlobalWindField();

    public EmberleafParticleEngine(int capacity) {
        this.capacity = Math.max(256, capacity);
        this.effectiveCapacity = this.capacity;

        this.x = new double[this.capacity];
        this.y = new double[this.capacity];
        this.z = new double[this.capacity];
        this.prevX = new double[this.capacity];
        this.prevY = new double[this.capacity];
        this.prevZ = new double[this.capacity];

        this.vx = new float[this.capacity];
        this.vy = new float[this.capacity];
        this.vz = new float[this.capacity];
        this.gravity = new float[this.capacity];
        this.drag = new float[this.capacity];
        this.size = new float[this.capacity];
        this.baseSize = new float[this.capacity];
        this.roll = new float[this.capacity];
        this.prevRoll = new float[this.capacity];
        this.rollSpeed = new float[this.capacity];
        this.phase = new float[this.capacity];

        this.argb = new int[this.capacity];
        this.packedLight = new int[this.capacity];
        this.age = new short[this.capacity];
        this.maxAge = new short[this.capacity];
        this.kind = new byte[this.capacity];
        this.spriteId = new byte[this.capacity];
        this.flags = new byte[this.capacity];
    }

    public int capacity() {
        return this.capacity;
    }

    public int effectiveCapacity() {
        return this.effectiveCapacity;
    }

    public void setEffectiveCapacity(int cap) {
        this.effectiveCapacity = Math.max(0, Math.min(this.capacity, cap));
    }

    public int activeCount() {
        return this.activeCount;
    }

    public GlobalWindField windField() {
        return this.windField;
    }

    public void clear() {
        this.activeCount = 0;
    }

    public boolean spawn(
            byte kind,
            byte spriteId,
            byte flags,
            double px, double py, double pz,
            float vx, float vy, float vz,
            float gravity, float drag,
            float size, float roll, float rollSpeed, float phase,
            int argb, int initialLight,
            int maxAge
    ) {
        int slot = this.activeCount;
        if (slot >= this.effectiveCapacity) {
            return false;
        }
        this.x[slot] = px;
        this.y[slot] = py;
        this.z[slot] = pz;
        this.prevX[slot] = px;
        this.prevY[slot] = py;
        this.prevZ[slot] = pz;

        this.vx[slot] = vx;
        this.vy[slot] = vy;
        this.vz[slot] = vz;
        this.gravity[slot] = gravity;
        this.drag[slot] = drag;
        this.size[slot] = size;
        this.baseSize[slot] = size;
        this.roll[slot] = roll;
        this.prevRoll[slot] = roll;
        this.rollSpeed[slot] = rollSpeed;
        this.phase[slot] = phase;

        this.argb[slot] = argb;
        this.packedLight[slot] = initialLight;
        this.age[slot] = 0;
        this.maxAge[slot] = (short) Math.max(1, Math.min(Short.MAX_VALUE, maxAge));
        this.kind[slot] = kind;
        this.spriteId[slot] = spriteId;
        this.flags[slot] = flags;

        this.activeCount = slot + 1;
        return true;
    }

    public void tick(ClientLevel level, double playerX, double playerY, double playerZ, float windMultiplier) {
        long gameTime = level.getGameTime();
        float rain = level.getRainLevel(1.0f);
        float thunder = level.getThunderLevel(1.0f);
        this.windField.update(gameTime, rain, thunder);
        tickInternal(level, playerX, playerY, playerZ, windMultiplier, rain > 0.25f);
    }

    /**
     * Pure headless simulation tick (no ClientLevel access) used by unit tests and zero-allocation soak tests.
     */
    public void tickHeadless(long gameTimeTicks, float rainLevel, float thunderLevel,
                             double playerX, double playerY, double playerZ, float windMultiplier) {
        this.windField.update(gameTimeTicks, rainLevel, thunderLevel);
        tickInternal(null, playerX, playerY, playerZ, windMultiplier, rainLevel > 0.25f);
    }

    private void tickInternal(ClientLevel level, double playerX, double playerY, double playerZ,
                              float windMultiplier, boolean raining) {
        this.tickCounter++;
        int tick = this.tickCounter;
        BlockPos.MutableBlockPos pos = this.scratchPos;

        for (int i = this.activeCount - 1; i >= 0; i--) {
            int nextAge = this.age[i] + 1;
            int max = this.maxAge[i];
            if (nextAge >= max) {
                swapRemove(i);
                continue;
            }
            this.age[i] = (short) nextAge;

            double cx = this.x[i];
            double cy = this.y[i];
            double cz = this.z[i];
            this.prevX[i] = cx;
            this.prevY[i] = cy;
            this.prevZ[i] = cz;
            this.prevRoll[i] = this.roll[i];

            byte k = this.kind[i];
            byte fl = this.flags[i];
            float pvx = this.vx[i];
            float pvy = this.vy[i];
            float pvz = this.vz[i];

            if (k == KIND_RAIN_RIPPLE) {
                // Static on water surface, animated via 3 concentric pixel-art frames + expansion
                float progress = (float) nextAge / (float) max;
                this.size[i] = this.baseSize[i] * (0.55f + progress * 1.15f);
                if (progress < 0.33f) {
                    this.spriteId[i] = EmberleafSpriteRegistry.RAIN_RIPPLE_0;
                } else if (progress < 0.66f) {
                    this.spriteId[i] = EmberleafSpriteRegistry.RAIN_RIPPLE_1;
                } else {
                    this.spriteId[i] = EmberleafSpriteRegistry.RAIN_RIPPLE_2;
                }
                continue;
            }

            if ((fl & FLAG_GROUNDED) != 0) {
                // Resting leaf gently fades out on the ground or floats subtly on water
                this.vx[i] *= 0.85f;
                this.vz[i] *= 0.85f;
                this.x[i] = cx + this.vx[i];
                this.z[i] = cz + this.vz[i];
                continue;
            }

            float ph = this.phase[i] + nextAge * 0.14f;

            // Module-specific steering & micro-physics
            if (k == KIND_LEAF) {
                // Gentle helical flutter
                pvx += (float) Math.cos(ph) * 0.0022f;
                pvz += (float) Math.sin(ph * 0.91f) * 0.0022f;
                pvy -= this.gravity[i];
                if (pvy < -0.048f) {
                    pvy = -0.048f; // Soft terminal velocity like a real leaf
                }
            } else if (k == KIND_EMBER) {
                // Thermal buoyancy with crisp upward flicker
                pvx += (float) Math.sin(ph * 1.6f) * 0.0018f;
                pvz += (float) Math.cos(ph * 1.4f) * 0.0018f;
                pvy += this.gravity[i]; // positive buoyancy
                if (pvy > 0.075f) {
                    pvy = 0.075f;
                }
            } else if (k == KIND_FIREFLY) {
                // Gently fade out lingering fireflies if rain starts or daylight returns
                if (level != null && (raining || level.isBrightOutside()) && max - nextAge > 25) {
                    this.maxAge[i] = (short) (nextAge + 25);
                }
                // Organic wandering flight + gentle radial dispersion when player approaches (<3.0 blocks)
                pvx += (float) Math.sin(ph * 0.85f) * 0.0026f;
                pvy += (float) Math.cos(ph * 1.15f) * 0.0019f;
                pvz += (float) Math.cos(ph * 0.73f) * 0.0026f;

                double dx = cx - playerX;
                double dy = cy - (playerY + 1.0);
                double dz = cz - playerZ;
                double distSq = dx * dx + dy * dy + dz * dz;
                if (distSq > 0.0004 && distSq < 9.0) {
                    float invDist = (float) (1.0 / Math.sqrt(distSq));
                    float repel = (1.0f - (float) Math.sqrt(distSq) / 3.0f) * 0.014f;
                    pvx += (float) dx * invDist * repel;
                    pvy += (Math.max(0.15f, (float) dy * invDist)) * repel * 0.8f;
                    pvz += (float) dz * invDist * repel;
                }
            } else if (k == KIND_CAVE_MOTE) {
                pvx += (float) Math.sin(ph * 0.45f) * 0.00055f;
                pvy += (float) Math.cos(ph * 0.38f) * 0.00045f - this.gravity[i];
                pvz += (float) Math.cos(ph * 0.42f) * 0.00055f;
            } else if (k == KIND_WATERFALL_MIST) {
                pvy += this.gravity[i];
                float progress = (float) nextAge / (float) max;
                this.size[i] = this.baseSize[i] * (0.75f + progress * 0.95f);
            } else if (k == KIND_SNOW_DRIFT) {
                pvx += (float) Math.sin(ph * 0.7f) * 0.0014f;
                pvz += (float) Math.cos(ph * 0.65f) * 0.0014f;
                pvy -= this.gravity[i];
                if (pvy < -0.055f) {
                    pvy = -0.055f;
                }
            }

            // Global wind coupling
            if ((fl & FLAG_WIND) != 0 && windMultiplier > 0.0f) {
                float skyExposure = ((this.packedLight[i] >>> 20) & 0xF) * (1.0f / 15.0f);
                if (level == null) {
                    skyExposure = 1.0f;
                }
                float windFactor = skyExposure * windMultiplier;
                if (k == KIND_SNOW_DRIFT) {
                    windFactor *= 1.45f;
                } else if (k == KIND_EMBER) {
                    windFactor *= 0.65f;
                }
                pvx += this.windField.sampleWindX(cx, cz, windFactor) * 0.22f;
                pvz += this.windField.sampleWindZ(cx, cz, windFactor) * 0.22f;
            }

            float d = this.drag[i];
            pvx *= d;
            pvy *= d;
            pvz *= d;

            double nx = cx + pvx;
            double ny = cy + pvy;
            double nz = cz + pvz;

            // Lightweight collision / environment check when bound to a ClientLevel
            if (level != null) {
                int bx = Mth.floor(nx);
                int by = Mth.floor(ny);
                int bz = Mth.floor(nz);
                pos.set(bx, by, bz);

                BlockState state = level.getBlockState(pos);
                FluidState fluid = state.getFluidState();

                if (k == KIND_EMBER && (!fluid.isEmpty() || (raining && level.canSeeSky(pos) && nextAge > 8))) {
                    swapRemove(i);
                    continue;
                }

                if (!state.isAir() && !state.getCollisionShape(level, pos).isEmpty()) {
                    if (k == KIND_LEAF) {
                        // Settle briefly on solid surface and fade out smoothly
                        this.flags[i] = (byte) (fl | FLAG_GROUNDED);
                        this.y[i] = Math.min(cy, by + 1.02);
                        this.vx[i] = 0.0f;
                        this.vy[i] = 0.0f;
                        this.vz[i] = 0.0f;
                        this.rollSpeed[i] = 0.0f;
                        int remain = Math.min(max - nextAge, 24);
                        this.maxAge[i] = (short) (nextAge + Math.max(6, remain));
                        continue;
                    } else if (k == KIND_FIREFLY) {
                        // Bounce softly away from obstacles
                        pvx = -pvx * 0.6f;
                        pvy = Math.abs(pvy) + 0.01f;
                        pvz = -pvz * 0.6f;
                        nx = cx + pvx;
                        ny = cy + pvy;
                        nz = cz + pvz;
                    } else {
                        swapRemove(i);
                        continue;
                    }
                } else if (k == KIND_LEAF && !fluid.isEmpty()) {
                    // Float briefly on water surface with gentle wind drift
                    this.flags[i] = (byte) (fl | FLAG_GROUNDED);
                    this.y[i] = by + fluid.getHeight(level, pos) + 0.018;
                    this.vy[i] = 0.0f;
                    this.rollSpeed[i] = 0.0f;
                    int remain = Math.min(max - nextAge, 30);
                    this.maxAge[i] = (short) (nextAge + Math.max(8, remain));
                    continue;
                }

                // Staggered lightmap refresh every 4 ticks or when crossing a block boundary
                if ((fl & FLAG_EMISSIVE) == 0 && (((tick + i) & 3) == 0 || bx != Mth.floor(cx) || by != Mth.floor(cy) || bz != Mth.floor(cz))) {
                    this.packedLight[i] = LightCoordsUtil.getLightCoords(level, pos);
                }
            }

            this.x[i] = nx;
            this.y[i] = ny;
            this.z[i] = nz;
            this.vx[i] = pvx;
            this.vy[i] = pvy;
            this.vz[i] = pvz;
            this.roll[i] += this.rollSpeed[i];
        }
    }

    public void extract(
            EmberleafQuadRenderState out,
            Frustum frustum,
            Camera camera,
            float partialTick,
            float maxDistance
    ) {
        Quaternionfc rot = camera.rotation();
        var camPos = camera.position();
        extractRaw(
                out,
                frustum,
                camPos.x, camPos.y, camPos.z,
                rot.x(), rot.y(), rot.z(), rot.w(),
                partialTick,
                maxDistance
        );
    }

    /**
     * Zero-allocation raw extraction usable both in live RenderPearl frames and headless allocation tests.
     */
    public void extractRaw(
            EmberleafQuadRenderState out,
            Frustum frustum,
            double camX, double camY, double camZ,
            float camQx, float camQy, float camQz, float camQw,
            float partialTick,
            float maxDistance
    ) {
        out.resetCounts();
        int count = this.activeCount;
        if (count == 0) {
            return;
        }

        double maxDistSq = (double) maxDistance * (double) maxDistance;
        double fadeStartSq = maxDistSq * 0.7225; // last 15% distance smooth fade
        double invFadeSpanSq = 1.0 / Math.max(1.0, maxDistSq - fadeStartSq);
        double pt = partialTick;

        for (int i = 0; i < count; i++) {
            double px = this.prevX[i] + (this.x[i] - this.prevX[i]) * pt;
            double py = this.prevY[i] + (this.y[i] - this.prevY[i]) * pt;
            double pz = this.prevZ[i] + (this.z[i] - this.prevZ[i]) * pt;

            double dx = px - camX;
            double dy = py - camY;
            double dz = pz - camZ;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq > maxDistSq) {
                continue;
            }
            if (frustum != null && !frustum.pointInFrustum(px, py, pz)) {
                continue;
            }

            byte fl = this.flags[i];
            byte k = this.kind[i];

            float life = (this.age[i] + partialTick) / (float) this.maxAge[i];
            if (life > 1.0f) {
                life = 1.0f;
            }

            // Compute smooth alpha envelope (fade-in, fade-out, near-camera anti-clutter, far distance fade)
            float alphaFactor = 1.0f;
            if (life < 0.12f) {
                alphaFactor *= life * (1.0f / 0.12f);
            } else if (life > 0.75f) {
                alphaFactor *= (1.0f - life) * 4.0f;
            }
            if (distSq > fadeStartSq) {
                alphaFactor *= (float) ((maxDistSq - distSq) * invFadeSpanSq);
            }
            if ((fl & FLAG_FLAT_XZ) == 0 && distSq < 3.24) { // < 1.8 blocks from eyes
                float near = (float) Math.sqrt(distSq) * (1.0f / 1.8f);
                alphaFactor *= near * near;
            }

            int light = this.packedLight[i];
            float qSize = this.size[i];

            if ((fl & FLAG_PULSING) != 0) {
                // Organic firefly bioluminescent pulse (never turns harshly off, pulses softly)
                float pulse = 0.58f + 0.42f * (float) Math.sin(this.phase[i] + (this.age[i] + partialTick) * 0.22f);
                alphaFactor *= pulse;
                qSize *= (0.85f + 0.28f * pulse);
                int emit = 10 + (int) (pulse * 5.0f);
                light = LightCoordsUtil.lightCoordsWithEmission(light, emit);
            } else if ((fl & FLAG_EMISSIVE) != 0) {
                // Embers cool gently during their final 25% of lifetime
                if (life < 0.72f) {
                    light = LightCoordsUtil.FULL_BRIGHT;
                } else {
                    float cool = (1.0f - life) * (1.0f / 0.28f);
                    light = LightCoordsUtil.lightCoordsWithEmission(light, 4 + (int) (cool * 11.0f));
                }
            }

            if (alphaFactor <= 0.02f) {
                continue;
            }

            int baseColor = this.argb[i];
            int baseAlpha = (baseColor >>> 24) & 0xFF;
            int finalAlpha = Math.min(255, Math.max(0, (int) (baseAlpha * alphaFactor)));
            if (finalAlpha <= 4) {
                continue;
            }
            int finalArgb = (finalAlpha << 24) | (baseColor & 0x00FFFFFF);

            // Compute quad orientation quaternion strictly in local primitive registers
            float qx, qy, qz, qw;
            if ((fl & FLAG_FLAT_XZ) != 0) {
                qx = FLAT_QX;
                qy = FLAT_QY;
                qz = FLAT_QZ;
                qw = FLAT_QW;
            } else {
                float r = this.prevRoll[i] + (this.roll[i] - this.prevRoll[i]) * partialTick;
                if (Math.abs(r) > 0.0001f) {
                    float half = r * 0.5f;
                    float sr = (float) Math.sin(half);
                    float cr = (float) Math.cos(half);
                    // q = camQ * (0, 0, sr, cr)
                    qx = camQx * cr + camQy * sr;
                    qy = camQy * cr - camQx * sr;
                    qz = camQz * cr + camQw * sr;
                    qw = camQw * cr - camQz * sr;
                } else {
                    qx = camQx;
                    qy = camQy;
                    qz = camQz;
                    qw = camQw;
                }
            }

            int spr = this.spriteId[i] & 0xFF;
            float u0 = EmberleafSpriteRegistry.u0(spr);
            float u1 = EmberleafSpriteRegistry.u1(spr);
            float v0 = EmberleafSpriteRegistry.v0(spr);
            float v1 = EmberleafSpriteRegistry.v1(spr);

            boolean translucent = (fl & FLAG_TRANSLUCENT) != 0 || finalAlpha < 245;
            if (k == KIND_LEAF && (fl & FLAG_GROUNDED) == 0 && finalAlpha >= 245) {
                translucent = false;
            }

            if (translucent) {
                out.addTranslucent((float) dx, (float) dy, (float) dz, qx, qy, qz, qw, qSize, u0, u1, v0, v1, finalArgb, light);
            } else {
                out.addOpaque((float) dx, (float) dy, (float) dz, qx, qy, qz, qw, qSize, u0, u1, v0, v1, finalArgb, light);
            }
        }
    }

    /**
     * O(1) swap-remove preserving full SoA coherence without leaving holes or shifting arrays.
     */
    public void swapRemove(int index) {
        int last = --this.activeCount;
        if (index == last) {
            return;
        }
        this.x[index] = this.x[last];
        this.y[index] = this.y[last];
        this.z[index] = this.z[last];
        this.prevX[index] = this.prevX[last];
        this.prevY[index] = this.prevY[last];
        this.prevZ[index] = this.prevZ[last];

        this.vx[index] = this.vx[last];
        this.vy[index] = this.vy[last];
        this.vz[index] = this.vz[last];
        this.gravity[index] = this.gravity[last];
        this.drag[index] = this.drag[last];
        this.size[index] = this.size[last];
        this.baseSize[index] = this.baseSize[last];
        this.roll[index] = this.roll[last];
        this.prevRoll[index] = this.prevRoll[last];
        this.rollSpeed[index] = this.rollSpeed[last];
        this.phase[index] = this.phase[last];

        this.argb[index] = this.argb[last];
        this.packedLight[index] = this.packedLight[last];
        this.age[index] = this.age[last];
        this.maxAge[index] = this.maxAge[last];
        this.kind[index] = this.kind[last];
        this.spriteId[index] = this.spriteId[last];
        this.flags[index] = this.flags[last];
    }

    // Package-visible inspectors for deterministic unit tests
    double xAt(int i) { return this.x[i]; }
    double yAt(int i) { return this.y[i]; }
    double zAt(int i) { return this.z[i]; }
    byte kindAt(int i) { return this.kind[i]; }
    int argbAt(int i) { return this.argb[i]; }
    short ageAt(int i) { return this.age[i]; }
}
