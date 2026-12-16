plugins {
    id("build-conventions")
    alias(libs.plugins.protobuf)
}

dependencies {
    api(libs.ap.loader)
    api(libs.protobuf)
    implementation(libs.xz)

    compileOnly(libs.jspecify)
    compileOnly(libs.jetbrains.annotations)
    compileOnly(libs.fastutil)
    compileOnly(libs.gson)
    compileOnly(libs.snakeyaml)
    compileOnly(libs.log4j.api)

    testImplementation(libs.log4j.api)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.jspecify)
    testCompileOnly(libs.jetbrains.annotations)
    testImplementation(libs.fastutil)
    testImplementation(libs.gson)
    testImplementation(libs.snakeyaml)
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
