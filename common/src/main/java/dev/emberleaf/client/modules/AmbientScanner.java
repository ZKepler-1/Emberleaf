package dev.emberleaf.client.modules;

import dev.emberleaf.client.config.EmberleafConfig;
import dev.emberleaf.client.engine.EmberleafParticleEngine;
import dev.emberleaf.client.render.EmberleafSpriteRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/**
 * O(1)-per-tick zero-allocation stochastic block scanner driving all five Vanilla+ ambient modules:
 * (1) Falling Leaves & Global Wind, (2) Hearth Embers, (3) Living Fireflies & Cave Motes,
 * (4) Rain Water Rings, Waterfall Mist, and Cold-Biome Snow Drift.
 */
public final class AmbientScanner {
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final BlockPos.MutableBlockPos posBelow = new BlockPos.MutableBlockPos();
    private final BlockPos.MutableBlockPos posAbove = new BlockPos.MutableBlockPos();

    private long rngState = 0x9E3779B97F4A7C15L;

    public void scanAndSpawn(
            ClientLevel level,
            EmberleafParticleEngine engine,
            EmberleafConfig config,
            double originX, double originY, double originZ,
            float governorSpawnScale,
            float effectiveRange
    ) {
        if (!config.masterEnabled || config.densityMultiplier <= 0.001f || governorSpawnScale <= 0.001f) {
            return;
        }
        int samples = Math.max(8, Math.round(config.scanSamplesPerTick * governorSpawnScale));
        float density = config.densityMultiplier * governorSpawnScale;
        int farRadius = Math.max(12, Math.min(36, Math.round(effectiveRange * 0.85f)));
        int farVert = Math.min(16, Math.max(10, farRadius / 2 + 2));
        int nearRadius = Math.min(12, farRadius);
        int nearVert = 7;

        int centerX = Mth.floor(originX);
        int centerY = Mth.floor(originY);
        int centerZ = Mth.floor(originZ);

        boolean isRaining = level.isRaining();
        boolean isDark = level.isDarkOutside();
        boolean isOverworld = level.dimension() == Level.OVERWORLD;

        Minecraft mc = Minecraft.getInstance();
        BlockColors blockColors = mc != null ? mc.getBlockColors() : null;

        int nearSplit = (samples * 55) / 100;
        for (int s = 0; s < samples; s++) {
            if (engine.activeCount() >= engine.effectiveCapacity()) {
                return;
            }

            boolean near = s < nearSplit;
            int r = near ? nearRadius : farRadius;
            int vr = near ? nearVert : farVert;
            int rx = centerX + nextIntRange(-r, r);
            int ry = centerY + nextIntRange(-vr, vr);
            int rz = centerZ + nextIntRange(-r, r);

            this.pos.set(rx, ry, rz);
            BlockState state = level.getBlockState(this.pos);

            // Fast air-block branch: Cave Motes, Living Fireflies, and Cold-Biome Snow Drift
            if (state.isAir()) {
                handleAirSample(level, engine, config, rx, ry, rz, isRaining, isDark, isOverworld, density);
                continue;
            }

            // 1. Falling Leaves (#minecraft:leaves with biome tinting)
            if (config.fallingLeavesEnabled && state.is(BlockTags.LEAVES)) {
                handleLeafBlock(level, engine, blockColors, state, rx, ry, rz, density);
                continue;
            }

            // 2. Hearth Embers (campfires, lit furnaces, lava, fire, soul fire, torches/lanterns)
            if (config.hearthEmbersEnabled) {
                if (handleHearthBlock(level, engine, state, rx, ry, rz, density)) {
                    continue;
                }
            }

            // 3. Water & Weather Micro-Life (rain water rings + waterfall mist)
            FluidState fluid = state.getFluidState();
            if (!fluid.isEmpty() && fluid.is(FluidTags.WATER)) {
                handleWaterBlock(level, engine, config, fluid, rx, ry, rz, isRaining, density);
            }
        }
    }

