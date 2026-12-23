plugins {
    java
    alias(libs.plugins.neoforge.moddev)
}

val supported = property("minecraft_versions")

base.archivesName = "amethyst-neoforge"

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

neoForge {
    version = property("neoforge_version").toString()
    runs {
        register("server") {
            server()
        }
    }
    mods {
        register("amethyst") {
            sourceSet(sourceSets.main.get())
        }
    }
}

dependencies {
    implementation(project(":amethyst-common"))
    jarJar(project(":amethyst-common"))
    jarJar(libs.ap.loader)
    jarJar(libs.protobuf)
    jarJar(libs.xz)
    jarJar(libs.snakeyaml)

    compileOnly(libs.jetbrains.annotations)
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
    filesMatching("META-INF/neoforge.mods.toml") {
        expand(properties)
    }
}
