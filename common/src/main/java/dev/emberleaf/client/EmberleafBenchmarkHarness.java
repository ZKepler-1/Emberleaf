package dev.emberleaf.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.emberleaf.EmberleafConstants;
import dev.emberleaf.client.config.EmberleafPreset;
import dev.emberleaf.client.engine.EmberleafParticleEngine;
import dev.emberleaf.client.engine.FrameBudgetGovernor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.File;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Strictly opt-in deterministic benchmark & 1080p screenshot harness.
 * Completely inert (zero overhead) unless {@code EMBERLEAF_BENCH_LABEL} is set in the environment.
 */
public final class EmberleafBenchmarkHarness {
    private static final String LABEL = System.getenv("EMBERLEAF_BENCH_LABEL");
    public static final boolean ACTIVE = LABEL != null && !LABEL.isBlank();

    private static final String WORLD = envOr("EMBERLEAF_BENCH_WORLD", "emberleaf_bench");
    private static final String MODE = envOr("EMBERLEAF_BENCH_MODE", "bench");
    private static final String PRESET = envOr("EMBERLEAF_BENCH_PRESET", "subtle_vanilla");
    private static final String SHOT_NAME = envOr("EMBERLEAF_BENCH_SCREENSHOT", "");
    private static final int WARMUP_SEC = envInt("EMBERLEAF_BENCH_WARMUP_SEC", 8);
    private static final int MEASURE_SEC = envInt("EMBERLEAF_BENCH_MEASURE_SEC", 20);

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static boolean worldOpening;
    private static boolean sceneBuilt;
    private static boolean finished;
    private static int inWorldTicks;

    // Benchmark measurement state
    private static boolean measuring;
    private static long measureStartNs;
    private static long lastFrameNs;
    private static long[] frameTimesNs = new long[32768];
    private static int frameCount;
    private static long gcCountStart;
    private static long gcTimeStart;
    private static long allocBytesStart;
    private static long activeParticleSum;
    private static int activeParticleMax;
    private static double cpuMsSum;
    private static int tickSamples;
    private static float minGovScale = 1.0f;

    // Anchor coordinates computed once from terrain height near spawn
    private static int anchorX = 0;
    private static int anchorY = 70;
    private static int anchorZ = 0;

    // Showcase step machine
    private static int showcaseStep;
    private static int showcaseStepTicks;

    private EmberleafBenchmarkHarness() {
    }

    public static void onClientTick(Minecraft mc) {
        if (!ACTIVE || finished || mc == null) {
            return;
        }

        // Auto-open deterministic world from TitleScreen
        if (mc.level == null) {
            if (!worldOpening && mc.gui != null && mc.gui.screen() instanceof TitleScreen) {
                worldOpening = true;
                EmberleafConstants.LOGGER.info("[Bench] Auto-opening world '{}' for label '{}' (mode={}, preset={})",
                        WORLD, LABEL, MODE, PRESET);
                mc.createWorldOpenFlows().openWorld(WORLD, () -> {
                });
            }
            return;
        }

        if (mc.player == null) {
            return;
        }

        inWorldTicks++;

        // Apply requested preset on first tick in world
        if (inWorldTicks == 1) {
            EmberleafPreset p = EmberleafPreset.byId(PRESET);
            EmberleafClient.applyPresetAndSave(p);
            EmberleafClient.setCompareVanillaMode(false);
        }

        // Build deterministic forest + hearth + lake + waterfall diorama near spawn once
        if (!sceneBuilt && inWorldTicks >= 15) {
            IntegratedServer server = mc.getSingleplayerServer();
            if (server != null) {
                sceneBuilt = true;
                buildShowcaseDiorama(server, mc);
            }
            return;
        }
        if (!sceneBuilt) {
            return;
        }

        if ("showcase".equalsIgnoreCase(MODE)) {
            tickShowcase(mc);
        } else {
            tickBenchmark(mc);
        }
    }

    public static void onFrameRendered() {
        if (!ACTIVE || !measuring || finished) {
            return;
        }
        long now = System.nanoTime();
        if (lastFrameNs != 0L) {
            long dt = now - lastFrameNs;
            if (dt > 0L && dt < 2_000_000_000L) {
                if (frameCount >= frameTimesNs.length) {
                    frameTimesNs = Arrays.copyOf(frameTimesNs, frameTimesNs.length * 2);
                }
                frameTimesNs[frameCount++] = dt;
            }
        }
        lastFrameNs = now;
    }

