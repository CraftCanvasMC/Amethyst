import java.security.MessageDigest
import java.util.HexFormat

plugins {
    java
}

base.archivesName = "amethyst-fidorial"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
    maven("https://repo.euphyllia.moe/repository/maven-public/")
}

sourceSets.main {
    java.srcDir(isolated.rootProject.projectDirectory.dir("mod-common/src/main/java"))
    java.include("io/canvasmc/amethyst/fidorial/**", "io/canvasmc/amethyst/mod/common/command/**")
    java.exclude("io/canvasmc/amethyst/mod/common/command/Arguments.java")
}

dependencies {
    compileOnly(libs.fidorial.api)
    compileOnly(libs.log4j.api)

    implementation(project(":amethyst-common"))
    runtimeOnly(libs.snakeyaml)

    compileOnly(libs.jetbrains.annotations)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = Charsets.UTF_8.name()
}

// the server downloads the libraries in this list before it loads the plugin
val libraryList = tasks.register("libraryList") {
    val libraries = configurations.runtimeClasspath.flatMap { classpath ->
        classpath.incoming
            .artifactView { componentFilter { it is ModuleComponentIdentifier } }
            .artifacts.resolvedArtifacts
            .map { artifacts ->
                artifacts.map { artifact ->
                    val id = artifact.id.componentIdentifier as ModuleComponentIdentifier
                    val sha256 = MessageDigest.getInstance("SHA-256").digest(artifact.file.readBytes())
                    "${id.group}:${id.module}:${id.version} ${HexFormat.of().formatHex(sha256)} ${artifact.file.length()}"
                }.sorted()
            }
    }
    val output = layout.buildDirectory.file("libraries.list")

    inputs.property("libraries", libraries)
    outputs.file(output)
    doLast {
        output.get().asFile.writeText(libraries.get().joinToString("\n", postfix = "\n"))
    }
}

tasks.jar {
    from(isolated.rootProject.projectDirectory.file("LICENSE"))
    from(libraryList) {
        into("META-INF/fidorial")
    }

    val common = configurations.runtimeClasspath.flatMap { classpath ->
        classpath.incoming
            .artifactView { componentFilter { it is ProjectComponentIdentifier } }
            .files.elements
            .map { it.single().asFile }
    }
    from(zipTree(common)) {
        exclude("META-INF/**")
    }
}

tasks.processResources {
    val properties = mapOf("version" to version)
    inputs.properties(properties)
    filesMatching("fidorial.json") {
        expand(properties)
    }
}
