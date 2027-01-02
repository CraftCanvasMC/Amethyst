plugins {
    `maven-publish`
}

publishing {
    repositories {
        maven {
            val snapshot = project.version.toString().endsWith("-SNAPSHOT")
            val target = if (snapshot) "https://maven.canvasmc.io/snapshots" else "https://maven.canvasmc.io/releases"

            name = "Reposilite"
            url = uri(target)

            credentials {
                username = providers.environmentVariable("REPOSILITE_USERNAME").orNull
                password = providers.environmentVariable("REPOSILITE_PASSWORD").orNull
            }
        }
    }
}
