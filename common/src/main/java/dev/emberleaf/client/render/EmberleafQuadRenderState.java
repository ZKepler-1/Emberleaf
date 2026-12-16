package dev.emberleaf.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.emberleaf.platform.EmberleafPlatform;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;

import java.util.AbstractSet;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * Zero-allocation {@link QuadParticleRenderState} specialization submitted directly to Minecraft 26.3's
 * RenderPearl {@code QuadParticleFeatureRenderer}.
 *
 * <p>Because it reuses the exact vanilla {@link SingleQuadParticle.Layer#OPAQUE} and
 * {@link SingleQuadParticle.Layer#TRANSLUCENT} singletons on the shared particles TextureAtlas:
 * <ul>
 *   <li>RenderPearl coalesces Emberleaf quads into the same {@code StagedVertexBuffer.Draw} as vanilla particles.</li>
 *   <li>Iris 1.12.3+ routes both layers through its native {@code PARTICLES} / {@code PARTICLES_TRANS} shader keys.</li>
 *   <li>When Sodium 0.9.4+ is present, {@code super.renderRotatedQuad} invokes Sodium's zero-heap
 *       {@code MemoryStack} fast-path; when running Vanilla without Sodium, our scalar inline quaternion path
 *       avoids Vanilla's 5 JOML object allocations per particle.</li>
 * </ul>
 */
public final class EmberleafQuadRenderState extends QuadParticleRenderState {
    private static final int FLOATS_PER_QUAD = 12;
    private static final int INTS_PER_QUAD = 2;

    private final int capacity;
    private final boolean useSodiumFastPath;

    private final float[] opaqueFloats;
    private final int[] opaqueInts;
    private int opaqueCount;

    private final float[] translucentFloats;
    private final int[] translucentInts;
    private int translucentCount;

    /**
     * Single-instance zero-allocation layer view + reusable iterator for render-thread sequential iteration.
     */
    private final ReusableLayerSet activeLayerView = new ReusableLayerSet();

    public EmberleafQuadRenderState(int capacity) {
        this(capacity, EmberleafPlatform.get().isModLoaded("sodium"));
    }

    public EmberleafQuadRenderState(int capacity, boolean useSodiumFastPath) {
        this.capacity = Math.max(64, capacity);
        this.useSodiumFastPath = useSodiumFastPath;
        this.opaqueFloats = new float[this.capacity * FLOATS_PER_QUAD];
        this.opaqueInts = new int[this.capacity * INTS_PER_QUAD];
        this.translucentFloats = new float[this.capacity * FLOATS_PER_QUAD];
        this.translucentInts = new int[this.capacity * INTS_PER_QUAD];
    }

    public void resetCounts() {
        this.opaqueCount = 0;
        this.translucentCount = 0;
    }

    @Override
    public void clear() {
        this.opaqueCount = 0;
        this.translucentCount = 0;
    }

    @Override
    public boolean isEmpty() {
        return (this.opaqueCount | this.translucentCount) == 0;
    }

    public int opaqueCount() {
        return this.opaqueCount;
    }

    public int translucentCount() {
        return this.translucentCount;
    }

    public int totalCount() {
        return this.opaqueCount + this.translucentCount;
    }

    public void addOpaque(
            float x, float y, float z,
            float qx, float qy, float qz, float qw,
            float size,
            float u0, float u1, float v0, float v1,
            int argb, int lightCoords
    ) {
        int idx = this.opaqueCount;
        if (idx >= this.capacity) {
            return;
        }
        int f = idx * FLOATS_PER_QUAD;
        float[] fv = this.opaqueFloats;
        fv[f] = x;
        fv[f + 1] = y;
        fv[f + 2] = z;
        fv[f + 3] = qx;
        fv[f + 4] = qy;
        fv[f + 5] = qz;
        fv[f + 6] = qw;
        fv[f + 7] = size;
        fv[f + 8] = u0;
        fv[f + 9] = u1;
        fv[f + 10] = v0;
        fv[f + 11] = v1;

        int ii = idx * INTS_PER_QUAD;
        int[] iv = this.opaqueInts;
        iv[ii] = argb;
        iv[ii + 1] = lightCoords;
        this.opaqueCount = idx + 1;
    }

    public void addTranslucent(
            float x, float y, float z,
            float qx, float qy, float qz, float qw,
            float size,
            float u0, float u1, float v0, float v1,
            int argb, int lightCoords
    ) {
        int idx = this.translucentCount;
        if (idx >= this.capacity) {
            return;
        }
        int f = idx * FLOATS_PER_QUAD;
        float[] fv = this.translucentFloats;
        fv[f] = x;
        fv[f + 1] = y;
        fv[f + 2] = z;
        fv[f + 3] = qx;
        fv[f + 4] = qy;
        fv[f + 5] = qz;
        fv[f + 6] = qw;
        fv[f + 7] = size;
        fv[f + 8] = u0;
        fv[f + 9] = u1;
        fv[f + 10] = v0;
        fv[f + 11] = v1;

        int ii = idx * INTS_PER_QUAD;
        int[] iv = this.translucentInts;
        iv[ii] = argb;
        iv[ii + 1] = lightCoords;
        this.translucentCount = idx + 1;
    }

    @Override
    public Set<SingleQuadParticle.Layer> layers() {
        this.activeLayerView.configure(this.opaqueCount > 0, this.translucentCount > 0);
        return this.activeLayerView;
    }

    @Override
    public void submit(SubmitNodeCollector collector, CameraRenderState cameraState) {
        if ((this.opaqueCount | this.translucentCount) != 0) {
            collector.submitQuadParticleGroup(this);
        }
    }

    @Override
    public void buildLayer(SingleQuadParticle.Layer layer, VertexConsumer consumer) {
        if (layer == SingleQuadParticle.Layer.OPAQUE) {
            emitBuffer(consumer, this.opaqueFloats, this.opaqueInts, this.opaqueCount);
        } else if (layer == SingleQuadParticle.Layer.TRANSLUCENT) {
            emitBuffer(consumer, this.translucentFloats, this.translucentInts, this.translucentCount);
        }
    }

    private void emitBuffer(VertexConsumer consumer, float[] fv, int[] iv, int count) {
        if (count <= 0) {
            return;
        }
        if (this.useSodiumFastPath) {
            for (int i = 0; i < count; i++) {
                int f = i * FLOATS_PER_QUAD;
                int ii = i * INTS_PER_QUAD;
                super.renderRotatedQuad(
                        consumer,
                        fv[f], fv[f + 1], fv[f + 2],
                        fv[f + 3], fv[f + 4], fv[f + 5], fv[f + 6],
                        fv[f + 7],
                        fv[f + 8], fv[f + 9], fv[f + 10], fv[f + 11],
                        iv[ii], iv[ii + 1]
                );
            }
            return;
        }

        for (int i = 0; i < count; i++) {
            int f = i * FLOATS_PER_QUAD;
            int ii = i * INTS_PER_QUAD;
            emitQuadScalarZeroAlloc(
                    consumer,
                    fv[f], fv[f + 1], fv[f + 2],
                    fv[f + 3], fv[f + 4], fv[f + 5], fv[f + 6],
                    fv[f + 7],
                    fv[f + 8], fv[f + 9], fv[f + 10], fv[f + 11],
                    iv[ii], iv[ii + 1]
            );
        }
    }

    /**
     * Exact algebraic equivalent of {@code QuadParticleRenderState.renderRotatedQuad} with zero heap allocations
     * and one quaternion basis evaluation per quad instead of four vector rotations.
     */
    public static void emitQuadScalarZeroAlloc(
            VertexConsumer consumer,
            float x, float y, float z,
            float qx, float qy, float qz, float qw,
            float size,
            float u0, float u1, float v0, float v1,
            int argb, int lightCoords
    ) {
        float xx = qx * qx;
        float yy = qy * qy;
        float zz = qz * qz;
        float xy = qx * qy;
        float xz = qx * qz;
        float yz = qy * qz;
        float wx = qw * qx;
        float wy = qw * qy;
        float wz = qw * qz;

        // Rotated local X axis (+1, 0, 0) * size
        float rx = (1.0f - 2.0f * (yy + zz)) * size;
        float ry = 2.0f * (xy + wz) * size;
        float rz = 2.0f * (xz - wy) * size;

        // Rotated local Y axis (0, +1, 0) * size
        float ux = 2.0f * (xy - wz) * size;
        float uy = (1.0f - 2.0f * (xx + zz)) * size;
        float uz = 2.0f * (yz + wx) * size;

        // Matches vanilla vertex order: (+1,-1)->(u1,v1), (+1,+1)->(u1,v0), (-1,+1)->(u0,v0), (-1,-1)->(u0,v1)
        consumer.addVertex(x + rx - ux, y + ry - uy, z + rz - uz).setUv(u1, v1).setColor(argb).setLight(lightCoords);
        consumer.addVertex(x + rx + ux, y + ry + uy, z + rz + uz).setUv(u1, v0).setColor(argb).setLight(lightCoords);
        consumer.addVertex(x - rx + ux, y - ry + uy, z - rz + uz).setUv(u0, v0).setColor(argb).setLight(lightCoords);
        consumer.addVertex(x - rx - ux, y - ry - uy, z - rz - uz).setUv(u0, v1).setColor(argb).setLight(lightCoords);
    }

    private static final class ReusableLayerSet extends AbstractSet<SingleQuadParticle.Layer>
            implements Iterator<SingleQuadParticle.Layer> {
        private final SingleQuadParticle.Layer[] items = new SingleQuadParticle.Layer[2];
        private int len;
        private int cursor;

        void configure(boolean hasOpaque, boolean hasTranslucent) {
            int n = 0;
            if (hasOpaque) {
                items[n++] = SingleQuadParticle.Layer.OPAQUE;
            }
            if (hasTranslucent) {
                items[n++] = SingleQuadParticle.Layer.TRANSLUCENT;
            }
            this.len = n;
        }

        @Override
        public Iterator<SingleQuadParticle.Layer> iterator() {
            this.cursor = 0;
            return this;
        }

        @Override
        public int size() {
            return this.len;
        }

        @Override
        public boolean hasNext() {
            return this.cursor < this.len;
        }

        @Override
        public SingleQuadParticle.Layer next() {
            int idx = this.cursor;
            if (idx >= this.len) {
                throw new NoSuchElementException();
            }
            this.cursor = idx + 1;
            return this.items[idx];
        }
    }
}
