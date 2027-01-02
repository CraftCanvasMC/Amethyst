pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
    }

    includeBuild("build-logic")
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("dev.kikugie.stonecutter") version "0.10.1"
}

rootProject.name = "Amethyst"

include("amethyst-common")
findProject(":amethyst-common")!!.projectDir = file("common")

include("amethyst-fabric")
findProject(":amethyst-fabric")!!.projectDir = file("fabric")

include("amethyst-neoforge")
findProject(":amethyst-neoforge")!!.projectDir = file("neoforge")

include("amethyst-paper")
findProject(":amethyst-paper")!!.projectDir = file("paper")

include("amethyst-fidorial")
findProject(":amethyst-fidorial")!!.projectDir = file("fidorial")

stonecutter {
    create(":amethyst-fabric") {
        versions("26.4.1")
    }
    create(":amethyst-neoforge") {
        versions("26.4.1")
    }
}
