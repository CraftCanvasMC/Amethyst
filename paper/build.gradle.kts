plugins {
    java
    alias(libs.plugins.shadow)
}

base.archivesName = "amethyst-paper"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

sourceSets.main {
    java.srcDir(isolated.rootProject.projectDirectory.dir("mod-common/src/main/java"))
    java.include("io/canvasmc/amethyst/paper/**", "io/canvasmc/amethyst/mod/common/command/**")
    java.exclude("io/canvasmc/amethyst/mod/common/command/Arguments.java")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:${property("paper_api_version")}")
    implementation(project(":amethyst-common"))

    compileOnly(libs.jetbrains.annotations)
    compileOnly(libs.jspecify)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = Charsets.UTF_8.name()
}

tasks.jar {
    archiveClassifier = "plain"
}

tasks.shadowJar {
    archiveClassifier = ""
    from(isolated.rootProject.projectDirectory.file("LICENSE"))
    relocate("com.google.protobuf", "io.canvasmc.amethyst.libs.protobuf")
}

tasks.processResources {
    val properties = mapOf("version" to version)
    inputs.properties(properties)
    filesMatching("paper-plugin.yml") {
        expand(properties)
    }
}
