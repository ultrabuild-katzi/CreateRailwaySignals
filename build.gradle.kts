import java.awt.image.BufferedImage
import java.util.zip.ZipFile
import javax.imageio.ImageIO

plugins {
    id ("fabric-loom") version "1.10-SNAPSHOT"
    id ("me.modmuss50.mod-publish-plugin") version "0.7.4"
    id ("maven-publish")
}

val snrVersion = "PEA8dAwJ"
val snrResources by configurations.creating {
    isTransitive = false
}

version = project.property("mod_version")!!
group = project.property("maven_group")!!

base {
    archivesName.set(property("archives_base_name").toString())
}

loom {
    accessWidenerPath = file("src/main/resources/create_railway_signal.accesswidener")
}


repositories {
    exclusiveContent {
        forRepository {
            maven {
                name = "Modrinth"
                url = uri("https://api.modrinth.com/maven")
            }
        }
        filter {
            includeGroup("maven.modrinth")
        }
    }

    maven { url = uri("https://pkgs.dev.azure.com/djtheredstoner/DevAuth/_packaging/public/maven/v1")}
    maven { // Ponder, Flywheel//
        name= "createmod maven"
        url= uri("https://maven.createmod.net/")
    }
    maven { name = "Curseforge Maven"; description = "Forge Config API Port"; url = uri("https://cursemaven.com/")}
    maven {  // Flywheel, Registrate, Create
        url = uri("https://maven.tterrag.com/")
        content {
            includeGroup("com.simibubi.create")
            includeGroup("com.tterrag.registrate")
            includeGroup("com.jozufozu.flywheel")
        }
    }
    maven {
        name = "GeckoLib"
        url = uri("https://dl.cloudsmith.io/public/geckolib3/geckolib/maven/")
        content {
            includeGroupByRegex("software\\.bernie.*")
            includeGroup("com.eliotlash.mclib")
        }
    }

    maven {
        name = "TerraformersMC"
        url = uri("https://maven.terraformersmc.com/")
    }
    maven {
        name = "Ladysnake Libs"
        url = uri("https://maven.ladysnake.org/releases")
    }

    maven {
        name = "Fuzs Mod Resources"
        url = uri("https://raw.githubusercontent.com/Fuzss/modresources/main/maven/")
    }
    maven { url = uri("https://mvn.devos.one/snapshots/")} // Create Fabric, Porting Lib, Forge Tags, Milk Lib, Registrate Fabric
    maven { url = uri("https://mvn.devos.one/releases/")} // Porting Lib

    maven { name = "JamiesWhiteShirt Maven"; description = "Reach Entity Attributes"; url = uri("https://maven.jamieswhiteshirt.com/libs-release")}


    maven { name = "Jitpack maven"; description = "Mixin Extras & Fabric ASM"; url = uri("https://jitpack.io/") } //NOTE: LEAVE THIS AS LAST
}

publishMods {
    file.set(tasks.remapJar.get().archiveFile)
    changelog.set (project.property("changelog").toString())
    type.set (me.modmuss50.mpp.ReleaseType.STABLE)
    modLoaders.add("fabric")
    modLoaders.add("quilt")

    modrinth {
        projectId = "3SNH7L6V"
        accessToken = providers.environmentVariable("MODRINTH_TOKEN")
        minecraftVersions.add(project.property("minecraft_version").toString())

        requires("fabric-api")
        requires("create-fabric")
        requires("flywheel")
        optional("grenzzeichen")
        optional("create-realism")
        optional("ZzjhlDgM")
    } 

}

