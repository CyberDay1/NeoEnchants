import groovy.json.JsonOutput
import groovy.json.JsonSlurper

plugins {
    java
    id("net.neoforged.moddev")
}

val modId = property("mod_id") as String
val testModId = "${modId}_test"
val modVersion = property("mod_version") as String
val mcVersion = property("mc_version") as String
val javaVersion = (property("java_version") as String).toInt()

val expandProps = mapOf(
    "mod_id" to modId,
    "mod_version" to modVersion,
    "mod_name" to property("mod_name"),
    "mod_author" to property("mod_author"),
    "license" to property("license"),
    "mod_description" to property("mod_description"),
    "loader_version_range" to property("loader_version_range"),
    "neo_version_range" to property("neo_version_range"),
    "mc_version_range" to property("mc_version_range"),
)

group = property("group") as String
version = "$modVersion+$mcVersion"
base.archivesName.set("$modId-neoforge")

java.toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))

// GameTests became registry-driven at 1.21.5.
val gameTestEra = if (stonecutter.eval(mcVersion, ">=1.21.5")) "registry" else "legacy"

// The same exclusions drive registration, portable config validation and the packaged datapack.
val absentGear = if (stonecutter.eval(mcVersion, ">=1.21.11")) emptyMap() else mapOf(
    "short_grip" to "ShortGripMixin",
    "brace" to "BraceMixin",
    "mooring" to "HappyGhastMixin",
    "air_reserves" to "AirReservesMixin",
)
val generateGearCatalog = tasks.register("generateGearCatalog") {
    val output = layout.buildDirectory.dir("generated/sources/gear")
    val ids = absentGear.keys.joinToString { "\"$it\"" }
    inputs.property("absentEnchantments", ids)
    outputs.dir(output)
    doLast {
        val file = output.get().file("com/cyberday1/neoenchants/common/GearCatalog.java").asFile
        file.parentFile.mkdirs()
        file.writeText("""
            package com.cyberday1.neoenchants.common;

            final class GearCatalog {
                static final java.util.Set<String> ABSENT = java.util.Set.of($ids);
                private GearCatalog() {}
            }
        """.trimIndent())
    }
}
sourceSets.main { java.srcDir(generateGearCatalog) }

// Dev-only test mod (neoenchants_test): GameTests + test datapack. Not in the release jar.
val gametest: SourceSet = sourceSets.create("gametest") {
    java.exclude(if (gameTestEra == "registry") "**/legacy/**" else "**/registry/**")
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}

neoForge {
    version = property("neo_version") as String
    runs {
        register("server") {
            server()
            gameDirectory = file("run-server")
            programArgument("--nogui")
        }
        register("gameTestServer") {
            type = "gameTestServer"
            gameDirectory = providers.gradleProperty("gameTestRoot").map { file(it).resolve(mcVersion) }.getOrElse(file("run-gametest"))
            sourceSet = gametest
            systemProperty("neoforge.enabledGameTestNamespaces", testModId)
        }
        register("previewClient") {
            client()
            gameDirectory = file("run-preview")
            sourceSet = gametest
            systemProperty("$modId.test.preview", "true")
            programArgument("--username")
            programArgument("PreviewClient")
            programArgument("--quickPlayMultiplayer")
            programArgument(providers.gradleProperty("previewServer").getOrElse("127.0.0.1:25565"))
        }
    }
    mods {
        register(modId) { sourceSet(sourceSets.main.get()) }
        register(testModId) { sourceSet(gametest) }
    }
}

neoForge.addModdingDependenciesTo(gametest)

tasks.named("createMinecraftArtifacts") { dependsOn("stonecutterGenerate") }

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(javaVersion)
}

tasks.withType<ProcessResources>().configureEach {
    inputs.properties(expandProps)
    filesMatching("META-INF/neoforge.mods.toml") { expand(expandProps) }
}

// Filter entries by ID so changing tag order or wrapping cannot drop neighbouring enchantments.
tasks.named<ProcessResources>("processResources") {
    inputs.property("absentGear", absentGear)
    if (stonecutter.eval(mcVersion, "<1.21.4")) {
        exclude("assets/$modId/items/book/**")
    }
    if (absentGear.isNotEmpty()) {
        exclude(absentGear.keys.map { "assets/$modId/models/item/book/$it.json" })
        exclude(absentGear.keys.map { "assets/$modId/textures/item/book/$it.png" })
        exclude(absentGear.keys.map { "assets/$modId/items/book/$it.json" })
        exclude(absentGear.keys.map { "data/$modId/enchantment/$it.json" })
        doLast {
            fun edit(file: File, update: (MutableMap<String, Any>) -> Unit) {
                @Suppress("UNCHECKED_CAST")
                val data = JsonSlurper().parse(file, "UTF-8") as MutableMap<String, Any>
                update(data)
                file.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(data)) + "\n")
            }
            edit(destinationDir.resolve("$modId.mixins.json")) { data ->
                data["mixins"] = (data.getValue("mixins") as List<*>).filterNot { it in absentGear.values }
                if ("client" in data) {
                    data["client"] = (data.getValue("client") as List<*>).filterNot { it == "ShortGripClientMixin" }
                }
            }
            destinationDir.resolve("assets/$modId/lang").listFiles().orEmpty().filter { it.extension == "json" }.forEach { file ->
                edit(file) { data -> absentGear.keys.forEach { data.remove("enchantment.$modId.$it") } }
            }
            val excludedIds = absentGear.keys.map { "$modId:$it" }
            destinationDir.resolve("data/minecraft/tags/enchantment").listFiles().orEmpty().filter { it.extension == "json" }.forEach { file ->
                edit(file) { data ->
                    data["values"] = (data.getValue("values") as List<*>).filterNot {
                        (if (it is Map<*, *>) it["id"] else it) in excludedIds
                    }
                }
            }
        }
    }
}

tasks.named<Jar>("jar") { from(rootProject.file("LICENSE")) }

// Export the two prepared launches without starting Minecraft or exporting the process environment.
// The smoke runner installs the staged JAR through mods/ and adds test classes only to the preview.
tasks.register("exportSmokeLaunch") {
    group = "verification"
    val main = sourceSets.main.get()
    val server = tasks.named<JavaExec>("runServer")
    val client = tasks.named<JavaExec>("runPreviewClient")
    val output = layout.buildDirectory.file("smoke/launch.json")
    dependsOn("prepareServerRun", "preparePreviewClientRun", main.runtimeClasspath, gametest.runtimeClasspath)
    outputs.file(output)
    outputs.upToDateWhen { false } // Launcher and dependency paths are machine-specific.
    doLast {
        fun launch(run: JavaExec, source: SourceSet) = mapOf(
            "java" to run.javaLauncher.get().executablePath.asFile.absolutePath,
            "main" to run.mainClass.get(),
            "vm" to run.allJvmArgs.filterNot { it.startsWith("-Dfml.modFolders=") },
            "program" to run.args.orEmpty(),
            "classpath" to (source.runtimeClasspath - main.output - gametest.output).files.map { it.absolutePath },
        )
        val inputs = mapOf(
            "server" to launch(server.get(), main),
            "client" to launch(client.get(), gametest),
            "test" to gametest.output.files.map { it.absolutePath },
        )
        output.get().asFile.writeText(JsonOutput.toJson(inputs))
    }
}
