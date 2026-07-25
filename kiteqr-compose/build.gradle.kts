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
        // 37, not 36: Compose Multiplatform 1.12.x pulls androidx.compose
        // 1.12.0-beta02, whose AAR metadata requires consumers to compile against
        // API 37. minSdk is unaffected — this is only the compile-time API level.
        compileSdk = 37
        minSdk = 24
    }

    jvm()

    // Every target Compose Multiplatform itself ships for.
    // (No iosX64 / macosX64 — CMP 1.12.0-beta02 publishes no Intel-Apple
    // variants.)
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
            // `api`, not `implementation`: these types appear in this module's
            // PUBLIC signatures, so consumers need them on their compile
            // classpath. `implementation` maps to runtime scope in the POM,
            // which left anyone depending on kiteqr-compose alone unable to
            // resolve BitMatrix, Modifier, Color, ImageBitmap or DrawScope.
            api(projects.kiteqr)          // BitMatrix — QrCode(), drawQrCode(), toImageBitmap()
            api(libs.compose.runtime)     // @Composable on QrCode()
            api(libs.compose.ui)          // Modifier, Color, ImageBitmap, DrawScope
            // Only used inside function bodies (foundation's Canvas), so it
            // stays off the consumer's compile classpath.
            implementation(libs.compose.foundation)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

