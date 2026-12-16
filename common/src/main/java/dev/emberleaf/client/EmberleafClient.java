package dev.emberleaf.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.emberleaf.EmberleafConstants;
import dev.emberleaf.client.compat.SynergyDetector;
import dev.emberleaf.client.config.EmberleafConfig;
import dev.emberleaf.client.config.EmberleafPreset;
import dev.emberleaf.client.engine.EmberleafParticleEngine;
import dev.emberleaf.client.engine.FrameBudgetGovernor;
import dev.emberleaf.client.gui.EmberleafConfigScreen;
import dev.emberleaf.client.modules.AmbientScanner;
import dev.emberleaf.client.render.EmberleafQuadRenderState;
import dev.emberleaf.client.render.EmberleafSpriteRegistry;
import dev.emberleaf.platform.EmberleafPlatform;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Locale;

/**
 * Central client-side runtime coordinator for Emberleaf (100% loader-agnostic).
 */
public final class EmberleafClient {
    public static final Identifier KEY_CATEGORY_ID =
            Identifier.fromNamespaceAndPath(EmberleafConstants.MOD_ID, "main");

    private static volatile boolean initialized;
    private static volatile boolean compareVanillaMode;
    private static volatile boolean ferrumDetected;
    private static volatile boolean openConfigPending;

    private static EmberleafConfig config;
    private static EmberleafParticleEngine engine;
    private static EmberleafQuadRenderState quadRenderState;
    private static AmbientScanner scanner;
    private static FrameBudgetGovernor governor;

    private static KeyMapping compareKeyMapping;
    private static KeyMapping configKeyMapping;

    private static long pendingTickWorkNs;

    private EmberleafClient() {
    }

    public static void initialize(EmberleafPlatform platform) {
        EmberleafPlatform.register(platform);
        if (initialized) {
            return;
        }
        initialized = true;
        ferrumDetected = platform.isModLoaded("ferrum");
        config = EmberleafConfig.loadOrCreate(platform.configDir());
        engine = new EmberleafParticleEngine(EmberleafParticleEngine.DEFAULT_CAPACITY);
        quadRenderState = new EmberleafQuadRenderState(EmberleafParticleEngine.DEFAULT_CAPACITY);
        scanner = new AmbientScanner();
        governor = new FrameBudgetGovernor();
        applyConfigToEngine();

        List<String> overlaps = SynergyDetector.detectOverlappingVisualMods();
        EmberleafConstants.LOGGER.info(
                "Initialized {} v{} on {} (Pure Java 25, preset={}, capacity={}, sodium={}, iris={}, ferrum={}, overlaps={}).",
                EmberleafConstants.MOD_NAME,
                EmberleafConstants.MOD_VERSION,
                platform.loaderName(),
                config.preset,
                engine.capacity(),
                platform.isModLoaded("sodium"),
                platform.isModLoaded("iris"),
                ferrumDetected,
                overlaps.isEmpty() ? "none" : String.join(",", overlaps)
        );
    }

    public static List<KeyMapping> createKeyMappings(KeyMapping.Category category) {
        // Unbound by default for zero keybind conflict with Vanilla, mods, or recording software
        compareKeyMapping = new KeyMapping(
                "key.emberleaf.compare",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                category
        );
        configKeyMapping = new KeyMapping(
                "key.emberleaf.config",
                InputConstants.Type.KEYBOARD,
                InputConstants.UNKNOWN.getValue(),
                category
        );
        return List.of(compareKeyMapping, configKeyMapping);
    }

    public static Screen createConfigScreen(Screen parent) {
        return new EmberleafConfigScreen(parent);
    }

    public static void scheduleOpenConfigScreen() {
        openConfigPending = true;
    }

    public static void onClientTick(Minecraft mc) {
        if (!initialized || mc == null) {
            return;
        }
        if (openConfigPending) {
            openConfigPending = false;
            mc.gui.setScreen(createConfigScreen(mc.gui.screen()));
        }
        if (compareKeyMapping != null) {
            while (compareKeyMapping.consumeClick()) {
                toggleCompareWithFeedback();
            }
        }
        if (configKeyMapping != null) {
            while (configKeyMapping.consumeClick()) {
                mc.gui.setScreen(createConfigScreen(mc.gui.screen()));
            }
        }
        if (EmberleafBenchmarkHarness.ACTIVE) {
            EmberleafBenchmarkHarness.onClientTick(mc);
        }
    }

    public static boolean isInitialized() {
        return initialized;
    }

    public static boolean isFerrumDetected() {
        return ferrumDetected;
    }

    public static EmberleafConfig config() {
        if (config == null) {
            config = new EmberleafConfig();
        }
        return config;
    }

    public static EmberleafParticleEngine engine() {
        return engine;
    }

    public static FrameBudgetGovernor governor() {
        return governor;
    }

    public static boolean isCompareVanillaMode() {
        return compareVanillaMode;
    }

    public static boolean setCompareVanillaMode(boolean vanillaOnly) {
        compareVanillaMode = vanillaOnly;
        return compareVanillaMode;
    }

    public static Component toggleCompareWithFeedback() {
        return setCompareWithFeedback(!compareVanillaMode);
    }

