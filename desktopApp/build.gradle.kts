import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    sourceSets {
        jvmMain.dependencies {
            implementation(project(":ui-shared"))
            implementation(libs.compose.ui)
            implementation(libs.compose.foundation)
            implementation(libs.kotlinx.coroutines.swing)
        }
    }
}

compose.desktop {
    application {
        jvmArgs += listOf("--enable-native-access=ALL-UNNAMED")
        mainClass = "com.wild0408.nanxinshiguang.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Dmg, TargetFormat.Deb)
            packageName = "NanxinShiguang"
            packageVersion = project.findProperty("nanxin.versionName") as String
            description = "NanxinShiguang - NUIST Schedule and Campus Services"
            vendor = "wild0408"
            modules(
                "java.desktop",
                "java.instrument",
                "java.logging",
                "java.management",
                "java.naming",
                "java.net.http",
                "java.prefs",
                "java.security.jgss",
                "java.sql",
                "jdk.crypto.cryptoki",
                "jdk.crypto.ec",
                "jdk.unsupported",
            )

            windows {
                iconFile.set(project.file("src/jvmMain/resources/icon.ico"))
                menuGroup = "NanxinShiguang"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                upgradeUuid = "8f4b2c1a-7d3e-4e92-a8c1-040820260001"
            }

            macOS {
                bundleID = "com.wild0408.nanxinshiguang.desktop"
            }

            linux {
                iconFile.set(project.file("src/jvmMain/resources/icon.png"))
                menuGroup = "Education;Utility;"
                shortcut = true
            }
        }
    }
}
