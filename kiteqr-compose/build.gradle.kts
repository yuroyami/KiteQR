import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.plugin)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.vanniktech.publish)
    alias(libs.plugins.dokka)
}

/*
 * :kiteqr-compose is the optional Compose Multiplatform binding for KiteQR.
 *
 * The :kiteqr core stays pure-Kotlin-stdlib so CLI / server consumers don't
 * pull in any UI dependencies. Anything Compose-specific — drawing a BitMatrix
 * to a DrawScope, producing an ImageBitmap, the QrCode composable — lives here.
 */
kotlin {
    jvmToolchain(21)

    android {
        namespace = "io.github.yuroyami.kiteqr.compose"
        compileSdk = 36
        minSdk = 24
    }

    jvm()

    // Every target Compose Multiplatform itself ships for.
    // (No iosX64 / macosX64: CMP 1.11 publishes no Intel-Apple variants.)
    listOf(
        iosSimulatorArm64(),
        iosArm64(),
    ).forEach { target ->
        target.binaries.framework {
            baseName = "KiteQRCompose"
            isStatic = false
        }
    }
    macosArm64()

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    js(IR) {
        browser()
        binaries.library()
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }

    sourceSets {
        all {
            languageSettings {
                optIn("androidx.compose.ui.ExperimentalComposeUiApi")
                optIn("androidx.compose.foundation.ExperimentalFoundationApi")
            }
        }
        commonMain.dependencies {
            implementation(projects.kiteqr)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
