plugins {
    id("java-library")
    id("net.neoforged.moddev") version "2.0.150"
}

val modVersion = rootProject.providers.gradleProperty("mod_version").get()
val mcVersion = rootProject.providers.gradleProperty("minecraft_version").get()
val archiveBase = rootProject.providers.gradleProperty("archives_base_name").get()

version = "$modVersion+mc$mcVersion-neoforge"
group = rootProject.providers.gradleProperty("maven_group").get()

base {
    archivesName.set(archiveBase)
}

repositories {
    maven("https://maven.neoforged.net/releases/") {
        name = "NeoForged"
    }
    maven("https://maven-central.storage-download.googleapis.com/maven2/") {
        name = "GoogleMavenCentralMirror"
    }
    mavenCentral()
}

neoForge {
    version = rootProject.providers.gradleProperty("neoforge_version").get()

    mods {
        create("emberleaf") {
            sourceSet(sourceSets.main.get())
        }
    }

    runs {
        create("client") {
            client()
            gameDirectory.set(file("run-client"))
            val extraJvm = System.getenv("EMBERLEAF_JVM_ARGS")
            if (!extraJvm.isNullOrBlank()) {
                jvmArguments.addAll(extraJvm.split(" ").filter { it.isNotBlank() })
            }
        }
    }
}

sourceSets {
    named("main") {
        java.srcDir(rootProject.file("common/src/main/java"))
        resources.srcDir(rootProject.file("common/src/main/resources"))
    }
}

java {
    withSourcesJar()
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(25)
    options.encoding = "UTF-8"
}

tasks.withType<net.neoforged.nfrtgradle.NeoFormRuntimeTask>().configureEach {
    javaExecutable.set(
        javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(25)) }
            .map { it.executablePath.asFile.absolutePath }
    )
}

tasks.processResources {
    val props = mapOf(
        "version" to modVersion,
        "mc_version" to mcVersion
    )
    inputs.properties(props)
    exclude("fabric.mod.json")
    filesMatching("META-INF/neoforge.mods.toml") {
        expand(props)
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

tasks.jar {
    val renamedLicense = "LICENSE_$archiveBase"
    from(rootProject.file("LICENSE")) {
        rename("LICENSE", renamedLicense)
    }
}