    private static void tickBenchmark(Minecraft mc) {
        int warmupTicks = WARMUP_SEC * 20;
        int measureTicks = MEASURE_SEC * 20;
        int elapsed = inWorldTicks - 20;
        if (elapsed < 0) {
            return;
        }

        // Deterministic smooth camera orbit looking across forest canopy, hearth embers, and lake
        double angle = elapsed * 0.015;
        double camX = anchorX + Math.cos(angle) * 14.0;
        double camY = anchorY + 5.5 + Math.sin(angle * 0.5) * 1.2;
        double camZ = anchorZ + Math.sin(angle) * 14.0;
        float yaw = (float) Math.toDegrees(Math.atan2(anchorZ - camZ, anchorX - camX)) - 90.0f;
        float pitch = 14.0f;

        IntegratedServer server = mc.getSingleplayerServer();
        if (server != null) {
            teleportPlayer(server, camX, camY, camZ, yaw, pitch);
        }

        if (elapsed == warmupTicks) {
            measuring = true;
            measureStartNs = System.nanoTime();
            lastFrameNs = 0L;
            frameCount = 0;
            activeParticleSum = 0L;
            activeParticleMax = 0;
            cpuMsSum = 0.0;
            tickSamples = 0;
            minGovScale = 1.0f;
            gcCountStart = totalGcCount();
            gcTimeStart = totalGcTimeMs();
            allocBytesStart = totalThreadAllocatedBytes();
            EmberleafConstants.LOGGER.info("[Bench] Warmup complete. Measuring {}s for '{}'...", MEASURE_SEC, LABEL);
        }

        if (measuring) {
            EmberleafParticleEngine eng = EmberleafClient.engine();
            FrameBudgetGovernor gov = EmberleafClient.governor();
            if (eng != null) {
                int a = eng.activeCount();
                activeParticleSum += a;
                if (a > activeParticleMax) {
                    activeParticleMax = a;
                }
            }
            if (gov != null) {
                cpuMsSum += gov.ownCpuMs();
                if (gov.spawnScale() < minGovScale) {
                    minGovScale = gov.spawnScale();
                }
            }
            tickSamples++;

            if (elapsed == warmupTicks + measureTicks - 10 && !SHOT_NAME.isBlank()) {
                setHudHidden(mc, true);
                captureShot(mc, SHOT_NAME);
            }

            if (elapsed >= warmupTicks + measureTicks) {
                measuring = false;
                writeBenchmarkReport(mc);
                finished = true;
                mc.stop();
            }
        }
    }

