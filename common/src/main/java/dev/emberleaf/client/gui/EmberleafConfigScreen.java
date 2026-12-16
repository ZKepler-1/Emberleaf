package dev.emberleaf.client.gui;

import dev.emberleaf.client.EmberleafClient;
import dev.emberleaf.client.compat.SynergyDetector;
import dev.emberleaf.client.config.EmberleafConfig;
import dev.emberleaf.client.config.EmberleafPreset;
import dev.emberleaf.client.engine.EmberleafParticleEngine;
import dev.emberleaf.client.engine.FrameBudgetGovernor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Native zero-dependency Emberleaf configuration screen (/emberleaf config, Mod Menu, NeoForge Mods -> Config).
 * Features one-click presets, live module toggles, Ferrum Hypernova synergy badge, and non-intrusive overlap notice.
 */
public final class EmberleafConfigScreen extends Screen {
    private final Screen parent;
    private final List<String> overlappingMods;

    public EmberleafConfigScreen(Screen parent) {
        super(Component.translatable("emberleaf.config.title"));
        this.parent = parent;
        this.overlappingMods = SynergyDetector.detectOverlappingVisualMods();
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();

        EmberleafConfig cfg = EmberleafClient.config();
        EmberleafPreset activePreset = cfg.currentPreset();
        int cx = this.width / 2;

        boolean showFerrumBadge = SynergyDetector.isFerrumLoaded();
        boolean showOverlapBanner = !this.overlappingMods.isEmpty() && !cfg.dismissedOverlapNotice;

        int y = 30;
        if (showFerrumBadge) {
            y += 22;
        }
        if (showOverlapBanner) {
            // Optional one-click action inside overlap banner
            int bannerRight = cx + 178;
            if (SynergyDetector.isFallingLeavesModLoaded() && cfg.fallingLeavesEnabled) {
                addRenderableWidget(Button.builder(
                        Component.translatable("emberleaf.config.overlap.disable_leaves"),
                        btn -> {
                            cfg.fallingLeavesEnabled = false;
                            EmberleafClient.saveConfig();
                            rebuildWidgets();
                        }
                ).bounds(bannerRight - 146, y + 3, 102, 16).build());
            }
            addRenderableWidget(Button.builder(
                    Component.translatable("emberleaf.config.overlap.dismiss"),
                    btn -> {
                        cfg.dismissedOverlapNotice = true;
                        EmberleafClient.saveConfig();
                        rebuildWidgets();
                    }
            ).bounds(bannerRight - 42, y + 3, 40, 16).build());
            y += 26;
        }

        // Row 1: 4 One-Click Presets
        int presetW = 86;
        int presetGap = 4;
        int totalPresetW = presetW * 4 + presetGap * 3;
        int px = cx - totalPresetW / 2;
        int presetY = y + 12;

        EmberleafPreset[] presets = EmberleafPreset.values();
        for (int i = 0; i < presets.length; i++) {
            EmberleafPreset p = presets[i];
            boolean selected = (p == activePreset);
            Component label = Component.translatable(p.translationKey())
                    .withStyle(selected ? ChatFormatting.GOLD : ChatFormatting.WHITE);
            if (selected) {
                label = Component.literal("★ ").withStyle(ChatFormatting.GOLD).append(label);
            }
            addRenderableWidget(Button.builder(label, btn -> {
                EmberleafClient.applyPresetAndSave(p);
                rebuildWidgets();
            }).bounds(px + i * (presetW + presetGap), presetY, presetW, 20).build());
        }

        // Row 2-5: 8 Live Module & Governor Toggles (2-column grid)
        int colW = 174;
        int colGap = 10;
        int leftX = cx - colW - colGap / 2;
        int rightX = cx + colGap / 2;
        int gridY = presetY + 34;
        int rowStep = 24;

        addToggle(leftX, gridY, colW, "emberleaf.option.falling_leaves", cfg.fallingLeavesEnabled, v -> cfg.fallingLeavesEnabled = v);
        addToggle(rightX, gridY, colW, "emberleaf.option.hearth_embers", cfg.hearthEmbersEnabled, v -> cfg.hearthEmbersEnabled = v);

        addToggle(leftX, gridY + rowStep, colW, "emberleaf.option.fireflies", cfg.firefliesEnabled, v -> cfg.firefliesEnabled = v);
        addToggle(rightX, gridY + rowStep, colW, "emberleaf.option.cave_motes", cfg.caveMotesEnabled, v -> cfg.caveMotesEnabled = v);

        addToggle(leftX, gridY + rowStep * 2, colW, "emberleaf.option.rain_ripples", cfg.rainRipplesEnabled, v -> cfg.rainRipplesEnabled = v);
        addToggle(rightX, gridY + rowStep * 2, colW, "emberleaf.option.waterfall_mist", cfg.waterfallMistEnabled, v -> cfg.waterfallMistEnabled = v);

        addToggle(leftX, gridY + rowStep * 3, colW, "emberleaf.option.snow_drift", cfg.snowDriftEnabled, v -> cfg.snowDriftEnabled = v);
        addToggle(rightX, gridY + rowStep * 3, colW, "emberleaf.option.auto_governor", cfg.autoGovernorEnabled, v -> cfg.autoGovernorEnabled = v);

        // Footer actions: Before/After Compare + Reset + Done
        int footerY = Math.min(this.height - 28, gridY + rowStep * 4 + 18);
        boolean compareOff = EmberleafClient.isCompareVanillaMode();
        Component compareLabel = Component.translatable(
                compareOff ? "emberleaf.config.compare_vanilla" : "emberleaf.config.compare_emberleaf"
        ).withStyle(compareOff ? ChatFormatting.YELLOW : ChatFormatting.GREEN);

        addRenderableWidget(Button.builder(compareLabel, btn -> {
            EmberleafClient.toggleCompareWithFeedback();
            rebuildWidgets();
        }).bounds(cx - 179, footerY, 150, 20).build());

        addRenderableWidget(Button.builder(
                Component.translatable("emberleaf.config.reset"),
                btn -> {
                    EmberleafClient.applyPresetAndSave(EmberleafPreset.SUBTLE_VANILLA);
                    EmberleafClient.setCompareVanillaMode(false);
                    rebuildWidgets();
                }
        ).bounds(cx - 24, footerY, 96, 20).build());

        addRenderableWidget(Button.builder(
                CommonComponents.GUI_DONE,
                btn -> onClose()
        ).bounds(cx + 77, footerY, 102, 20).build());
    }

