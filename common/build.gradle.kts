plugins {
    id("java-library")
    id("net.neoforged.moddev") version "2.0.150"
}

val modVersion = rootProject.providers.gradleProperty("mod_version").get()
val mcVersion = rootProject.providers.gradleProperty("minecraft_version").get()
val archiveBase = rootProject.providers.gradleProperty("archives_base_name").get()

version = "$modVersion+mc$mcVersion-common"
group = rootProject.providers.gradleProperty("maven_group").get()

base {
    archivesName.set(archiveBase)
}

repositories {
    maven("https://maven.neoforged.net/releases/") {
        name = "NeoForged"
    }
    maven("https://maven.fabricmc.net/") {
        name = "Fabric"
    }
    maven("https://maven-central.storage-download.googleapis.com/maven2/") {
        name = "GoogleMavenCentralMirror"
    }
    mavenCentral()
}

neoForge {
    neoFormVersion = rootProject.providers.gradleProperty("neoform_version").get()
    addModdingDependenciesTo(sourceSets.test.get())
}

dependencies {
    // Only Mixin annotations for compile-time validation; strictly zero Fabric/NeoForge APIs on classpath.
    compileOnly("net.fabricmc:sponge-mixin:${rootProject.providers.gradleProperty("sponge_mixin_version").get()}") {
        isTransitive = false
    }

    testImplementation("org.junit.jupiter:junit-jupiter:${rootProject.providers.gradleProperty("junit_version").get()}")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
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

tasks.test {
    useJUnitPlatform()
    systemProperty("emberleaf.projectRoot", rootProject.projectDir.absolutePath)
    testLogging {
        showStandardStreams = true
        events("passed", "failed", "skipped")
    }
}
