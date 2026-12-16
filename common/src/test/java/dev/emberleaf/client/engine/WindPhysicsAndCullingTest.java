package dev.emberleaf.client.engine;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.emberleaf.client.render.EmberleafQuadRenderState;
import dev.emberleaf.client.render.EmberleafSpriteRegistry;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validates O(1) swap-remove coherence, wind continuity, distance culling, flat horizontal orientation,
 * and mathematical equivalence of our zero-allocation scalar quad rotation against JOML.
 */
final class WindPhysicsAndCullingTest {

    @Test
    void swapRemovePreservesAllParallelSoAFields() {
        EmberleafParticleEngine engine = new EmberleafParticleEngine(64);
        for (int i = 0; i < 5; i++) {
            engine.spawn(
                    (byte) i, (byte) i, EmberleafParticleEngine.FLAG_WIND,
                    10.0 + i, 20.0 + i, 30.0 + i,
                    0f, 0f, 0f, 0f, 1f,
                    0.1f, 0f, 0f, 0f,
                    0xFF000000 | i, 0x00F000F0, 100
            );
        }
        assertEquals(5, engine.activeCount());

        // Remove middle element (index 1) -> last element (index 4) moves into slot 1
        engine.swapRemove(1);
        assertEquals(4, engine.activeCount());
        assertEquals(14.0, engine.xAt(1), 1e-9);
        assertEquals(24.0, engine.yAt(1), 1e-9);
        assertEquals(34.0, engine.zAt(1), 1e-9);
        assertEquals((byte) 4, engine.kindAt(1));
        assertEquals(0xFF000004, engine.argbAt(1));

        // Remove last element -> count decrements cleanly
        engine.swapRemove(3);
        assertEquals(3, engine.activeCount());
        assertEquals(0xFF000000, engine.argbAt(0));
        assertEquals(0xFF000004, engine.argbAt(1));
        assertEquals(0xFF000002, engine.argbAt(2));
    }

    @Test
    void globalWindIntensifiesInRainAndCalmsIndoors() {
        GlobalWindField wind = new GlobalWindField();
        wind.update(1200L, 0.0f, 0.0f);
        float clearMag = (float) Math.hypot(wind.baseWindX(), wind.baseWindZ());

        wind.update(1200L, 1.0f, 0.5f);
        float stormMag = (float) Math.hypot(wind.baseWindX(), wind.baseWindZ());

        assertTrue(stormMag > clearMag * 1.8f, "Storm wind should be substantially stronger than clear wind");
        assertEquals(0.0f, wind.sampleWindX(10.0, 20.0, 0.0f), 1e-7f);
        assertEquals(0.0f, wind.sampleWindZ(10.0, 20.0, 0.0f), 1e-7f);
    }

    @Test
    void scalarZeroAllocQuadMatchesJomlExactly() {
        Quaternionf q = new Quaternionf().rotationYXZ(0.65f, -0.35f, 0.42f);
        float cx = 3.25f, cy = -1.5f, cz = 7.75f, size = 0.18f;
        float u0 = 0.125f, u1 = 0.25f, v0 = 0.5f, v1 = 0.625f;

        RecordingConsumer actual = new RecordingConsumer();
        EmberleafQuadRenderState.emitQuadScalarZeroAlloc(
                actual, cx, cy, cz, q.x, q.y, q.z, q.w, size, u0, u1, v0, v1, 0xCC112233, 0x00F000F0
        );

        float[][] corners = {{1f, -1f}, {1f, 1f}, {-1f, 1f}, {-1f, -1f}};
        assertEquals(4, actual.count);
        for (int i = 0; i < 4; i++) {
            Vector3f expected = new Vector3f(corners[i][0], corners[i][1], 0.0f).rotate(q).mul(size).add(cx, cy, cz);
            assertEquals(expected.x, actual.xs[i], 1e-5f, "x mismatch at vertex " + i);
            assertEquals(expected.y, actual.ys[i], 1e-5f, "y mismatch at vertex " + i);
            assertEquals(expected.z, actual.zs[i], 1e-5f, "z mismatch at vertex " + i);
        }
    }

