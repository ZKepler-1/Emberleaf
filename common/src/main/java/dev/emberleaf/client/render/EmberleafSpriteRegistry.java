package dev.emberleaf.client.render;

import dev.emberleaf.EmberleafConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

/**
 * Primitive UV cache for all Emberleaf particle sprites packed into vanilla's particles TextureAtlas.
 * Zero HashMap lookups or allocations in the per-frame render hot path.
 */
public final class EmberleafSpriteRegistry {
    public static final byte LEAF_OAK = 0;
    public static final byte LEAF_BIRCH = 1;
    public static final byte LEAF_SPRUCE = 2;
    public static final byte LEAF_CHERRY = 3;
    public static final byte LEAF_PALE = 4;
    public static final byte EMBER_WARM_0 = 5;
    public static final byte EMBER_WARM_1 = 6;
    public static final byte EMBER_SOUL = 7;
    public static final byte FIREFLY_GLOW = 8;
    public static final byte CAVE_MOTE = 9;
    public static final byte CAVE_SPORE = 10;
    public static final byte RAIN_RIPPLE_0 = 11;
    public static final byte RAIN_RIPPLE_1 = 12;
    public static final byte RAIN_RIPPLE_2 = 13;
    public static final byte WATERFALL_MIST = 14;
    public static final byte SNOW_DRIFT_0 = 15;
    public static final byte SNOW_DRIFT_1 = 16;

    public static final int SPRITE_COUNT = 17;

    public static final String[] SPRITE_NAMES = {
            "leaf_oak",
            "leaf_birch",
            "leaf_spruce",
            "leaf_cherry",
            "leaf_pale",
            "ember_warm_0",
            "ember_warm_1",
            "ember_soul",
            "firefly_glow",
            "cave_mote",
            "cave_spore",
            "rain_ripple_0",
            "rain_ripple_1",
            "rain_ripple_2",
            "waterfall_mist",
            "snow_drift_0",
            "snow_drift_1"
    };

    private static final Identifier[] SPRITE_IDS = new Identifier[SPRITE_COUNT];
    private static final float[] U0 = new float[SPRITE_COUNT];
    private static final float[] U1 = new float[SPRITE_COUNT];
    private static final float[] V0 = new float[SPRITE_COUNT];
    private static final float[] V1 = new float[SPRITE_COUNT];

    private static volatile boolean loaded;

    static {
        for (int i = 0; i < SPRITE_COUNT; i++) {
            SPRITE_IDS[i] = Identifier.fromNamespaceAndPath(EmberleafConstants.MOD_ID, SPRITE_NAMES[i]);
            U0[i] = 0.0f;
            U1[i] = 1.0f;
            V0[i] = 0.0f;
            V1[i] = 1.0f;
        }
    }

    private EmberleafSpriteRegistry() {
    }

    public static void invalidate() {
        loaded = false;
    }

    public static void ensureLoaded() {
        if (loaded) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getAtlasManager() == null) {
            return;
        }
        try {
            TextureAtlas atlas = mc.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
            reloadFromAtlas(atlas);
        } catch (Throwable t) {
            EmberleafConstants.LOGGER.warn("Failed to resolve Emberleaf sprites from particles atlas: {}", t.getMessage());
        }
    }

    public static void reloadFromAtlas(TextureAtlas atlas) {
        for (int i = 0; i < SPRITE_COUNT; i++) {
            TextureAtlasSprite sprite = atlas.getSprite(SPRITE_IDS[i]);
            U0[i] = sprite.getU0();
            U1[i] = sprite.getU1();
            V0[i] = sprite.getV0();
            V1[i] = sprite.getV1();
        }
        loaded = true;
    }

    /**
     * Used by headless unit tests to seed deterministic UVs without a GL/RenderPearl context.
     */
    public static void seedUnitUVsForTest() {
        for (int i = 0; i < SPRITE_COUNT; i++) {
            U0[i] = 0.0f;
            U1[i] = 1.0f;
            V0[i] = 0.0f;
            V1[i] = 1.0f;
        }
        loaded = true;
    }

    public static float u0(int spriteId) {
        return U0[spriteId];
    }

    public static float u1(int spriteId) {
        return U1[spriteId];
    }

    public static float v0(int spriteId) {
        return V0[spriteId];
    }

    public static float v1(int spriteId) {
        return V1[spriteId];
    }
}
