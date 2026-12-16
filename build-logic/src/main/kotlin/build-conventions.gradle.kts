import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.api.tasks.testing.logging.TestLogEvent

plugins {
    `java-library`
    `maven-publish`
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
    withSourcesJar()
}

repositories {
    mavenCentral()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = Charsets.UTF_8.name()
    options.release = 25
}

tasks.withType<Javadoc>().configureEach {
    options.encoding = Charsets.UTF_8.name()
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging {
        showStackTraces = true
        exceptionFormat = TestExceptionFormat.FULL
        events(TestLogEvent.STANDARD_OUT)
    }
}

publishing {
    publications {
        register<MavenPublication>("maven") {
            from(components["java"])
        }
    }

    repositories {
        maven {
            val snapshot = project.version.toString().endsWith("-SNAPSHOT")
            val target = if (snapshot) "https://maven.canvasmc.io/snapshots" else "https://maven.canvasmc.io/releases";

            name = "Reposilite"
            url = uri(target)

            credentials {
                username = providers.environmentVariable("REPOSILITE_USERNAME").orNull
                password = providers.environmentVariable("REPOSILITE_PASSWORD").orNull
            }
        }
    }
}
