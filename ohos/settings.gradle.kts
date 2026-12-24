pluginManagement {
    repositories {
        maven("https://maven.eazytec-cloud.com/nexus/repository/maven-public/")
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven("https://maven.eazytec-cloud.com/nexus/repository/maven-public/")
        maven("https://jitpack.io") {
            content {
                includeGroupByRegex("com\\.github\\.HaoZai000.*")
            }
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "nanxinshiguang-ohos-bridge"
