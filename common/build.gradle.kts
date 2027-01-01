plugins {
    id("build-conventions")
    alias(libs.plugins.protobuf)
    alias(libs.plugins.shadow)
}

// Apparently needed to only relocate snakeyaml and prevent Fidorial from including snakeyaml into libraries.list
val shade = configurations.dependencyScope("shade")
val shadeClasspath = configurations.resolvable("shadeClasspath") {
    extendsFrom(shade.get())
}

configurations {
    compileOnly { extendsFrom(shade.get()) }
    testImplementation { extendsFrom(shade.get()) }
}

dependencies {
    api(libs.ap.loader)
    api(libs.protobuf)
    implementation(libs.xz)
    shade(libs.snakeyaml)

    compileOnly(libs.jspecify)
    compileOnly(libs.jetbrains.annotations)
    compileOnly(libs.fastutil)
    compileOnly(libs.gson)
    compileOnly(libs.log4j.api)

    testImplementation(libs.log4j.api)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.jspecify)
    testCompileOnly(libs.jetbrains.annotations)
    testImplementation(libs.fastutil)
    testImplementation(libs.gson)
    testRuntimeOnly(libs.junit.platform.launcher)
}

sourceSets {
    main {
        proto {
            srcDir(isolated.rootProject.projectDirectory.file("proto"))
        }
    }
}

protobuf {
    protoc {
        artifact = libs.protoc.get().toString()
    }
}


tasks.jar {
    archiveClassifier = "dev"
}

tasks.shadowJar {
    archiveClassifier = ""
    configurations = listOf(shadeClasspath.get())
    relocate("org.yaml.snakeyaml", "io.canvasmc.amethyst.lib.snakeyaml")
    exclude("META-INF/maven/**")
}

shadow {
    addShadowVariantIntoJavaComponent = false
}

listOf(configurations.apiElements, configurations.runtimeElements).forEach { elements ->
    elements {
        outgoing.artifacts.clear()
        outgoing.artifact(tasks.shadowJar)
    }
}