dependencies {
    // To change the versions see the gradle.properties file
    minecraft ("com.mojang:minecraft:${project.property("minecraft_version")}")
    mappings ("net.fabricmc:yarn:${project.property("yarn_mappings")}:v2")
    modImplementation ("net.fabricmc:fabric-loader:${project.property("loader_version")}")

//    modImplementation("com.simibubi.create:create-fabric-${project.property("minecraft_version")}:${project.property("create_fabric_version")}+mc${project.property("minecraft_version")}")
    modImplementation("com.simibubi.create:create-fabric:6.0.8.1+build.1744-mc1.20.1")

    modImplementation("software.bernie.geckolib:geckolib-fabric-${project.property("minecraft_version")}:${project.property("gecko_version")}")


//    modCompileOnly("dev.engine-room.flywheel:flywheel-fabric-$minecraft_version:$flywheel_version")
//    modCompileOnly("com.jozufozu.flywheel:flywheel-fabric-${project.property("minecraft_version")}:${project.property("flywheel_version")}")

    modRuntimeOnly("me.djtheredstoner:DevAuth-fabric:1.2.1")

    modImplementation ("dev.emi:trinkets:${project.property("trinkets_version")}")

//    modImplementation(files("lib/grenzzeichen-1.0.1.jar"))
    modImplementation ("net.fabricmc.fabric-api:fabric-api:${project.property("fabric_version")}")

    // Optional soft-dependency: Create Realism (ETCS compat). Never required to run the mod -
    // compileOnly so it isn't bundled/forced, localRuntime so it's present in dev/testing.
    modCompileOnly("maven.modrinth:8YVMtzCO:${project.property("realism_version")}")
    modLocalRuntime("maven.modrinth:8YVMtzCO:${project.property("realism_version")}")

    // Optional Steam 'n' Rails track variants; never bundled or required.
    modCompileOnly("maven.modrinth:ZzjhlDgM:$snrVersion")
    modLocalRuntime("maven.modrinth:ZzjhlDgM:$snrVersion")
    snrResources("maven.modrinth:ZzjhlDgM:$snrVersion")

    // Optional soft-dependency: Simple Mod Config (dedicated-server crash workaround mixin, see
    // de.jannik.createrailwaysignal.compat.simplemodconfig). compileOnly only - it's already
    // present at runtime as a loose jar in run/mods, so it's not added as modLocalRuntime too.
    modCompileOnly("maven.modrinth:xtPYrzCS:${project.property("simplemodconfig_version")}")
}

val flexiResources = layout.buildDirectory.dir("generated/flexiResources")
val generateFlexiResources by tasks.registering {
    inputs.files(snrResources)
    outputs.dir(flexiResources)
    doLast {
        val root = flexiResources.get().asFile
        delete(root)
        fun write(path: String, content: String) {
            val target = root.resolve(path)
            target.parentFile.mkdirs()
            target.writeText(content + "\n")
        }
        val marker = BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)
        for (y in 11..15) for (x in 0..15)
            marker.setRGB(x, y, if (y == 11 || y == 15 || x == 0 || x == 15) 0xFF272727.toInt() else 0xFFFFD35F.toInt())
        for ((x, y) in listOf(6 to 12, 7 to 12, 8 to 12, 6 to 13, 7 to 13, 6 to 14))
            marker.setRGB(x, y, 0xFF272727.toInt())
        val markerFile = root.resolve("assets/createrailwaysignal/textures/item/flexi_marker.png")
        markerFile.parentFile.mkdirs()
        check(ImageIO.write(marker, "png", markerFile))

        val tracks = mutableListOf<String>()
        ZipFile(snrResources.singleFile).use { jar ->
            val models = jar.entries().asSequence()
                .filter { it.name.startsWith("assets/railways/models/item/track_") &&
                        !it.name.startsWith("assets/railways/models/item/track_incomplete_") && it.name.endsWith(".json") }
                .sortedBy { it.name }.toList()
            for (entry in models) {
                val source = entry.name.substringAfterLast('/').removeSuffix(".json")
                val id = "snr_flexi_" + source.removePrefix("track_")
                val model = groovy.json.JsonSlurper().parse(jar.getInputStream(entry)) as Map<*, *>
                // Switches and couplers share the track_ prefix but are not track materials.
                if (model["parent"] != "minecraft:item/generated") continue
                val textures = model["textures"] as Map<*, *>
                val texture = textures["layer0"] as String
                check(jar.getEntry("assets/" + texture.substringBefore(':') + "/textures/" +
                        texture.substringAfter(':') + ".png") != null) { "Missing track icon: $texture" }
                val statesEntry = checkNotNull(jar.getEntry("assets/railways/blockstates/$source.json")) {
                    "Missing track blockstate: $source"
                }
                val states = groovy.json.JsonSlurper().parse(jar.getInputStream(statesEntry)) as Map<*, *>
                val variants = states["variants"] as Map<*, *>
                val straight = variants.entries.first { it.key.toString().startsWith("shape=zo,") }.value
                val blockModel = (straight as Map<*, *>)["model"] as String
                write("assets/createrailwaysignal/models/item/$id.json", """
                    {"parent":"minecraft:item/generated","textures":{"layer0":"$texture","layer1":"createrailwaysignal:item/flexi_marker"}}
                """.trimIndent())
                write("assets/createrailwaysignal/blockstates/$id.json", """
                    {"variants":{"":{"model":"$blockModel"}}}
                """.trimIndent())
                val conditions = """
                    "fabric:load_conditions":[
                      {"condition":"fabric:all_mods_loaded","values":["railways"]},
                      {"condition":"fabric:registry_contains","registry":"minecraft:item","values":["railways:$source"]}
                    ]
                """.trimIndent()
                write("data/createrailwaysignal/loot_tables/blocks/$id.json", """
                    {$conditions,"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"createrailwaysignal:$id"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]}
                """.trimIndent())
                write("data/createrailwaysignal/recipes/$id.json", """
                    {$conditions,"type":"minecraft:crafting_shapeless","ingredients":[{"item":"railways:$source"}],"result":{"item":"createrailwaysignal:$id"}}
                """.trimIndent())
                write("data/createrailwaysignal/recipes/${source}_from_flexi.json", """
                    {$conditions,"type":"minecraft:crafting_shapeless","ingredients":[{"item":"createrailwaysignal:$id"}],"result":{"item":"railways:$source"}}
                """.trimIndent())
                tracks.add("""{"id":"createrailwaysignal:$id","required":false}""")
            }
        }
        val tag = """{"replace":false,"values":[${tracks.joinToString(",")}]}"""
        write("data/createrailwaysignal/tags/blocks/snr_flexi_tracks.json", tag)
        write("data/railways/tags/items/phantom_track_revealing.json",
            """{"replace":false,"values":[{"id":"createrailwaysignal:snr_flexi_phantom","required":false}]}""")
        logger.lifecycle("Generated Flexi Track resources for {} Steam 'n' Rails track types", tracks.size)
    }
}

