import java.util.Properties
import org.gradle.jvm.tasks.Jar
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("net.fabricmc.fabric-loom")
    kotlin("jvm")
}

val mcVersion = findProperty("minecraft_version")?.toString() ?: sc.current.version
val modVersion = providers.gradleProperty("mod_version").orElse(
    providers.fileContents(rootProject.layout.projectDirectory.file("../../gradle.properties")).asText.map {
        Properties().apply { load(it.reader()) }.getProperty("mod_version")
    }
).get()
val archivesBaseName = providers.gradleProperty("archives_base_name").get()
val usesSharedSources = sc.current.isActive

sourceSets.named("main") {
    java.srcDir(rootProject.file("../../src/main/java/com/customcosmetics/features/gameplay/dungeonapi"))
    java.source(objects.sourceDirectorySet("hostHudViewport", "Host HUD viewport math").apply {
        srcDir(rootProject.file("../../src/main/java/com/customcosmetics/features/hud"))
        include("HudViewport.java")
    })
    val unrelatedMixins = listOf(
        "ChatComponentMixin", "ChatScreenMixin", "GuiGraphicsMixin", "HudMixin",
        "PreparedTextBuilderMixin"
    )
    java.exclude(unrelatedMixins.map { "com/customcosmetics/dungeon/mixins/$it.java" })
    if (sc.current.parsed < "26.2") {
        java.exclude(listOf("OverlaySubmitNodeCollectionMixin").map { "com/customcosmetics/dungeon/mixins/$it.java" })
    }
    java.exclude(
        when {
            sc.current.parsed < "26.3" -> listOf(
                "com/customcosmetics/dungeon/mixins/FirstPersonHandsAndItemsMixin.java",
                "com/customcosmetics/dungeon/mixins/ItemInHandRendererMixin.java",
                "com/customcosmetics/dungeon/mixins/OverlayLevelRendererMixin.java",
                "com/customcosmetics/dungeon/mixins/OverlayQuadSortingMixin.java",
                "com/customcosmetics/dungeon/mixins/LevelExtractorMixin.java",
            )
            else -> listOf("com/customcosmetics/dungeon/mixins/LegacyItemInHandRendererMixin.java")
        }
    )
}

version = "$modVersion+$mcVersion"

base {
    archivesName.set(archivesBaseName)
}

repositories {
    mavenCentral()
    maven("https://pkgs.dev.azure.com/djtheredstoner/DevAuth/_packaging/public/maven/v1") {
        content {
            includeGroup("me.djtheredstoner")
        }
    }
    maven("https://maven.terraformersmc.com/") {
        content {
            includeGroup("com.terraformersmc")
        }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")

    implementation("net.fabricmc:fabric-loader:${property("loader_version")}")
    implementation("net.fabricmc:fabric-language-kotlin:${property("fabric_kotlin_version")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")
    findProperty("mixinextras_version")?.let {
        runtimeOnly("io.github.llamalad7:mixinextras-fabric:$it")
    }
    compileOnly("com.terraformersmc:modmenu:${property("modmenu_version")}")

    testImplementation(platform("org.junit:junit-bom:${property("junit_version")}"))
    testImplementation(kotlin("test-junit5"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")


}

loom {
    runs {
        named("client") {
            generateRunConfig.set(true)
            runDirectory.set(layout.projectDirectory.dir(providers.gradleProperty("run_directory").orElse("run").get()))
            jvmArguments.addAll(
                "-Dmixin.debug.export=true",
                "-XX:+AllowEnhancedClassRedefinition",
                "-XX:+IgnoreUnrecognizedVMOptions",
            )
        }

        named("server") {
            generateRunConfig.set(false)
        }
    }

    accessWidenerPath.set(rootProject.file("src/main/resources/csb-dungeon.accesswidener"))
}

tasks {
    named<Jar>("jar") {
        exclude("com/customcosmetics/features/gameplay/dungeonapi/**", "com/customcosmetics/features/hud/HudViewport.class")
    }
    test {
        useJUnitPlatform()
    }

    register<Sync>("collectJar") {
        group = "build"
        description = "Collects this Minecraft version's JAR in the root build/libs directory."
        outputs.upToDateWhen { false }
        from(named<Jar>("jar").flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.dir("libs/${sc.current.project}"))
    }

    processResources {
        val properties = listOf(
            "mod_id",
            "mod_name",
            "loader_version",
            "fabric_api_version",
            "minecraft_dependency",
            "fabric_kotlin_version",
        ).associateWith { project.property(it).toString() } + ("mod_version" to modVersion)

        inputs.properties(properties)

        filesMatching("fabric.mod.json") {
            expand(properties)
        }

    }

    withType<KotlinCompile>().configureEach {
        // Kotlin's incremental cache stores source paths. Switching Stonecutter's
        // source directory must invalidate it even when relative paths are equal.
        inputs.property("stonecutterUsesSharedSources", usesSharedSources)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_25)
            freeCompilerArgs.add("-Xlambdas=class")
        }
    }

    withType<JavaCompile>().configureEach {
        options.release.set(25)
        options.encoding = "UTF-8"
        options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:unchecked"))
    }

    named<Jar>("jar") {
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
        from(rootProject.file("LICENSE")) {
            rename("LICENSE", "LICENSE_$archivesBaseName")
        }
    }
}

kotlin {
    jvmToolchain(25)
}
