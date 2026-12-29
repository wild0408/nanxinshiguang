buildscript {
    repositories {
        mavenCentral()
        google()
    }
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:${libs.versions.kotlin.get()}")
    }
}

plugins {
    `java-gradle-plugin`
}

apply(plugin = "org.jetbrains.kotlin.jvm")

dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-gradle-plugin:${libs.versions.kotlin.get()}")
    compileOnly("com.android.tools.build:gradle:${libs.versions.agp.get()}")
    compileOnly("org.jetbrains.compose:compose-gradle-plugin:${libs.versions.composeMultiplatform.get()}")
}

gradlePlugin {
    plugins {
        register("nanxinKmpLibrary") {
            id = "nanxin.kmp.library"
            implementationClass = "NanxinKmpLibraryConventionPlugin"
        }
        register("nanxinCmpLibrary") {
            id = "nanxin.cmp.library"
            implementationClass = "NanxinCmpLibraryConventionPlugin"
        }
    }
}
