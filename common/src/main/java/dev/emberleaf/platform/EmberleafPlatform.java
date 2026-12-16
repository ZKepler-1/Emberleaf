package dev.emberleaf.platform;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Loader-agnostic platform abstraction implemented by the Fabric and NeoForge entrypoints.
 */
public interface EmberleafPlatform {
    String loaderName();

    boolean isModLoaded(String modId);

    Path configDir();

    boolean isDevelopmentEnvironment();

    final class Holder {
        private static volatile EmberleafPlatform instance = new FallbackPlatform();

        private Holder() {
        }

        public static void register(EmberleafPlatform platform) {
            instance = Objects.requireNonNull(platform, "platform");
        }

        public static EmberleafPlatform get() {
            return instance;
        }
    }

    static EmberleafPlatform get() {
        return Holder.get();
    }

    static void register(EmberleafPlatform platform) {
        Holder.register(platform);
    }

    final class FallbackPlatform implements EmberleafPlatform {
        @Override
        public String loaderName() {
            return "test";
        }

        @Override
        public boolean isModLoaded(String modId) {
            return false;
        }

        @Override
        public Path configDir() {
            return Path.of("config");
        }

        @Override
        public boolean isDevelopmentEnvironment() {
            return true;
        }
    }
}
