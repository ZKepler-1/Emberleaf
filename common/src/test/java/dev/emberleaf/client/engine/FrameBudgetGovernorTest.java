package dev.emberleaf.client.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies FrameBudgetGovernor smooth throttling under load/heap pressure and hysteresis recovery.
 */
final class FrameBudgetGovernorTest {

    @Test
    void staysAtFullScaleWhenWithinBudget() {
        FrameBudgetGovernor gov = new FrameBudgetGovernor();
        for (int i = 0; i < 120; i++) {
            gov.evaluateSampleForTest(12_000_000L, 90_000L, 60, false, false);
        }
        assertEquals(1.0f, gov.spawnScale(), 1e-4f);
        assertEquals(1.0f, gov.rangeScale(), 1e-4f);
        assertFalse(gov.isThrottling());
    }

    @Test
    void throttlesSmoothlyUnderHighFrameTimeAndRecoversWithHysteresis() {
        FrameBudgetGovernor gov = new FrameBudgetGovernor();
        // Sustained heavy frame times (26 ms/frame on a 60 FPS target)
        for (int i = 0; i < 60; i++) {
            gov.evaluateSampleForTest(26_000_000L, 120_000L, 60, false, false);
        }
        float throttled = gov.spawnScale();
        assertTrue(gov.isThrottling(), "Governor should throttle under sustained 26ms frames");
        assertTrue(throttled < 0.88f && throttled >= 0.20f, "Throttle must be smooth and bounded: " + throttled);
        assertTrue(gov.effectiveCap(2048) < 2048 && gov.effectiveCap(2048) >= 256);

        // Now return to healthy 10ms frames and verify gradual recovery
        for (int i = 0; i < 200; i++) {
            gov.evaluateSampleForTest(10_000_000L, 60_000L, 60, false, false);
        }
        assertTrue(gov.spawnScale() > throttled, "Governor should smoothly recover once load subsides");
    }

    @Test
    void throttlesFasterUnderLowRamHeapPressure() {
        FrameBudgetGovernor gov = new FrameBudgetGovernor();
        for (int i = 0; i < 48; i++) {
            gov.evaluateSampleForTest(15_000_000L, 80_000L, 60, true, false);
        }
        assertTrue(gov.hasHeapPressure());
        assertTrue(gov.spawnScale() <= 0.80f, "Expected heap-pressure throttling on -Xmx2G style load");
    }

    @Test
    void ferrumSynergyGrantsExtraCpuHeadroom() {
        FrameBudgetGovernor withoutFerrum = new FrameBudgetGovernor();
        FrameBudgetGovernor withFerrum = new FrameBudgetGovernor();
        for (int i = 0; i < 60; i++) {
            // 0.30 ms own CPU: over 0.25 ms base budget, within 0.35 ms Ferrum synergy budget
            withoutFerrum.evaluateSampleForTest(11_000_000L, 300_000L, 60, false, false);
            withFerrum.evaluateSampleForTest(11_000_000L, 300_000L, 60, false, true);
        }
        assertTrue(withoutFerrum.isThrottling());
        assertFalse(withFerrum.isThrottling());
    }
}
