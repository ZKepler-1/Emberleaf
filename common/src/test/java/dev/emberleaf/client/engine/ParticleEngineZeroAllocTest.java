package dev.emberleaf.client.engine;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.emberleaf.client.render.EmberleafQuadRenderState;
import dev.emberleaf.client.render.EmberleafSpriteRegistry;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves strict 0-byte heap allocation in the Emberleaf hot path (spawn, SoA tick, swap-remove,
 * camera extraction, and Vanilla scalar quad emission) after JIT warm-up.
 */
final class ParticleEngineZeroAllocTest {

    @Test
    void hotPathAllocatesZeroBytesPerTickAndPerFrame() {
        EmberleafSpriteRegistry.seedUnitUVsForTest();
        EmberleafParticleEngine engine = new EmberleafParticleEngine(EmberleafParticleEngine.DEFAULT_CAPACITY);
        EmberleafQuadRenderState renderState = new EmberleafQuadRenderState(EmberleafParticleEngine.DEFAULT_CAPACITY, false);
        NoopVertexConsumer consumer = new NoopVertexConsumer();

        // Fill pool with representative mix of all particle kinds
        seedMixedParticles(engine, 2048);

        // JIT warm-up (2,000 full simulation + extraction + vertex emission frames)
        for (int i = 0; i < 2000; i++) {
            stepAndRender(engine, renderState, consumer, i);
        }

        com.sun.management.ThreadMXBean threadBean =
                (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        assertTrue(threadBean.isThreadAllocatedMemorySupported(), "JVM must support thread allocation tracking");
        threadBean.setThreadAllocatedMemoryEnabled(true);

        long tid = Thread.currentThread().threadId();
        long before = threadBean.getThreadAllocatedBytes(tid);

        // Sustained soak: 5,000 full ticks + extractions + vertex emissions with continuous spawn/swap-remove churn
        for (int frame = 0; frame < 5000; frame++) {
            stepAndRender(engine, renderState, consumer, 2000 + frame);
        }

        long after = threadBean.getThreadAllocatedBytes(tid);
        long allocatedBytes = after - before;

        assertTrue(consumer.vertexCount > 1_000_000L, "Expected substantial vertex emission during soak");
        assertEquals(0L, allocatedBytes,
                "Emberleaf hot path must allocate strictly 0 bytes across 5,000 ticks/frames, got: " + allocatedBytes);
    }

    private static void stepAndRender(
            EmberleafParticleEngine engine,
            EmberleafQuadRenderState renderState,
            NoopVertexConsumer consumer,
            int tick
    ) {
        // Spawn churn (refill expired slots up to 2048 active)
        while (engine.activeCount() < 2048) {
            int k = tick & 7;
            byte kind = (byte) (k % 7);
            byte sprite = (byte) (k % EmberleafSpriteRegistry.SPRITE_COUNT);
            byte flags = switch (kind) {
                case EmberleafParticleEngine.KIND_LEAF -> EmberleafParticleEngine.FLAG_WIND;
                case EmberleafParticleEngine.KIND_EMBER ->
                        (byte) (EmberleafParticleEngine.FLAG_TRANSLUCENT | EmberleafParticleEngine.FLAG_EMISSIVE | EmberleafParticleEngine.FLAG_WIND);
                case EmberleafParticleEngine.KIND_FIREFLY ->
                        (byte) (EmberleafParticleEngine.FLAG_TRANSLUCENT | EmberleafParticleEngine.FLAG_EMISSIVE | EmberleafParticleEngine.FLAG_PULSING);
                case EmberleafParticleEngine.KIND_RAIN_RIPPLE ->
                        (byte) (EmberleafParticleEngine.FLAG_TRANSLUCENT | EmberleafParticleEngine.FLAG_FLAT_XZ);
                default -> EmberleafParticleEngine.FLAG_TRANSLUCENT;
            };
            engine.spawn(
                    kind, sprite, flags,
                    (tick & 15) - 7.5, 64.0 + ((tick * 3) & 7), ((tick * 5) & 15) - 7.5,
                    0.01f, -0.01f, 0.01f,
                    0.002f, 0.98f,
                    0.09f, 0.1f, 0.03f, (tick & 63) * 0.1f,
                    0xE6FFFFFF, 0x00F000A0,
                    24 + (tick & 31)
            );
        }

        engine.tickHeadless(tick, 0.3f, 0.0f, 0.0, 64.0, 0.0, 1.0f);
        engine.extractRaw(
                renderState,
                null,
                0.0, 65.5, 0.0,
                0.0f, 0.0f, 0.0f, 1.0f,
                0.5f,
                32.0f
        );
        for (var layer : renderState.layers()) {
            renderState.buildLayer(layer, consumer);
        }
    }

    private static void seedMixedParticles(EmberleafParticleEngine engine, int count) {
        for (int i = 0; i < count; i++) {
            byte kind = (byte) (i % 7);
            engine.spawn(
                    kind,
                    (byte) (i % EmberleafSpriteRegistry.SPRITE_COUNT),
                    (byte) (EmberleafParticleEngine.FLAG_WIND | (kind == 0 ? 0 : EmberleafParticleEngine.FLAG_TRANSLUCENT)),
                    (i & 15) - 8.0, 64.0 + ((i >>> 4) & 7), ((i >>> 7) & 15) - 8.0,
                    0.01f, -0.01f, 0.005f,
                    0.002f, 0.98f,
                    0.08f, 0.0f, 0.04f, i * 0.17f,
                    0xFFFFFFFF, 0x00F000F0,
                    15 + (i % 40)
            );
        }
    }

    private static final class NoopVertexConsumer implements VertexConsumer {
        long vertexCount;
        float sink;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.vertexCount++;
            this.sink += x + y + z;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }
}
