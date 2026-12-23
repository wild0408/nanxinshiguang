pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        // NexioUI / SoftGlass 上游 maven-repo 分支（含 android / jvm / iosArm64 / iosSimulatorArm64 全变体；
        // 该仓库无 maven-metadata.xml，必须使用固定版本，勿用动态版本）。
        // raw GitHub 置于首位：jsDelivr 对部分 jar 制品返回 403，仅作备用镜像。
        maven("https://raw.githubusercontent.com/HaoZai000/NexioUI/maven-repo") {
            content {
                includeGroup("com.github.HaoZai000.NexioUI")
                includeGroup("com.github.HaoZai000.SoftGlass")
            }
        }
        maven("https://cdn.jsdelivr.net/gh/HaoZai000/NexioUI@maven-repo") {
            content {
                includeGroup("com.github.HaoZai000.NexioUI")
                includeGroup("com.github.HaoZai000.SoftGlass")
            }
        }
        maven("https://jitpack.io") {
            content {
                includeGroupByRegex("com\\.github\\.HaoZai000.*")
            }
        }
    }
}

rootProject.name = "nanxinshiguang"

include(":shared")
include(":ui-shared")
include(":desktopApp")
include(":app")
