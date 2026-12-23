pluginManagement {
    repositories {
        mavenCentral()
        google()
        gradlePluginPortal()
        // 接入鸿蒙 ohosArm64 Kotlin/ovCompose 工具链时，在此追加对应 Maven 仓库
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        google()
        maven("https://jitpack.io") {
            content {
                includeGroupByRegex("com\\.github\\.HaoZai000.*")
            }
        }
    }
}

rootProject.name = "nanxinshiguang-ohos-bridge"
