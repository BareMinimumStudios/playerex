rootProject.name = "PlayerEx"

pluginManagement {
    repositories {
        maven("https://maven.neoforged.net/releases")
        maven("https://libraries.minecraft.net")
        maven("https://maven.fabricmc.net/")
        maven("https://maven.msrandom.net/repository/cloche/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    versionCatalogs.create("libs") {
        from(files("libraries.toml"))
    }
}
val selectedTarget = providers.gradleProperty("minecraftTarget").getOrElse("1.21.1")
require(selectedTarget in listOf("1.20.1", "1.21.1", "26.3"))
if (selectedTarget != "1.21.1") rootProject.buildFileName = "ports.gradle.kts"