    private void handleLeafBlock(
            ClientLevel level,
            EmberleafParticleEngine engine,
            BlockColors blockColors,
            BlockState state,
            int bx, int by, int bz,
            float density
    ) {
        // Subtle Vanilla+ spawn chance (calibrated to feel alive without cluttering dense forests)
        if (nextFloat() > 0.28f * density) {
            return;
        }
        this.posBelow.set(bx, by - 1, bz);
        if (!level.getBlockState(this.posBelow).isAir()) {
            return;
        }

        Block block = state.getBlock();
        byte sprite;
        int rgb;

        if (block == Blocks.CHERRY_LEAVES) {
            // Avoid double-cluttering vanilla cherry petals: spawn slightly gentler wind-carried petals
            if (nextFloat() > 0.55f) {
                return;
            }
            sprite = EmberleafSpriteRegistry.LEAF_CHERRY;
            rgb = 0xFFFFFF;
        } else if (block == Blocks.PALE_OAK_LEAVES) {
            sprite = EmberleafSpriteRegistry.LEAF_PALE;
            rgb = 0xFFFFFF;
        } else if (block == Blocks.AZALEA_LEAVES || block == Blocks.FLOWERING_AZALEA_LEAVES) {
            sprite = (block == Blocks.FLOWERING_AZALEA_LEAVES && nextFloat() < 0.22f)
                    ? EmberleafSpriteRegistry.LEAF_CHERRY
                    : EmberleafSpriteRegistry.LEAF_OAK;
            rgb = (sprite == EmberleafSpriteRegistry.LEAF_CHERRY) ? 0xE695E6 : 0x6E9A3F;
        } else {
            if (block == Blocks.BIRCH_LEAVES) {
                sprite = EmberleafSpriteRegistry.LEAF_BIRCH;
            } else if (block == Blocks.SPRUCE_LEAVES) {
                sprite = EmberleafSpriteRegistry.LEAF_SPRUCE;
            } else {
                sprite = EmberleafSpriteRegistry.LEAF_OAK;
            }
            rgb = resolveLeafTintRgb(level, blockColors, state, this.pos);
        }

        // Subtle organic brightness variance per leaf (92% - 104%)
        float shade = 0.92f + nextFloat() * 0.12f;
        int r = Math.min(255, Math.round(((rgb >>> 16) & 0xFF) * shade));
        int g = Math.min(255, Math.round(((rgb >>> 8) & 0xFF) * shade));
        int b = Math.min(255, Math.round((rgb & 0xFF) * shade));
        int argb = 0xFF000000 | (r << 16) | (g << 8) | b;

        int light = LightCoordsUtil.getLightCoords(level, this.posBelow);
        float px = bx + 0.12f + nextFloat() * 0.76f;
        float py = by - 0.04f;
        float pz = bz + 0.12f + nextFloat() * 0.76f;

        engine.spawn(
                EmberleafParticleEngine.KIND_LEAF,
                sprite,
                EmberleafParticleEngine.FLAG_WIND,
                px, py, pz,
                (nextFloat() - 0.5f) * 0.012f,
                -0.012f - nextFloat() * 0.008f,
                (nextFloat() - 0.5f) * 0.012f,
                0.0014f,
                0.985f,
                0.095f + nextFloat() * 0.042f,
                nextFloat() * 6.283f,
                (nextFloat() - 0.5f) * 0.10f,
                nextFloat() * 6.283f,
                argb,
                light,
                110 + nextIntBound(90)
        );
    }

    private int resolveLeafTintRgb(ClientLevel level, BlockColors blockColors, BlockState state, BlockPos targetPos) {
        if (blockColors != null) {
            BlockTintSource source = blockColors.getTintSource(state, 0);
            if (source != null) {
                int tinted = source.colorInWorld(state, level, targetPos);
                if ((tinted & 0x00FFFFFF) != 0x00FFFFFF && tinted != -1) {
                    return tinted & 0x00FFFFFF;
                }
            }
        }
        int leafTint = level.getClientLeafTintColor(targetPos);
        if ((leafTint & 0x00FFFFFF) != 0x00FFFFFF && leafTint != -1) {
            return leafTint & 0x00FFFFFF;
        }
        return 0x5B9E44;
    }