    public static Component setCompareWithFeedback(boolean vanillaOnly) {
        compareVanillaMode = vanillaOnly;
        Component msg = Component.translatable(vanillaOnly ? "emberleaf.compare.off" : "emberleaf.compare.on")
                .withStyle(vanillaOnly ? ChatFormatting.YELLOW : ChatFormatting.GREEN);
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.gui != null && mc.gui.hud != null && config().compareToastEnabled) {
            mc.gui.hud.setOverlayMessage(msg, false);
        }
        return msg;
    }

    public static Component applyPresetWithFeedback(EmberleafPreset preset) {
        applyPresetAndSave(preset);
        compareVanillaMode = false;
        return Component.translatable("emberleaf.command.preset_applied", Component.translatable(preset.translationKey()))
                .withStyle(ChatFormatting.GOLD);
    }

    public static Component resetWithFeedback() {
        applyPresetAndSave(EmberleafPreset.SUBTLE_VANILLA);
        compareVanillaMode = false;
        return Component.translatable("emberleaf.command.reset").withStyle(ChatFormatting.GREEN);
    }

    public static Component formatStatus() {
        EmberleafConfig cfg = config();
        int active = engine != null ? engine.activeCount() : 0;
        int effCap = engine != null ? engine.effectiveCapacity() : cfg.maxParticles;
        int govPct = governor != null ? Math.round(governor.spawnScale() * 100.0f) : 100;
        String cpuMs = String.format(Locale.ROOT, "%.2f", governor != null ? governor.ownCpuMs() : 0.0);
        Component presetLabel = Component.translatable(cfg.currentPreset().translationKey());
        Component compareLabel = Component.translatable(compareVanillaMode ? "emberleaf.state.off" : "emberleaf.state.on");
        Component ferrumLabel = Component.translatable(ferrumDetected ? "emberleaf.state.on" : "emberleaf.state.off");
        return Component.translatable(
                "emberleaf.command.status",
                presetLabel, active, effCap, cpuMs, govPct, compareLabel, ferrumLabel
        ).withStyle(ChatFormatting.AQUA);
    }

    public static void applyPresetAndSave(EmberleafPreset preset) {
        EmberleafConfig cfg = config();
        cfg.applyPreset(preset);
        applyConfigToEngine();
        cfg.save(EmberleafPlatform.get().configDir());
    }

    public static void saveConfig() {
        EmberleafConfig cfg = config();
        applyConfigToEngine();
        cfg.save(EmberleafPlatform.get().configDir());
    }

    public static void applyConfigToEngine() {
        if (engine == null || config == null) {
            return;
        }
        if (!config.masterEnabled || config.maxParticles <= 0) {
            engine.setEffectiveCapacity(0);
            engine.clear();
            if (quadRenderState != null) {
                quadRenderState.clear();
            }
            return;
        }
        int cap = governor != null && config.autoGovernorEnabled
                ? governor.effectiveCap(config.maxParticles)
                : config.maxParticles;
        engine.setEffectiveCapacity(cap);
    }

    public static void onParticleTick(ClientLevel level) {
        if (!initialized || level == null || !config.masterEnabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.isPaused() || mc.player == null) {
            return;
        }

        long startNs = System.nanoTime();
        float spawnScale = config.autoGovernorEnabled ? governor.spawnScale() : 1.0f;
        float effRange = config.autoGovernorEnabled ? governor.effectiveRange(config.maxDistance) : config.maxDistance;
        int effCap = config.autoGovernorEnabled ? governor.effectiveCap(config.maxParticles) : config.maxParticles;
        engine.setEffectiveCapacity(effCap);

        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();

        engine.tick(level, px, py, pz, config.windStrength);
        scanner.scanAndSpawn(level, engine, config, px, py, pz, spawnScale, effRange);
        pendingTickWorkNs += (System.nanoTime() - startNs);
    }

    public static void onParticleExtract(
            ParticlesRenderState renderState,
            Frustum frustum,
            Camera camera,
            float partialTick
    ) {
        if (!initialized || !config.masterEnabled) {
            if (EmberleafBenchmarkHarness.ACTIVE) {
                EmberleafBenchmarkHarness.onFrameRendered();
            }
            return;
        }
        long nowNs = System.nanoTime();
        long extractWorkNs = 0L;

        if (!compareVanillaMode && engine.activeCount() > 0) {
            EmberleafSpriteRegistry.ensureLoaded();
            float effRange = config.autoGovernorEnabled
                    ? governor.effectiveRange(config.maxDistance)
                    : config.maxDistance;
            engine.extract(quadRenderState, frustum, camera, partialTick, effRange);
            if (!quadRenderState.isEmpty()) {
                renderState.add(quadRenderState);
            }
            extractWorkNs = System.nanoTime() - nowNs;
        }

        long totalWorkNs = extractWorkNs + pendingTickWorkNs;
        pendingTickWorkNs = 0L;

        Minecraft mc = Minecraft.getInstance();
        int fpsLimit = (mc != null && mc.options != null) ? mc.options.framerateLimit().get() : 60;
        governor.recordFrame(nowNs, totalWorkNs, fpsLimit, config.autoGovernorEnabled, ferrumDetected);
        if (EmberleafBenchmarkHarness.ACTIVE) {
            EmberleafBenchmarkHarness.onFrameRendered();
        }
    }

    public static void onClearParticles() {
        if (engine != null) {
            engine.clear();
        }
        if (quadRenderState != null) {
            quadRenderState.clear();
        }
        if (governor != null) {
            governor.reset();
        }
    }

    public static void onLevelChanged(ClientLevel newLevel) {
        onClearParticles();
    }

    public static void onClientDisconnect() {
        compareVanillaMode = false;
        onClearParticles();
    }
}
