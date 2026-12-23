plugins {
    java
    alias(libs.plugins.fabric.loom)
}

val minecraft = sc.current.version
val supported = property("minecraft_versions")

base.archivesName = "amethyst-fabric"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

sourceSets.main {
    java.srcDir(isolated.rootProject.projectDirectory.dir("mod-common/src/main/java"))
    resources.srcDir(isolated.rootProject.projectDirectory.dir("mod-common/src/main/resources"))
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraft")
    implementation(libs.fabric.loader)
    implementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")

    implementation(project(":amethyst-common"))
    include(project(":amethyst-common"))
    include(libs.ap.loader)
    include(libs.protobuf)
    include(libs.xz)

    runtimeOnly(libs.snakeyaml)
    include(libs.snakeyaml)

    compileOnly(libs.jetbrains.annotations)
}

loom {
    runs.configureEach {
        generateRunConfig = true
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = Charsets.UTF_8.name()
}

tasks.jar {
    from(isolated.rootProject.projectDirectory.file("LICENSE"))
}

tasks.processResources {
    val properties = mapOf("version" to version, "minecraft" to supported)
    inputs.properties(properties)
    filesMatching("fabric.mod.json") {
        expand(properties)
    }
}
