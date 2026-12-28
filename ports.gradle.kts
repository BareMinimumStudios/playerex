plugins {
    kotlin("jvm") version libs.versions.kotlin
    alias(libs.plugins.cloche)
}

val mc = providers.gradleProperty("minecraftTarget").get()
val modern = mc == "26.3"
val jdk = if (modern) 25 else 17
val suffix = mc.replace(".", "")
val other = if (modern) "neoforge" else "forge"
val fapi = if (modern) "0.168.0+26.3" else "0.92.12+1.20.1"
val flk = if (modern) "1.14.4+kotlin.2.5.0" else "1.13.7+kotlin.2.2.21"
val kff = if (modern) "6.5.0" else "4.13.0"
val remFab = "maven.modrinth:oLPaySSb:" + if (modern) "fYkK4e5c" else "v6kjij5d"
val remOther = "maven.modrinth:oLPaySSb:" + if (modern) "jcovz3J7" else "jbXOQXa5"
group = providers.gradleProperty("maven_group").get()
version = providers.gradleProperty("mod_version").get()
layout.buildDirectory.set(layout.projectDirectory.dir("build/$mc"))

repositories {
    cloche.librariesMinecraft()
    mavenCentral()
    cloche { main(); mavenFabric(); if (modern) { mavenNeoforgedMeta(); mavenNeoforged() } else mavenForge() }
    maven("https://thedarkcolour.github.io/KotlinForForge/") { content { includeGroup("thedarkcolour") } }
    maven("https://maven.fzzyhmstrs.me/")
    maven("https://repo.nyon.dev/releases") { content { includeGroup("dev.nyon") } }
    maven("https://redempt.dev")
    exclusiveContent { forRepository { maven("https://api.modrinth.com/maven") }; filter { includeGroup("maven.modrinth") } }
}
cloche {
    metadata {
        modId = "playerex"
        name = "PlayerEx"
        license = "BML-1.1"
        description = "RPG-style player attributes, progression, and item leveling."
        icon = "assets/playerex/icon.png"
        author("bibireden"); author("naomi"); author("DataEncoded")
        contributor("pokesmells"); contributor("OverlordsIII"); contributor("CleverNucleus")
        url = "https://github.com/BareMinimumStudios/playerex"
        sources = "https://github.com/BareMinimumStudios/playerex"
        issues = "https://github.com/BareMinimumStudios/playerex/issues"
        dependencies {
            dependency { modId = "minecraft"; version { start = mc; end = if (modern) "26.3.1" else "1.20.2"; endExclusive = true } }
            dependency { modId = "data_attributes"; version("3.2.0") }
            dependency { modId = "remnant"; version("3.1.0") }
            dependency { modId = "fzzy_config"; version("0.7.7") }
        }
    }
    common {
        if (!modern) mappings { official() }
        mixins.from("src/$mc/playerex.mixins.json")
        sourceSet.resources.exclude("playerex.mixins.json")
    }
    fabric("fabric:$mc") {
        if (!modern) mixins.from("src/$mc/playerex.fabric.mixins.json")
        minecraftVersion = mc
        loaderVersion = if (modern) "0.20.1" else libs.versions.fabric.loader.get()
        includedClient()
        runs { server(); client() }
        dependencies {
            fabricApi(fapi.substringBefore('+'))
            modImplementation("net.fabricmc:fabric-language-kotlin:$flk")
            modImplementation(if (modern) "me.fzzyhmstrs:fzzy_config:0.7.7+fix3+26.3" else "maven.modrinth:fzzy-config:JHYH0fYB")
            modImplementation("maven.modrinth:KCGxOJsE:" + if (modern) "Pe65JV0N" else "nbma3txX")
            modImplementation(remFab); include(remFab)
            implementation(libs.crunch); include(libs.crunch); compileOnly(libs.mixinextras)
        }
        metadata {
            dependencies {
                dependency { modId = "java"; version(jdk.toString()) }
                dependency { modId = "fabric-api"; version(fapi) }
                dependency { modId = "fabric-language-kotlin"; version(flk) }
            }
            entrypoint("main") { adapter.set("kotlin"); value.set("com.bibireden.playerex.platform.PlayerExFabricEntrypoint") }
            entrypoint("client") { adapter.set("kotlin"); value.set("com.bibireden.playerex.platform.PlayerExFabricClientEntrypoint") }
        }
    }
    if (modern) neoforge("neoforge:$mc") {
        minecraftVersion = mc
        loaderVersion = "26.3.0.119"
        runs { server(); client() }
        dependencies {
            modImplementation("thedarkcolour:kotlinforforge-neoforge:$kff")
            modImplementation("me.fzzyhmstrs:fzzy_config:0.7.7+fix3+26.3+neoforge")
            modImplementation("maven.modrinth:KCGxOJsE:1K0h5dWT")
            modImplementation(remOther); include(remOther)
            implementation(libs.crunch); include(libs.crunch); compileOnly(libs.mixinextras)
        }
        metadata {
            withToml { val t = asString(); val i = t.indexOf("logoFile ="); if (i >= 0) t.replace(i,i+8,"iconFile") }
            modLoader = "kotlinforforge"
            loaderVersion { start = kff }
            dependencies { dependency { modId = "kotlinforforge"; version(kff) } }
        }
    } else forge("forge:$mc") {
        mixins.from("src/$mc/playerex.forge.mixins.json")
        minecraftVersion = mc
        loaderVersion = "47.4.20"
        runs { server(); client() }
        dependencies {
            modImplementation("thedarkcolour:kotlinforforge:$kff")
            modImplementation("maven.modrinth:fzzy-config:53kg5uoF")
            modImplementation("maven.modrinth:KCGxOJsE:5ntNG904")
            modImplementation(remOther); include(remOther)
            implementation(libs.crunch); include(libs.crunch); compileOnly(libs.mixinextras)
        }
        metadata {
            modLoader = "kotlinforforge"
            loaderVersion { start = kff }
            dependencies {
                dependency { modId = "forge"; version("47.4.20") }
                dependency { modId = "kotlinforforge"; version(kff) }
            }
        }
    }
}
tasks.matching { it.name.startsWith("accessWidenFabric1201") }.configureEach { dependsOn("generateFabric1201MappingsArtifact") }
val generated = layout.buildDirectory.dir("port")
val generatePort = tasks.register<Exec>("generatePort") {
    inputs.dir("src")
    inputs.file("scripts/port.py")
    outputs.dir(generated)
    commandLine(if (System.getProperty("os.name").startsWith("Windows")) "python" else "python3", "scripts/port.py", mc)
}
sourceSets.main {
    java.setSrcDirs(emptyList<String>())
    resources.setSrcDirs(listOf(generated.map { it.dir("resources") }))
}
kotlin {
    jvmToolchain(jdk)
    sourceSets.named("main") { kotlin.setSrcDirs(emptyList<String>()) }
    for (loader in listOf("fabric", other)) {
        val dirs = listOf("common", loader).map { part -> generated.map { it.dir(part) } }
        sourceSets.named("$loader$suffix") { kotlin.setSrcDirs(dirs) }
        project.sourceSets.named("$loader$suffix") { java.setSrcDirs(dirs) }
    }
}
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach { dependsOn(generatePort) }
tasks.withType<JavaCompile>().configureEach { dependsOn(generatePort) }
tasks.withType<ProcessResources>().configureEach {
    dependsOn(generatePort)
    from("LICENSE")
}
dependencies { testImplementation(kotlin("test-junit")); testRuntimeOnly("junit:junit:4.13.2") }
tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>("compileTestKotlin") {
    source(fileTree("src/main/kotlin") { include("**/IronMagicRules.kt","**/RelicRollMath.kt","**/GameplayMath.kt","**/ProgressionMath.kt","**/DimensionCapRules.kt","**/ProgressionLimits.kt") })
}
