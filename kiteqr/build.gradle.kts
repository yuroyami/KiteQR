import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.vanniktech.publish)
    alias(libs.plugins.dokka)
}

/*
 * :kiteqr is the pure-Kotlin library — a from-scratch port of ZXing's `core`
 * into common Kotlin. NO external runtime deps; only kotlin-stdlib is on the
 * classpath. Tests use kotlin-test. Compose lives in :kiteqr-compose.
 *
 * The engine is 100% common Kotlin (no expect/actual, no cinterop, no JNI),
 * so it compiles for every target Kotlin supports — every target is on.
 */
kotlin {
    jvmToolchain(21)

    android {
        namespace = "io.github.yuroyami.kiteqr"
        compileSdk = 36
        minSdk = 21
    }

    jvm()

    // Apple — iOS keeps XCFramework binaries for direct Xcode embedding.
    listOf(
        iosSimulatorArm64(),
        iosArm64(),
        iosX64(),
    ).forEach { target ->
        target.binaries.framework {
            baseName = "KiteQR"
            isStatic = false
        }
    }
    macosArm64()
    tvosArm64()
    tvosSimulatorArm64()
    watchosArm32()
    watchosArm64()
    watchosSimulatorArm64()
    watchosDeviceArm64()

    // Native desktop / server
    linuxX64()
    linuxArm64()
    mingwX64()

    // Android NDK
    androidNativeArm32()
    androidNativeArm64()
    androidNativeX86()
    androidNativeX64()

    // Web
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    js(IR) {
        browser()
        nodejs()
        binaries.library()
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        nodejs()
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmWasi {
        nodejs()
    }

    sourceSets {
        all {
            languageSettings {
                optIn("kotlin.RequiresOptIn")
                optIn("kotlin.experimental.ExperimentalNativeApi")
            }
        }

        commonMain.dependencies {
            // Intentionally empty. KiteQR core depends on kotlin-stdlib only.
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// Publishing is configured by the vanniktech plugin from gradle.properties:
// shared coordinates/POM/signing in the root gradle.properties, this module's
// POM_NAME + POM_DESCRIPTION in kiteqr/gradle.properties.

