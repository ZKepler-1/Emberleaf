package dev.emberleaf;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies strict multi-loader isolation and 100% Pure Java compliance across common, fabric, and neoforge.
 */
final class MultiLoaderIsolationTest {
    private static final Pattern COMMON_FORBIDDEN = Pattern.compile(
            "(?m)^\\s*import\\s+(static\\s+)?(net\\.fabricmc\\.|net\\.neoforged\\.|cpw\\.mods\\.|com\\.terraformersmc\\.)"
    );
    private static final Pattern FABRIC_FORBIDDEN = Pattern.compile(
            "(?m)^\\s*import\\s+(static\\s+)?(net\\.neoforged\\.|cpw\\.mods\\.)"
    );
    private static final Pattern NEOFORGE_FORBIDDEN = Pattern.compile(
            "(?m)^\\s*import\\s+(static\\s+)?(net\\.fabricmc\\.|com\\.terraformersmc\\.)"
    );

    @Test
    void commonHasZeroLoaderImports() throws IOException {
        Path root = projectRoot();
        List<String> violations = scanImports(root.resolve("common/src/main/java"), COMMON_FORBIDDEN);
        assertTrue(violations.isEmpty(), "Common module must not import Fabric/NeoForge APIs:\n" + String.join("\n", violations));
    }

    @Test
    void fabricHasZeroNeoForgeImports() throws IOException {
        Path root = projectRoot();
        List<String> violations = scanImports(root.resolve("fabric/src/main/java"), FABRIC_FORBIDDEN);
        assertTrue(violations.isEmpty(), "Fabric module must not import NeoForge APIs:\n" + String.join("\n", violations));
    }

    @Test
    void neoforgeHasZeroFabricImports() throws IOException {
        Path root = projectRoot();
        List<String> violations = scanImports(root.resolve("neoforge/src/main/java"), NEOFORGE_FORBIDDEN);
        assertTrue(violations.isEmpty(), "NeoForge module must not import Fabric APIs:\n" + String.join("\n", violations));
    }

    @Test
    void repositoryContainsZeroNativeBinaries() throws IOException {
        Path root = projectRoot();
        List<String> nativeFiles = new ArrayList<>();
        for (String module : List.of("common", "fabric", "neoforge")) {
            Path srcDir = root.resolve(module).resolve("src");
            if (!Files.isDirectory(srcDir)) {
                continue;
            }
            try (Stream<Path> walk = Files.walk(srcDir)) {
                walk.filter(Files::isRegularFile).forEach(file -> {
                    String lower = file.getFileName().toString().toLowerCase();
                    if (lower.endsWith(".dll") || lower.endsWith(".so") || lower.endsWith(".dylib") || lower.endsWith(".jnilib")) {
                        nativeFiles.add(root.relativize(file).toString());
                    }
                });
            }
        }
        assertTrue(nativeFiles.isEmpty(), "Emberleaf must be 100% Pure Java (found native binaries): " + nativeFiles);
    }

    private static Path projectRoot() {
        String prop = System.getProperty("emberleaf.projectRoot");
        if (prop != null && !prop.isBlank()) {
            return Path.of(prop);
        }
        Path cwd = Path.of("").toAbsolutePath();
        return Files.isDirectory(cwd.resolve("common")) ? cwd : cwd.getParent();
    }

    private static List<String> scanImports(Path dir, Pattern forbidden) throws IOException {
        List<String> violations = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            return violations;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            List<Path> javaFiles = walk.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .toList();
            for (Path file : javaFiles) {
                String content = Files.readString(file, StandardCharsets.UTF_8);
                if (forbidden.matcher(content).find()) {
                    violations.add(file.toString());
                }
            }
        }
        return violations;
    }
}
