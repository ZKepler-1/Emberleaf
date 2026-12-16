import java.security.MessageDigest
import java.util.zip.ZipFile

abstract class VerifyAndStageReleaseTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val fabricJar: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val neoforgeJar: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun verifyAndStage() {
        val fJar = fabricJar.get().asFile
        val nJar = neoforgeJar.get().asFile
        require(fJar.isFile) { "Missing Fabric JAR: ${fJar.absolutePath}" }
        require(nJar.isFile) { "Missing NeoForge JAR: ${nJar.absolutePath}" }

        auditJar(
            jar = fJar,
            loader = "Fabric",
            requiredEntries = listOf("fabric.mod.json", "emberleaf.mixins.json"),
            forbiddenPrefixes = listOf("META-INF/neoforge.mods.toml", "dev/emberleaf/neoforge/")
        )
        auditJar(
            jar = nJar,
            loader = "NeoForge",
            requiredEntries = listOf("META-INF/neoforge.mods.toml", "emberleaf.mixins.json"),
            forbiddenPrefixes = listOf("fabric.mod.json", "dev/emberleaf/fabric/")
        )

        val out = outputDir.get().asFile
        out.mkdirs()
        val staged = listOf(fJar, nJar).map { src ->
            val dst = out.resolve(src.name)
            src.copyTo(dst, overwrite = true)
            dst
        }.sortedBy { it.name }

        val checksums = buildString {
            for (file in staged) {
                append(sha256(file)).append("  ").append(file.name).append('\n')
            }
        }
        out.resolve("SHA256SUMS.txt").writeText(checksums, Charsets.UTF_8)
        logger.lifecycle("Verified & staged Pure-Java release JARs in ${out.absolutePath}:\n$checksums")
    }

    private fun auditJar(
        jar: java.io.File,
        loader: String,
        requiredEntries: List<String>,
        forbiddenPrefixes: List<String>
    ) {
        ZipFile(jar).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toSet()
            for (req in requiredEntries) {
                require(req in names) { "$loader JAR ${jar.name} is missing required entry: $req" }
            }
            for (entry in names) {
                val lower = entry.lowercase()
                require(
                    !lower.endsWith(".dll") &&
                        !lower.endsWith(".so") &&
                        !lower.endsWith(".dylib") &&
                        !lower.endsWith(".jnilib") &&
                        !lower.startsWith("natives/")
                ) {
                    "$loader JAR ${jar.name} must be 100% Pure Java (found native binary: $entry)"
                }
                for (bad in forbiddenPrefixes) {
                    require(!entry.startsWith(bad)) {
                        "$loader JAR ${jar.name} violates multi-loader isolation (found $entry)"
                    }
                }
            }
        }
    }

    private fun sha256(file: java.io.File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

val verifyReleaseJars = tasks.register<VerifyAndStageReleaseTask>("verifyReleaseJars") {
    group = "verification"
    description = "Audits Fabric & NeoForge JAR isolation, Pure-Java compliance, and writes dist/SHA256SUMS.txt."
    val fabricJarTask = project(":fabric").tasks.named<Jar>("jar")
    val neoforgeJarTask = project(":neoforge").tasks.named<Jar>("jar")
    dependsOn(fabricJarTask, neoforgeJarTask)
    fabricJar.set(fabricJarTask.flatMap { it.archiveFile })
    neoforgeJar.set(neoforgeJarTask.flatMap { it.archiveFile })
    outputDir.set(layout.projectDirectory.dir("dist"))
}