    private boolean handleHearthBlock(
            ClientLevel level,
            EmberleafParticleEngine engine,
            BlockState state,
            int bx, int by, int bz,
            float density
    ) {
        Block block = state.getBlock();

        // Campfires & Soul Campfires
        if (block == Blocks.CAMPFIRE || block == Blocks.SOUL_CAMPFIRE) {
            if (!CampfireBlock.isLitCampfire(state)) {
                return true;
            }
            if (nextFloat() > 0.92f * density) {
                return true;
            }
            boolean soul = (block == Blocks.SOUL_CAMPFIRE);
            int burst = nextFloat() < 0.45f * density ? 2 : 1;
            for (int e = 0; e < burst; e++) {
                spawnEmber(
                        engine, soul,
                        bx + 0.22 + nextFloat() * 0.56,
                        by + 0.46 + nextFloat() * 0.12,
                        bz + 0.22 + nextFloat() * 0.56,
                        (nextFloat() - 0.5f) * 0.018f,
                        0.032f + nextFloat() * 0.026f,
                        (nextFloat() - 0.5f) * 0.018f,
                        0.058f + nextFloat() * 0.028f,
                        55 + nextIntBound(45)
                );
            }
            return true;
        }

        // Lit Furnaces / Blast Furnaces / Smokers (emit subtly from front facing)
        if (block instanceof AbstractFurnaceBlock) {
            if (!state.getValue(AbstractFurnaceBlock.LIT)) {
                return true;
            }
            if (nextFloat() > 0.65f * density) {
                return true;
            }
            Direction facing = state.getValue(AbstractFurnaceBlock.FACING);
            double ex = bx + 0.5 + facing.getStepX() * 0.56 + (facing.getStepZ() != 0 ? (nextFloat() - 0.5) * 0.45 : 0.0);
            double ey = by + 0.22 + nextFloat() * 0.35;
            double ez = bz + 0.5 + facing.getStepZ() * 0.56 + (facing.getStepX() != 0 ? (nextFloat() - 0.5) * 0.45 : 0.0);
            spawnEmber(
                    engine, false,
                    ex, ey, ez,
                    facing.getStepX() * 0.014f + (nextFloat() - 0.5f) * 0.009f,
                    0.022f + nextFloat() * 0.016f,
                    facing.getStepZ() * 0.014f + (nextFloat() - 0.5f) * 0.009f,
                    0.048f + nextFloat() * 0.022f,
                    36 + nextIntBound(30)
            );
            return true;
        }

        // Fire & Soul Fire
        if (block == Blocks.FIRE || block == Blocks.SOUL_FIRE) {
            if (nextFloat() > 0.50f * density) {
                return true;
            }
            boolean soul = (block == Blocks.SOUL_FIRE);
            spawnEmber(
                    engine, soul,
                    bx + 0.15 + nextFloat() * 0.70,
                    by + 0.25 + nextFloat() * 0.40,
                    bz + 0.15 + nextFloat() * 0.70,
                    (nextFloat() - 0.5f) * 0.016f,
                    0.025f + nextFloat() * 0.022f,
                    (nextFloat() - 0.5f) * 0.016f,
                    0.038f + nextFloat() * 0.020f,
                    40 + nextIntBound(36)
            );
            return true;
        }

        // Exposed Lava surface
        FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty() && fluid.is(FluidTags.LAVA)) {
            if (nextFloat() > 0.22f * density) {
                return true;
            }
            this.posAbove.set(bx, by + 1, bz);
            if (!level.getBlockState(this.posAbove).isAir()) {
                return true;
            }
            spawnEmber(
                    engine, false,
                    bx + 0.10 + nextFloat() * 0.80,
                    by + 0.92,
                    bz + 0.10 + nextFloat() * 0.80,
                    (nextFloat() - 0.5f) * 0.014f,
                    0.022f + nextFloat() * 0.022f,
                    (nextFloat() - 0.5f) * 0.014f,
                    0.040f + nextFloat() * 0.022f,
                    42 + nextIntBound(38)
            );
            return true;
        }