    private void addToggle(int x, int y, int width, String key, boolean current, java.util.function.Consumer<Boolean> setter) {
        Component stateText = Component.translatable(current ? "emberleaf.state.on" : "emberleaf.state.off")
                .withStyle(current ? ChatFormatting.GREEN : ChatFormatting.RED);
        Component full = Component.translatable(key).append(Component.literal(": ")).append(stateText);
        addRenderableWidget(Button.builder(full, btn -> {
            setter.accept(!current);
            EmberleafConfig cfg = EmberleafClient.config();
            if (!cfg.masterEnabled && !current) {
                cfg.masterEnabled = true;
                if (cfg.maxParticles <= 0) {
                    cfg.maxParticles = EmberleafPreset.SUBTLE_VANILLA.maxParticles;
                    cfg.scanSamplesPerTick = EmberleafPreset.SUBTLE_VANILLA.scanSamplesPerTick;
                    cfg.densityMultiplier = EmberleafPreset.SUBTLE_VANILLA.densityMultiplier;
                    cfg.windStrength = EmberleafPreset.SUBTLE_VANILLA.windStrength;
                }
            }
            EmberleafClient.saveConfig();
            rebuildWidgets();
        }).bounds(x, y, width, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int cx = this.width / 2;
        EmberleafConfig cfg = EmberleafClient.config();

        // Title + subtitle
        graphics.centeredText(this.font, this.title, cx, 10, 0xFFFFE6A8);
        graphics.centeredText(
                this.font,
                Component.translatable("emberleaf.config.subtitle"),
                cx, 20, 0xFFB8C4BE
        );

        int y = 30;

        // Green Ferrum Hypernova Synergy Badge
        if (SynergyDetector.isFerrumLoaded()) {
            int bx0 = cx - 180;
            int bx1 = cx + 180;
            graphics.fill(bx0, y, bx1, y + 18, 0xCC123322);
            graphics.fill(bx0, y, bx1, y + 1, 0xFF39C46B);
            graphics.fill(bx0, y + 17, bx1, y + 18, 0xFF39C46B);
            graphics.centeredText(
                    this.font,
                    Component.translatable("emberleaf.config.synergy.ferrum"),
                    cx, y + 5, 0xFF7CF2A5
            );
            y += 22;
        }

        // Non-intrusive Amber Overlap Notice (never spams chat)
        if (!this.overlappingMods.isEmpty() && !cfg.dismissedOverlapNotice) {
            int bx0 = cx - 180;
            int bx1 = cx + 180;
            graphics.fill(bx0, y, bx1, y + 22, 0xCC332610);
            graphics.fill(bx0, y, bx1, y + 1, 0xFFE6A23C);
            graphics.fill(bx0, y + 21, bx1, y + 22, 0xFFE6A23C);
            String mods = String.join(", ", this.overlappingMods);
            graphics.text(
                    this.font,
                    Component.translatable("emberleaf.config.overlap.notice", mods),
                    bx0 + 6, y + 7, 0xFFFFD88A
            );
            y += 26;
        }

        // Section labels
        graphics.text(this.font, Component.translatable("emberleaf.config.section.presets"), cx - 178, y + 1, 0xFFDCE6E0);
        graphics.text(this.font, Component.translatable("emberleaf.config.section.modules"), cx - 178, y + 36, 0xFFDCE6E0);

        // Live zero-allocation telemetry bar above footer
        EmberleafParticleEngine eng = EmberleafClient.engine();
        FrameBudgetGovernor gov = EmberleafClient.governor();
        int active = eng != null ? eng.activeCount() : 0;
        int effCap = eng != null ? eng.effectiveCapacity() : cfg.maxParticles;
        int govPct = gov != null ? Math.round(gov.spawnScale() * 100.0f) : 100;
        String cpuMs = String.format(java.util.Locale.ROOT, "%.2f", gov != null ? gov.ownCpuMs() : 0.0);
        int teleY = Math.min(this.height - 42, y + 150);
        graphics.centeredText(
                this.font,
                Component.translatable("emberleaf.config.telemetry", active, effCap, cpuMs, govPct),
                cx, teleY, 0xFF9EB5AA
        );
    }

    @Override
    public void onClose() {
        EmberleafClient.saveConfig();
        if (this.minecraft != null && this.minecraft.gui != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}
