pluginManagement {
    repositories {
        val ghUser = System.getenv("GITHUB_ACTOR") ?: providers.gradleProperty("gpr.user").orNull
        val ghToken = System.getenv("GITHUB_TOKEN") ?: providers.gradleProperty("gpr.key").orNull
        if (!ghUser.isNullOrBlank() && !ghToken.isNullOrBlank()) {
            maven {
                name = "GitHubPackages"
                url = uri("https://maven.pkg.github.com/gsswain/gsswain-springboot-starters")
                credentials {
                    username = ghUser
                    password = ghToken
                }
            }
        }
        mavenLocal()
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        val ghUser = System.getenv("GITHUB_ACTOR") ?: providers.gradleProperty("gpr.user").orNull
        val ghToken = System.getenv("GITHUB_TOKEN") ?: providers.gradleProperty("gpr.key").orNull
        if (!ghUser.isNullOrBlank() && !ghToken.isNullOrBlank()) {
            maven {
                name = "GitHubPackages"
                url = uri("https://maven.pkg.github.com/gsswain/gsswain-springboot-starters")
                credentials {
                    username = ghUser
                    password = ghToken
                }
            }
        }
        mavenLocal()
        mavenCentral()
    }
}

rootProject.name = "custom-springboot-starter-web-redis-demo"
