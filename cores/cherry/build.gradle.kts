// SPDX-License-Identifier: GPL-3.0-or-later
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "works.emucore.cherry"
    compileSdk = 36

    defaultConfig {
        applicationId = "works.emucore.cherry"
        // Cherry's hosts need Android 13 (their minSdk) and Vulkan 1.3.
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    // python.zip and tools.zip are read as zips in place: storing them
    // compressed again only slows the build and the first start.
    androidResources {
        noCompress += "zip"
    }

    buildFeatures {
        aidl = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core-api"))
}

// The hosts and the packer are not versioned: build-core.ps1 takes them from
// Cherry Native's release APK.
val hostSo = file("src/main/jniLibs/arm64-v8a/libnxhost_s1.so")
tasks.named("preBuild") {
    doFirst {
        check(hostSo.exists()) { "Missing $hostSo. Run cores/cherry/build-core.ps1 first." }
    }
}