sourceSets.main {
    resources.srcDir(generateFlexiResources)
}

tasks.processResources {
    dependsOn(generateFlexiResources)
    duplicatesStrategy = DuplicatesStrategy.FAIL
    inputs.property("version", project.version)
    inputs.property("minecraft_version", project.property("minecraft_version"))
    inputs.property("loader_version", project.property("loader_version"))
    filteringCharset = "UTF-8"

    filesMatching("fabric.mod.json") {
        expand(mapOf(
            "version" to project.version,
            "minecraft_version" to project.property("minecraft_version"),
            "loader_version" to project.property("loader_version"),
        ))
    }
}

val targetJavaVersion = 17
tasks.withType<JavaCompile> {
    // ensure that the encoding is set to UTF-8, no matter what the system default is
    // this fixes some edge cases with special characters not displaying correctly
    // see http://yodaconditions.net/blog/fix-for-java-file-encoding-problems-with-gradle.html
    // If Javadoc is generated, this must be specified in that task too.
    options.encoding = "UTF-8"
    if (targetJavaVersion >= 10 || JavaVersion.current().isJava10Compatible()) {
        options.release.set(targetJavaVersion)
    }
}

tasks.named<JavaExec>("runClient") {
    systemProperty ("mixin.env.remapRefMap", "true")
    systemProperty ("mixin.env.refMapRemappingFile", "${projectDir}/build/createSrgToMcp/output.srg")
}

tasks.register<JavaExec>("testTrackCantMath") {
    group = "verification"
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("de.jannik.createrailwaysignal.util.TrackCantMathTest")
}

tasks.register<JavaExec>("testFlexiTrackPreview") {
    group = "verification"
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("de.jannik.createrailwaysignal.client.FlexiTrackPreviewTest")
}

tasks.register<JavaExec>("testSignalDirectionOverlay") {
    group = "verification"
    dependsOn(tasks.testClasses)
    val testRuntime = sourceSets.test.get().runtimeClasspath
    // Ponder Common also contains Catnip, but its Minecraft references are not Yarn-mapped.
    classpath = testRuntime.filter { it.name.startsWith("Ponder-Fabric-") } + testRuntime
    mainClass.set("de.jannik.createrailwaysignal.client.SignalDirectionOverlayTest")
}

tasks.test {
    // Regression checks use the standalone runners above rather than a test framework.
    failOnNoDiscoveredTests.set(false)
    dependsOn("testTrackCantMath")
    dependsOn("testFlexiTrackPreview")
    dependsOn("testSignalDirectionOverlay")
}

java {
    val javaVersion = JavaVersion.toVersion(targetJavaVersion)
    if (JavaVersion.current() < javaVersion) {
        toolchain.languageVersion= JavaLanguageVersion.of(targetJavaVersion)
    }
    withSourcesJar()
}


tasks.jar {
    from("LICENSE") {
        rename { "${it}_${base.archivesName.get()}" }
    }
}

// configure the maven publication
publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = property("archives_base_name").toString()
            from(components["java"])
        }
    }

    // See https://docs.gradle.org/current/userguide/publishing_maven.html for information on how to set up publishing.
    repositories {
        // Add repositories to publish to here.
        // Notice: This block does NOT have the same function as the block in the top level.
        // The repositories here will be used for publishing your artifact, not for
        // retrieving dependencies.
    }
}