    private static void tickShowcase(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        showcaseStepTicks++;

        switch (showcaseStep) {
            case 0 -> {
                // Scene 1 (Golden twilight clearing: oak/cherry canopy + campfire + soul campfire + fireflies)
                if (showcaseStepTicks == 1) {
                    setHudHidden(mc, true);
                    EmberleafClient.applyPresetAndSave(EmberleafPreset.CINEMATIC);
                    EmberleafClient.setCompareVanillaMode(false);
                    runCmd(server, "/weather clear 6000");
                    runCmd(server, "/time set 13200");
                    teleportPlayer(server, anchorX - 8.5, anchorY + 2.6, anchorZ - 8.5, -45.0f, 8.0f);
                }
                if (showcaseStepTicks == 110) {
                    // Capture After (Emberleaf ON)
                    captureShot(mc, LABEL + "_02_after_emberleaf.png");
                    // Instantly toggle to Vanilla Before on exact same spot
                    EmberleafClient.setCompareVanillaMode(true);
                }
                if (showcaseStepTicks == 116) {
                    captureShot(mc, LABEL + "_01_before_vanilla.png");
                    EmberleafClient.setCompareVanillaMode(false);
                    nextShowcaseStep();
                }
            }
            case 1 -> {
                // Scene 2 (Daylight Cherry, Birch & Oak leaves drifting in wind)
                if (showcaseStepTicks == 1) {
                    setHudHidden(mc, true);
                    runCmd(server, "/weather clear 6000");
                    runCmd(server, "/time set 4200");
                    teleportPlayer(server, anchorX - 10.5, anchorY + 3.4, anchorZ + 2.5, -78.0f, 6.0f);
                }
                if (showcaseStepTicks == 100) {
                    captureShot(mc, LABEL + "_03_cherry_birch_wind.png");
                    nextShowcaseStep();
                }
            }
            case 2 -> {
                // Scene 3 (Night Hearth Embers + Soul Fire + Living Fireflies — unobstructed view of hearth & lake)
                if (showcaseStepTicks == 1) {
                    setHudHidden(mc, true);
                    runCmd(server, "/weather clear 6000");
                    runCmd(server, "/time set 18000");
                    teleportPlayer(server, anchorX - 6.8, anchorY + 2.2, anchorZ - 5.2, -52.0f, 10.0f);
                }
                if (showcaseStepTicks == 115) {
                    captureShot(mc, LABEL + "_04_hearth_fireflies_night.png");
                    nextShowcaseStep();
                }
            }
            case 3 -> {
                // Scene 4 (Rain over lake + concentric water rings + mossy waterfall mist)
                if (showcaseStepTicks == 1) {
                    setHudHidden(mc, true);
                    runCmd(server, "/time set 6000");
                    runCmd(server, "/weather rain 6000");
                    teleportPlayer(server, anchorX + 2.5, anchorY + 3.0, anchorZ + 2.5, -42.0f, 16.0f);
                }
                if (showcaseStepTicks == 110) {
                    captureShot(mc, LABEL + "_05_rain_lake_waterfall.png");
                    nextShowcaseStep();
                }
            }
            case 4 -> {
                // Scene 5 (Native /emberleaf config screen over live twilight scene)
                if (showcaseStepTicks == 1) {
                    setHudHidden(mc, false);
                    runCmd(server, "/weather clear 6000");
                    runCmd(server, "/time set 13200");
                    teleportPlayer(server, anchorX - 8.5, anchorY + 2.6, anchorZ - 8.5, -45.0f, 8.0f);
                }
                if (showcaseStepTicks == 35) {
                    mc.gui.setScreen(EmberleafClient.createConfigScreen(null));
                }
                if (showcaseStepTicks == 50) {
                    captureShot(mc, LABEL + "_06_config_screen.png");
                    mc.gui.setScreen(null);
                    finished = true;
                    EmberleafConstants.LOGGER.info("[Bench] Showcase captures complete for '{}'.", LABEL);
                    mc.stop();
                }
            }
            default -> {
                finished = true;
                mc.stop();
            }
        }
    }

    private static void nextShowcaseStep() {
        showcaseStep++;
        showcaseStepTicks = 0;
    }

