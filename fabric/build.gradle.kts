plugins {
    id("net.fabricmc.fabric-loom") version "1.19.7"
}

val modVersion = rootProject.providers.gradleProperty("mod_version").get()
val mcVersion = rootProject.providers.gradleProperty("minecraft_version").get()
val archiveBase = rootProject.providers.gradleProperty("archives_base_name").get()

version = "$modVersion+mc$mcVersion-fabric"
group = rootProject.providers.gradleProperty("maven_group").get()

base {
    archivesName.set(archiveBase)
}

repositories {
    maven("https://maven-central.storage-download.googleapis.com/maven2/") {
        name = "GoogleMavenCentralMirror"
    }
    mavenCentral()
    maven("https://maven.terraformersmc.com/releases/") {
        name = "TerraformersMC"
    }
}

loom {
    mods {
        create("emberleaf") {
            sourceSet(sourceSets.main.get())
        }
    }

    runs {
        named("client") {
            val extraJvm = System.getenv("EMBERLEAF_JVM_ARGS")
            if (!extraJvm.isNullOrBlank()) {
                vmArgs(*extraJvm.split(" ").filter { it.isNotBlank() }.toTypedArray())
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

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")
    implementation("net.fabricmc:fabric-loader:${rootProject.providers.gradleProperty("loader_version").get()}")
    implementation("net.fabricmc.fabric-api:fabric-api:${rootProject.providers.gradleProperty("fabric_api_version").get()}")
    compileOnly("com.terraformersmc:modmenu:${rootProject.providers.gradleProperty("modmenu_version").get()}") {
        isTransitive = false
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

tasks.processResources {
    val props = mapOf(
        "version" to modVersion,
        "mc_version" to mcVersion
    )
    inputs.properties(props)
    filesMatching("fabric.mod.json") {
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