        // Torches & Lanterns (ultra-subtle occasional sparks)
        if (block == Blocks.TORCH || block == Blocks.WALL_TORCH || block == Blocks.LANTERN
                || block == Blocks.SOUL_TORCH || block == Blocks.SOUL_WALL_TORCH || block == Blocks.SOUL_LANTERN) {
            if (nextFloat() > 0.14f * density) {
                return true;
            }
            boolean soul = (block == Blocks.SOUL_TORCH || block == Blocks.SOUL_WALL_TORCH || block == Blocks.SOUL_LANTERN);
            spawnEmber(
                    engine, soul,
                    bx + 0.42 + nextFloat() * 0.16,
                    by + 0.65,
                    bz + 0.42 + nextFloat() * 0.16,
                    (nextFloat() - 0.5f) * 0.008f,
                    0.016f + nextFloat() * 0.012f,
                    (nextFloat() - 0.5f) * 0.008f,
                    0.028f + nextFloat() * 0.012f,
                    24 + nextIntBound(22)
            );
            return true;
        }

        return false;
    }

    private void spawnEmber(
            EmberleafParticleEngine engine,
            boolean soul,
            double px, double py, double pz,
            float vx, float vy, float vz,
            float size,
            int maxAge
    ) {
        byte sprite = soul
                ? EmberleafSpriteRegistry.EMBER_SOUL
                : (nextFloat() < 0.65f ? EmberleafSpriteRegistry.EMBER_WARM_0 : EmberleafSpriteRegistry.EMBER_WARM_1);
        int argb = soul
                ? (nextFloat() < 0.5f ? 0xF27CF8FF : 0xEE42DCFA)
                : (nextFloat() < 0.55f ? 0xF5FFBE55 : 0xF2FF7B24);

        engine.spawn(
                EmberleafParticleEngine.KIND_EMBER,
                sprite,
                (byte) (EmberleafParticleEngine.FLAG_TRANSLUCENT | EmberleafParticleEngine.FLAG_EMISSIVE | EmberleafParticleEngine.FLAG_WIND),
                px, py, pz,
                vx, vy, vz,
                0.0016f, // positive thermal buoyancy
                0.975f,
                size,
                nextFloat() * 6.283f,
                (nextFloat() - 0.5f) * 0.06f,
                nextFloat() * 6.283f,
                argb,
                LightCoordsUtil.FULL_BRIGHT,
                maxAge
        );
    }

    private void handleAirSample(
            ClientLevel level,
            EmberleafParticleEngine engine,
            EmberleafConfig config,
            int bx, int by, int bz,
            boolean isRaining,
            boolean isDark,
            boolean isOverworld,
            float density
    ) {
        int skyLight = level.getBrightness(LightLayer.SKY, this.pos);

        // 3a. Cave Motes & Spore Dust (strictly underground where skyLight == 0)
        if (config.caveMotesEnabled && skyLight == 0 && by < 60 && nextFloat() < 0.085f * density) {
            Holder<Biome> biome = level.getBiome(this.pos);
            boolean lushOrDeep = biome.is(Biomes.LUSH_CAVES) || biome.is(Biomes.DEEP_DARK);
            byte sprite = lushOrDeep ? EmberleafSpriteRegistry.CAVE_SPORE : EmberleafSpriteRegistry.CAVE_MOTE;
            int argb;
            if (biome.is(Biomes.LUSH_CAVES)) {
                argb = 0x5ECAF29D;
            } else if (biome.is(Biomes.DEEP_DARK)) {
                argb = 0x584EE2D8;
            } else {
                argb = 0x4CE2DDD0;
            }
            int light = LightCoordsUtil.getLightCoords(level, this.pos);
            engine.spawn(
                    EmberleafParticleEngine.KIND_CAVE_MOTE,
                    sprite,
                    EmberleafParticleEngine.FLAG_TRANSLUCENT,
                    bx + nextFloat(), by + nextFloat(), bz + nextFloat(),
                    (nextFloat() - 0.5f) * 0.004f,
                    (nextFloat() - 0.5f) * 0.003f,
                    (nextFloat() - 0.5f) * 0.004f,
                    0.00012f,
                    0.992f,
                    0.036f + nextFloat() * 0.022f,
                    0.0f, 0.0f, nextFloat() * 6.283f,
                    argb,
                    light,
                    110 + nextIntBound(80)
            );
            return;
        }

        // 3b. Living Fireflies (night/twilight Overworld, dry weather, near ground/vegetation in natural biomes)
        if (config.firefliesEnabled && isOverworld && isDark && !isRaining && skyLight >= 6 && nextFloat() < 0.095f * density) {
            // Keep fireflies near foliage/terrain (1..4 blocks above solid/water/plants)
            this.posBelow.set(bx, by - 2, bz);
            BlockState below2 = level.getBlockState(this.posBelow);
            if (below2.isAir()) {
                return;
            }
            Holder<Biome> biome = level.getBiome(this.pos);
            if (!isFireflyBiome(biome)) {
                return;
            }
            // Extra lush firefly presence in swamps & mangrove swamps
            boolean swampBoost = biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP);
            if (!swampBoost && nextFloat() > 0.70f) {
                return;
            }
            int argb = swampBoost ? 0xF5DFFF68 : 0xF2EEFF82;
            int ambientLight = LightCoordsUtil.getLightCoords(level, this.pos);
            engine.spawn(
                    EmberleafParticleEngine.KIND_FIREFLY,
                    EmberleafSpriteRegistry.FIREFLY_GLOW,
                    (byte) (EmberleafParticleEngine.FLAG_TRANSLUCENT | EmberleafParticleEngine.FLAG_EMISSIVE | EmberleafParticleEngine.FLAG_PULSING),
                    bx + nextFloat(), by + 0.25 + nextFloat() * 0.75, bz + nextFloat(),
                    (nextFloat() - 0.5f) * 0.012f,
                    (nextFloat() - 0.5f) * 0.008f,
                    (nextFloat() - 0.5f) * 0.012f,
                    0.0f,
                    0.945f,
                    0.098f + nextFloat() * 0.036f,
                    0.0f, 0.0f, nextFloat() * 6.283f,
                    argb,
                    ambientLight,
                    140 + nextIntBound(100)
            );
            return;
        }

        // 4c. Cold-Biome Snow Drift (wind-carried diagonal snow micro-flakes)
        if (config.snowDriftEnabled && isRaining && skyLight >= 12 && nextFloat() < 0.24f * density) {
            if (level.canSeeSky(this.pos) && level.getPrecipitationAt(this.pos) == Biome.Precipitation.SNOW) {
                byte sprite = nextFloat() < 0.6f
                        ? EmberleafSpriteRegistry.SNOW_DRIFT_0
                        : EmberleafSpriteRegistry.SNOW_DRIFT_1;
                int light = LightCoordsUtil.getLightCoords(level, this.pos);
                engine.spawn(
                        EmberleafParticleEngine.KIND_SNOW_DRIFT,
                        sprite,
                        (byte) (EmberleafParticleEngine.FLAG_TRANSLUCENT | EmberleafParticleEngine.FLAG_WIND),
                        bx + nextFloat(), by + nextFloat(), bz + nextFloat(),
                        (nextFloat() - 0.5f) * 0.018f,
                        -0.028f - nextFloat() * 0.016f,
                        (nextFloat() - 0.5f) * 0.018f,
                        0.0018f,
                        0.985f,
                        0.044f + nextFloat() * 0.022f,
                        nextFloat() * 6.283f,
                        (nextFloat() - 0.5f) * 0.07f,
                        nextFloat() * 6.283f,
                        0xD8F2F9FF,
                        light,
                        55 + nextIntBound(45)
                );
            }
        }
    }

    private void handleWaterBlock(
            ClientLevel level,
            EmberleafParticleEngine engine,
            EmberleafConfig config,
            FluidState fluid,
            int bx, int by, int bz,
            boolean isRaining,
            float density
    ) {
        this.posAbove.set(bx, by + 1, bz);
        BlockState aboveState = level.getBlockState(this.posAbove);

        // 4a. Rain Water Rings (flat horizontal concentric ripples on exposed water surfaces during rain)
        if (config.rainRipplesEnabled && isRaining && aboveState.isAir() && nextFloat() < 0.72f * density) {
            if (level.canSeeSky(this.posAbove) && level.getPrecipitationAt(this.posAbove) == Biome.Precipitation.RAIN) {
                double surfaceY = by + fluid.getHeight(level, this.pos) + 0.022;
                int light = LightCoordsUtil.getLightCoords(level, this.posAbove);
                engine.spawn(
                        EmberleafParticleEngine.KIND_RAIN_RIPPLE,
                        EmberleafSpriteRegistry.RAIN_RIPPLE_0,
                        (byte) (EmberleafParticleEngine.FLAG_TRANSLUCENT | EmberleafParticleEngine.FLAG_FLAT_XZ | EmberleafParticleEngine.FLAG_EXPANDING),
                        bx + 0.15 + nextFloat() * 0.70,
                        surfaceY,
                        bz + 0.15 + nextFloat() * 0.70,
                        0.0f, 0.0f, 0.0f,
                        0.0f, 1.0f,
                        0.25f + nextFloat() * 0.11f,
                        0.0f, 0.0f, 0.0f,
                        0xD8E8F6FF,
                        light,
                        13 + nextIntBound(8)
                );
                return;
            }
        }

        // 4b. Waterfall Mist (subtle mist where falling water hits a surface or pool)
        if (config.waterfallMistEnabled && !fluid.isSource() && fluid.getAmount() >= 6 && nextFloat() < 0.55f * density) {
            this.posBelow.set(bx, by - 1, bz);
            BlockState below = level.getBlockState(this.posBelow);
            boolean splashImpact = !below.isAir() && (below.getFluidState().isSource() || below.getFluidState().isEmpty());
            if (!splashImpact) {
                return;
            }
            // Confirm vertical water drop from above so flat flowing streams do not spam mist
            FluidState aboveFluid = aboveState.getFluidState();
            if (aboveFluid.isEmpty() || !aboveFluid.is(FluidTags.WATER)) {
                return;
            }
            int light = LightCoordsUtil.getLightCoords(level, this.pos);
            engine.spawn(
                    EmberleafParticleEngine.KIND_WATERFALL_MIST,
                    EmberleafSpriteRegistry.WATERFALL_MIST,
                    (byte) (EmberleafParticleEngine.FLAG_TRANSLUCENT | EmberleafParticleEngine.FLAG_EXPANDING | EmberleafParticleEngine.FLAG_WIND),
                    bx + 0.10 + nextFloat() * 0.80,
                    by + 0.20 + nextFloat() * 0.35,
                    bz + 0.10 + nextFloat() * 0.80,
                    (nextFloat() - 0.5f) * 0.018f,
                    0.016f + nextFloat() * 0.014f,
                    (nextFloat() - 0.5f) * 0.018f,
                    0.0005f,
                    0.96f,
                    0.38f + nextFloat() * 0.20f,
                    nextFloat() * 6.283f,
                    (nextFloat() - 0.5f) * 0.02f,
                    nextFloat() * 6.283f,
                    0x72EEF8FF,
                    light,
                    42 + nextIntBound(26)
            );
        }
    }

    private static boolean isFireflyBiome(Holder<Biome> biome) {
        return biome.is(Biomes.SWAMP)
                || biome.is(Biomes.MANGROVE_SWAMP)
                || biome.is(Biomes.PLAINS)
                || biome.is(Biomes.SUNFLOWER_PLAINS)
                || biome.is(Biomes.MEADOW)
                || biome.is(Biomes.FLOWER_FOREST)
                || biome.is(BiomeTags.IS_FOREST)
                || biome.is(BiomeTags.IS_RIVER);
    }

    // Fast allocation-free SplitMix64 PRNG
    private long nextLong() {
        long z = (this.rngState += 0x9E3779B97F4A7C15L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private float nextFloat() {
        return (nextLong() >>> 40) * 0x1.0p-24f;
    }

    private int nextIntBound(int bound) {
        return (int) (Long.remainderUnsigned(nextLong(), bound));
    }

    private int nextIntRange(int minInclusive, int maxInclusive) {
        return minInclusive + nextIntBound(maxInclusive - minInclusive + 1);
    }
}
