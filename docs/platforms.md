# Supported platforms

The `:kiteqr` engine is pure common Kotlin. It uses `kotlin-stdlib` only, with
no `expect`/`actual`, no `java.*` and no native binaries. The same code compiles
and runs on every target below.

`:kiteqr-compose` builds for fewer of them. It supports only the targets that
Compose Multiplatform supports, and its Android `minSdk` is 24 rather than 21.
Mismatched target sets are the most common cause of a failed first build, so
check both columns.

| Target | `:kiteqr` | `:kiteqr-compose` |
|---|---|---|
| `android` | minSdk 21 | minSdk 24 |
| `jvm` | Java 11 (0.1.0: Java 21) | Java 11 (0.1.0: Java 21) |
| `iosArm64`, `iosSimulatorArm64` | yes | yes |
| `iosX64` | yes | no |
| `macosArm64` | yes | yes |
| `tvosArm64`, `tvosSimulatorArm64` | yes | no |
| `watchosArm64`, `watchosSimulatorArm64`, `watchosDeviceArm64` | yes | no |
| `linuxX64`, `linuxArm64`, `mingwX64` | yes | no |
| `androidNativeArm32`, `androidNativeArm64`, `androidNativeX86`, `androidNativeX64` | yes | no |
| `js` | browser + Node | browser |
| `wasmJs` | browser + Node | browser |
| `wasmWasi` | Node | no |

The Apple targets are Arm-only apart from `iosX64`. Neither module builds `macosX64`, `tvosX64` or
`watchosX64`.

## What needs a platform

Only drawing onto a screen. That lives in the opt-in
[`:kiteqr-compose`](compose.md) binding. The core never depends on it.

## What has actually been run

Targets being declared is not the same as targets being tested. The test suite, which includes the tests
and test images of ZXing, passes on these targets:

| Targets | Images |
|---|---|
| `jvm`, `linuxX64` | all |
| `js` and `wasmJs` in Node | a selection of 80 |
| `wasmWasi`, `wasmJs` in a browser | none, these targets cannot read files |

The test workflow is set up to run macOS and Windows with all images, and the iOS simulator with the
selection. The other targets compile, but no test runs on them.