    private static void buildShowcaseDiorama(IntegratedServer server, Minecraft mc) {
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().isEmpty()
                    ? null : server.getPlayerList().getPlayers().getFirst();
            if (player == null) {
                return;
            }
            anchorX = (int) Math.floor(player.getX());
            anchorZ = (int) Math.floor(player.getZ());
            anchorY = Math.max(64, (int) Math.floor(player.getY()));

            runCmd(server, "/gamemode spectator @a");
            runCmd(server, "/gamerule doDaylightCycle false");
            runCmd(server, "/gamerule doWeatherCycle false");
            runCmd(server, "/gamerule doMobSpawning false");
            runCmd(server, "/time set 12700");
            runCmd(server, "/weather clear 6000");

            // Clear gentle meadow platform and sculpt lake + mossy rock waterfall + diverse trees + cozy hearth
            int x = anchorX;
            int y = anchorY;
            int z = anchorZ;

            // Grass clearing
            runCmd(server, String.format("/fill %d %d %d %d %d %d minecraft:grass_block", x - 16, y - 1, z - 16, x + 16, y - 1, z + 16));
            runCmd(server, String.format("/fill %d %d %d %d %d %d minecraft:air", x - 16, y, z - 16, x + 16, y + 16, z + 16));

            // Cozy campsite hearth at center: Campfire, Soul Campfire, Lit Furnaces, Lanterns, oak logs
            runCmd(server, String.format("/fill %d %d %d %d %d %d minecraft:cobblestone", x - 2, y - 1, z - 2, x + 2, y - 1, z + 2));
            runCmd(server, String.format("/setblock %d %d %d minecraft:campfire[lit=true]", x, y, z));
            runCmd(server, String.format("/setblock %d %d %d minecraft:soul_campfire[lit=true]", x - 3, y, z + 2));
            runCmd(server, String.format("/setblock %d %d %d minecraft:blast_furnace[facing=west,lit=true]", x + 2, y, z - 1));
            runCmd(server, String.format("/setblock %d %d %d minecraft:furnace[facing=south,lit=true]", x + 1, y, z - 2));
            runCmd(server, String.format("/setblock %d %d %d minecraft:oak_fence", x - 2, y, z - 2));
            runCmd(server, String.format("/setblock %d %d %d minecraft:lantern", x - 2, y + 1, z - 2));
            runCmd(server, String.format("/setblock %d %d %d minecraft:oak_fence", x + 3, y, z + 1));
            runCmd(server, String.format("/setblock %d %d %d minecraft:soul_lantern", x + 3, y + 1, z + 1));

            // Lake + mossy cliff waterfall on (+X, +Z) side
            runCmd(server, String.format("/fill %d %d %d %d %d %d minecraft:water", x + 3, y - 2, z + 3, x + 13, y - 1, z + 13));
            runCmd(server, String.format("/fill %d %d %d %d %d %d minecraft:mossy_cobblestone", x + 5, y, z + 12, x + 10, y + 7, z + 14));
            runCmd(server, String.format("/fill %d %d %d %d %d %d minecraft:stone", x + 6, y + 1, z + 13, x + 9, y + 8, z + 14));
            runCmd(server, String.format("/setblock %d %d %d minecraft:water", x + 7, y + 7, z + 12));
            runCmd(server, String.format("/setblock %d %d %d minecraft:water", x + 8, y + 7, z + 12));

            // Natural Minecraft trees via /place feature framing the clearing cleanly without blocking camera angles
            runCmd(server, String.format("/place feature minecraft:oak %d %d %d", x - 5, y, z + 5));
            runCmd(server, String.format("/place feature minecraft:cherry %d %d %d", x + 5, y, z - 5));
            runCmd(server, String.format("/place feature minecraft:birch %d %d %d", x + 1, y, z + 8));
            runCmd(server, String.format("/place feature minecraft:oak %d %d %d", x - 1, y, z - 9));
            runCmd(server, String.format("/place feature minecraft:cherry %d %d %d", x + 10, y, z - 1));
            runCmd(server, String.format("/place feature minecraft:spruce %d %d %d", x + 11, y, z + 5));
            // Re-clear camera vantage lane around (-8, -8) so no tree trunk ever obstructs the shot
            runCmd(server, String.format("/fill %d %d %d %d %d %d minecraft:air", x - 11, y, z - 11, x - 5, y + 6, z - 4));
            // Clean stray fallen leaf items/litter if any
            runCmd(server, "/kill @e[type=minecraft:item]");
        });
    }

    private static void placeTree(IntegratedServer server, int x, int y, int z, String log, String leaves) {
        runCmd(server, String.format("/fill %d %d %d %d %d %d %s", x, y, z, x, y + 5, z, log));
        runCmd(server, String.format("/fill %d %d %d %d %d %d %s", x - 2, y + 4, z - 2, x + 2, y + 6, z + 2, leaves));
        runCmd(server, String.format("/fill %d %d %d %d %d %d %s", x - 1, y + 7, z - 1, x + 1, y + 7, z + 1, leaves));
    }

    private static void teleportPlayer(IntegratedServer server, double x, double y, double z, float yaw, float pitch) {
        server.execute(() -> runCmd(server, String.format(java.util.Locale.ROOT,
                "/tp @a %.3f %.3f %.3f %.2f %.2f", x, y, z, yaw, pitch)));
    }

    private static void runCmd(IntegratedServer server, String cmd) {
        try {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), cmd);
        } catch (Throwable ignored) {
        }
    }

    private static void setHudHidden(Minecraft mc, boolean hidden) {
        if (mc != null && mc.gui != null && mc.gui.hud != null && mc.gui.hud.isHidden() != hidden) {
            mc.gui.hud.toggle();
        }
    }

    private static void captureShot(Minecraft mc, String fileName) {
        try {
            File dir = mc.gameDirectory;
            Screenshot.grab(dir, fileName, mc.gameRenderer.mainRenderTarget(), 1, msg ->
                    EmberleafConstants.LOGGER.info("[Bench] Saved screenshot '{}': {}", fileName, msg.getString()));
        } catch (Throwable t) {
            EmberleafConstants.LOGGER.warn("[Bench] Failed screenshot '{}': {}", fileName, t.getMessage());
        }
    }

    private static void writeBenchmarkReport(Minecraft mc) {
        try {
            long elapsedNs = Math.max(1L, System.nanoTime() - measureStartNs);
            double elapsedSec = elapsedNs / 1_000_000_000.0;

            long[] sorted = Arrays.copyOf(frameTimesNs, frameCount);
            Arrays.sort(sorted);

            double avgFps = frameCount / elapsedSec;
            double medianMs = frameCount > 0 ? sorted[frameCount / 2] / 1_000_000.0 : 0.0;
            double p99Ms = frameCount > 0 ? sorted[Math.min(frameCount - 1, (int) (frameCount * 0.99))] / 1_000_000.0 : 0.0;
            double low1Fps = p99Ms > 0.001 ? 1000.0 / p99Ms : 0.0;

            long gcCountDelta = totalGcCount() - gcCountStart;
            long gcTimeDelta = totalGcTimeMs() - gcTimeStart;
            long allocDelta = Math.max(0L, totalThreadAllocatedBytes() - allocBytesStart);
            double allocMiBPerSec = (allocDelta / (1024.0 * 1024.0)) / elapsedSec;

            Map<String, Object> report = new LinkedHashMap<>();
            report.put("label", LABEL);
            report.put("preset", PRESET);
            report.put("frames", frameCount);
            report.put("durationSec", round2(elapsedSec));
            report.put("avgFps", round2(avgFps));
            report.put("low1Fps", round2(low1Fps));
            report.put("medianFrameMs", round2(medianMs));
            report.put("p99FrameMs", round2(p99Ms));
            report.put("allocMiBPerSec", round2(allocMiBPerSec));
            report.put("gcCount", gcCountDelta);
            report.put("gcTimeMs", gcTimeDelta);
            report.put("avgActiveParticles", tickSamples > 0 ? round2((double) activeParticleSum / tickSamples) : 0.0);
            report.put("maxActiveParticles", activeParticleMax);
            report.put("avgEmberleafCpuMs", tickSamples > 0 ? round2(cpuMsSum / tickSamples) : 0.0);
            report.put("minGovernorScale", round2(minGovScale));
            report.put("ferrumLoaded", EmberleafClient.isFerrumDetected());
            report.put("maxHeapMiB", Runtime.getRuntime().maxMemory() / (1024L * 1024L));

            Path reportsDir = mc.gameDirectory.toPath().resolve("reports");
            Files.createDirectories(reportsDir);
            Path out = reportsDir.resolve(LABEL + ".json");
            String json = GSON.toJson(report);
            Files.writeString(out, json + "\n", StandardCharsets.UTF_8);
            EmberleafConstants.LOGGER.info("[Bench] Report written to {}:\n{}", out.toAbsolutePath(), json);
        } catch (Throwable t) {
            EmberleafConstants.LOGGER.error("[Bench] Failed writing report: {}", t.getMessage());
        }
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static long totalGcCount() {
        long total = 0L;
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            long c = gc.getCollectionCount();
            if (c > 0L) {
                total += c;
            }
        }
        return total;
    }

    private static long totalGcTimeMs() {
        long total = 0L;
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            long t = gc.getCollectionTime();
            if (t > 0L) {
                total += t;
            }
        }
        return total;
    }

    private static long totalThreadAllocatedBytes() {
        try {
            com.sun.management.ThreadMXBean bean =
                    (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
            if (!bean.isThreadAllocatedMemorySupported()) {
                return 0L;
            }
            long[] ids = bean.getAllThreadIds();
            long[] bytes = bean.getThreadAllocatedBytes(ids);
            long sum = 0L;
            for (long b : bytes) {
                if (b > 0L) {
                    sum += b;
                }
            }
            return sum;
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static String envOr(String key, String fallback) {
        String v = System.getenv(key);
        return (v == null || v.isBlank()) ? fallback : v;
    }

    private static int envInt(String key, int fallback) {
        try {
            String v = System.getenv(key);
            return (v == null || v.isBlank()) ? fallback : Integer.parseInt(v.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
