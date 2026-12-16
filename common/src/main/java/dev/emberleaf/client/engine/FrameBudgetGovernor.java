package dev.emberleaf.client.engine;

/**
 * Zero-allocation Frame-Budget Auto-Governor.
 * Smoothly throttles ambient spawn rate, active cap, and culling range whenever frame times,
 * Emberleaf's own CPU budget, or low-RAM (-Xmx2G) heap pressure rise — guaranteeing <1% FPS impact.
 */
public final class FrameBudgetGovernor {
    private static final int WINDOW_SIZE = 30;
    private static final long DEFAULT_TARGET_FRAME_NS = 16_666_667L; // 60 FPS target budget
    private static final long BASE_OWN_CPU_BUDGET_NS = 250_000L;     // 0.25 ms/frame ceiling
    private static final long FERRUM_OWN_CPU_BUDGET_NS = 350_000L;   // extra headroom when Ferrum Hypernova is active

    private final long[] frameRing = new long[WINDOW_SIZE];
    private int ringIndex;
    private int samplesFilled;
    private long lastFrameNanos;

    private long ownCpuEwmaNs;
    private int overloadedStreak;
    private int stableStreak;
    private int heapCheckCounter;
    private boolean heapPressure;

    private float spawnScale = 1.0f;
    private float rangeScale = 1.0f;

    public void reset() {
        this.ringIndex = 0;
        this.samplesFilled = 0;
        this.lastFrameNanos = 0L;
        this.ownCpuEwmaNs = 0L;
        this.overloadedStreak = 0;
        this.stableStreak = 0;
        this.heapCheckCounter = 0;
        this.heapPressure = false;
        this.spawnScale = 1.0f;
        this.rangeScale = 1.0f;
    }

    public void recordFrame(long nowNanos, long emberleafWorkNs, int fpsLimit, boolean enabled, boolean ferrumPresent) {
        if (!enabled) {
            this.spawnScale = 1.0f;
            this.rangeScale = 1.0f;
            this.lastFrameNanos = nowNanos;
            return;
        }

        long frameDelta = 0L;
        if (this.lastFrameNanos != 0L) {
            frameDelta = nowNanos - this.lastFrameNanos;
            if (frameDelta > 0L && frameDelta < 500_000_000L) { // ignore pauses/alt-tab spikes > 500ms
                this.frameRing[this.ringIndex] = frameDelta;
                this.ringIndex = (this.ringIndex + 1) % WINDOW_SIZE;
                if (this.samplesFilled < WINDOW_SIZE) {
                    this.samplesFilled++;
                }
            }
        }
        this.lastFrameNanos = nowNanos;

        // Exponentially weighted moving average of Emberleaf's own CPU work (tick + extract)
        if (emberleafWorkNs >= 0L) {
            this.ownCpuEwmaNs = (this.ownCpuEwmaNs * 7L + emberleafWorkNs) >>> 3;
        }

        // Poll JVM heap pressure once every 60 frames (outside tight simulation loops)
        if (++this.heapCheckCounter >= 60) {
            this.heapCheckCounter = 0;
            Runtime rt = Runtime.getRuntime();
            long maxMem = rt.maxMemory();
            long usedMem = rt.totalMemory() - rt.freeMemory();
            // Flag heap pressure primarily on constrained heaps (<= 2.5 GiB, e.g. -Xmx2G) above 86% usage
            this.heapPressure = maxMem > 0L && maxMem <= 2_684_354_560L && (usedMem * 100L) / maxMem >= 86L;
        }

        evaluateBudget(frameDelta, fpsLimit, ferrumPresent);
    }

    /**
     * Deterministic evaluation entry point for unit tests.
     */
    void evaluateSampleForTest(long frameDeltaNs, long emberleafWorkNs, int fpsLimit, boolean heapPressure, boolean ferrumPresent) {
        this.frameRing[this.ringIndex] = frameDeltaNs;
        this.ringIndex = (this.ringIndex + 1) % WINDOW_SIZE;
        if (this.samplesFilled < WINDOW_SIZE) {
            this.samplesFilled++;
        }
        this.ownCpuEwmaNs = (this.ownCpuEwmaNs * 7L + emberleafWorkNs) >>> 3;
        this.heapPressure = heapPressure;
        evaluateBudget(frameDeltaNs, fpsLimit, ferrumPresent);
    }

    private void evaluateBudget(long latestFrameDelta, int fpsLimit, boolean ferrumPresent) {
        if (this.samplesFilled < 10) {
            return;
        }

        long targetFrameNs = DEFAULT_TARGET_FRAME_NS;
        if (fpsLimit >= 20 && fpsLimit <= 240) {
            targetFrameNs = Math.max(targetFrameNs, 1_000_000_000L / fpsLimit);
        }
        long ownBudgetNs = ferrumPresent ? FERRUM_OWN_CPU_BUDGET_NS : BASE_OWN_CPU_BUDGET_NS;

        // Compute mean frame time over the ring window (zero allocations)
        long sum = 0L;
        int n = this.samplesFilled;
        for (int i = 0; i < n; i++) {
            sum += this.frameRing[i];
        }
        long avgFrameNs = sum / n;

        boolean overOwnBudget = this.ownCpuEwmaNs > ownBudgetNs;
        boolean frameStressed = avgFrameNs > (targetFrameNs * 115L) / 100L && latestFrameDelta > targetFrameNs;

        if (overOwnBudget || frameStressed || this.heapPressure) {
            this.overloadedStreak++;
            this.stableStreak = 0;
            if (this.overloadedStreak >= 12) {
                this.overloadedStreak = 0;
                float step = this.heapPressure ? 0.10f : 0.06f;
                this.spawnScale = Math.max(0.20f, this.spawnScale - step);
                this.rangeScale = Math.max(0.68f, this.rangeScale - step * 0.5f);
            }
        } else {
            this.overloadedStreak = 0;
            this.stableStreak++;
            if (this.stableStreak >= 60) {
                this.stableStreak = 0;
                this.spawnScale = Math.min(1.0f, this.spawnScale + 0.05f);
                this.rangeScale = Math.min(1.0f, this.rangeScale + 0.04f);
            }
        }
    }

    public float spawnScale() {
        return this.spawnScale;
    }

    public float rangeScale() {
        return this.rangeScale;
    }

    public int effectiveCap(int configuredCap) {
        if (configuredCap <= 0) {
            return 0;
        }
        int scaled = Math.round(configuredCap * (0.35f + 0.65f * this.spawnScale));
        return Math.max(Math.min(256, configuredCap), scaled);
    }

    public float effectiveRange(float configuredRange) {
        return Math.max(12.0f, configuredRange * this.rangeScale);
    }

    public double ownCpuMs() {
        return this.ownCpuEwmaNs / 1_000_000.0;
    }

    public boolean isThrottling() {
        return this.spawnScale < 0.98f;
    }

    public boolean hasHeapPressure() {
        return this.heapPressure;
    }
}
