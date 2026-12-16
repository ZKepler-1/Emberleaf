package dev.emberleaf.client.compat;

import dev.emberleaf.platform.EmberleafPlatform;

import java.util.ArrayList;
import java.util.List;

/**
 * Clean, non-intrusive detection of ecosystem companions (Ferrum Hypernova, Sodium, Iris)
 * and potentially overlapping ambient-particle mods (Falling Leaves, Particular, Visuality, etc.).
 */
public final class SynergyDetector {
    private static final String[][] OVERLAP_MODS = {
            {"fallingleaves", "Falling Leaves"},
            {"particular", "Particular"},
            {"visuality", "Visuality"},
            {"subtle_effects", "Subtle Effects"},
            {"effective", "Effective"}
    };

    private SynergyDetector() {
    }

    public static boolean isFerrumLoaded() {
        return EmberleafPlatform.get().isModLoaded("ferrum");
    }

    public static boolean isSodiumLoaded() {
        return EmberleafPlatform.get().isModLoaded("sodium");
    }

    public static boolean isIrisLoaded() {
        return EmberleafPlatform.get().isModLoaded("iris");
    }

    public static boolean isFallingLeavesModLoaded() {
        return EmberleafPlatform.get().isModLoaded("fallingleaves");
    }

    public static List<String> detectOverlappingVisualMods() {
        EmberleafPlatform platform = EmberleafPlatform.get();
        List<String> found = new ArrayList<>();
        for (String[] entry : OVERLAP_MODS) {
            if (platform.isModLoaded(entry[0])) {
                found.add(entry[1]);
            }
        }
        return found;
    }
}