    @Test
    void flatHorizontalRainRippleFacesUpwardPositiveY() {
        RecordingConsumer rec = new RecordingConsumer();
        EmberleafQuadRenderState.emitQuadScalarZeroAlloc(
                rec, 0f, 0f, 0f,
                EmberleafParticleEngine.FLAT_QX,
                EmberleafParticleEngine.FLAT_QY,
                EmberleafParticleEngine.FLAT_QZ,
                EmberleafParticleEngine.FLAT_QW,
                0.5f, 0f, 1f, 0f, 1f, 0xFFFFFFFF, 0x00F000F0
        );
        // All vertices must lie in the Y = 0 horizontal plane
        for (int i = 0; i < 4; i++) {
            assertEquals(0.0f, rec.ys[i], 1e-5f);
        }
        // Cross product (v1 - v0) x (v2 - v0) must point in +Y (front-facing when viewed from above)
        Vector3f e1 = new Vector3f(rec.xs[1] - rec.xs[0], rec.ys[1] - rec.ys[0], rec.zs[1] - rec.zs[0]);
        Vector3f e2 = new Vector3f(rec.xs[2] - rec.xs[0], rec.ys[2] - rec.ys[0], rec.zs[2] - rec.zs[0]);
        Vector3f normal = e1.cross(e2);
        assertTrue(normal.y > 0.5f, "Flat water ripple normal must face +Y, got " + normal);
    }

    @Test
    void distanceCullingFiltersParticlesBeyondRange() {
        EmberleafSpriteRegistry.seedUnitUVsForTest();
        EmberleafParticleEngine engine = new EmberleafParticleEngine(64);
        EmberleafQuadRenderState state = new EmberleafQuadRenderState(64, false);

        // Near particle (5 blocks away) -> kept
        engine.spawn(EmberleafParticleEngine.KIND_LEAF, EmberleafSpriteRegistry.LEAF_OAK,
                EmberleafParticleEngine.FLAG_WIND, 5.0, 64.0, 0.0,
                0, 0, 0, 0, 1, 0.1f, 0, 0, 0, 0xFFFFFFFF, 0x00F000F0, 100);
        // Far particle (40 blocks away) -> culled at maxDistance=32
        engine.spawn(EmberleafParticleEngine.KIND_LEAF, EmberleafSpriteRegistry.LEAF_OAK,
                EmberleafParticleEngine.FLAG_WIND, 40.0, 64.0, 0.0,
                0, 0, 0, 0, 1, 0.1f, 0, 0, 0, 0xFFFFFFFF, 0x00F000F0, 100);

        engine.tickHeadless(10, 0f, 0f, 0, 64, 0, 0f);
        engine.extractRaw(state, null, 0.0, 64.0, 0.0, 0, 0, 0, 1, 0.5f, 32.0f);
        assertEquals(1, state.totalCount());
    }

    @Test
    void fireflyDispersesSmoothlyWhenPlayerApproaches() {
        EmberleafParticleEngine engine = new EmberleafParticleEngine(32);
        engine.spawn(EmberleafParticleEngine.KIND_FIREFLY, EmberleafSpriteRegistry.FIREFLY_GLOW,
                (byte) (EmberleafParticleEngine.FLAG_TRANSLUCENT | EmberleafParticleEngine.FLAG_EMISSIVE | EmberleafParticleEngine.FLAG_PULSING),
                1.0, 65.0, 0.0,
                0, 0, 0, 0, 0.94f, 0.09f, 0, 0, 0, 0xFFE8FF8A, 0x00F000F0, 120);

        double startX = engine.xAt(0);
        for (int t = 0; t < 15; t++) {
            engine.tickHeadless(t, 0f, 0f, 0.0, 64.0, 0.0, 0f);
        }
        assertTrue(engine.xAt(0) > startX + 0.15, "Firefly should gently drift away from approaching player");
    }

    private static final class RecordingConsumer implements VertexConsumer {
        final float[] xs = new float[4];
        final float[] ys = new float[4];
        final float[] zs = new float[4];
        int count;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            xs[count] = x;
            ys[count] = y;
            zs[count] = z;
            count++;
            return this;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setColor(int argb) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setUv3(float u, float v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float width) { return this; }
    }
}
