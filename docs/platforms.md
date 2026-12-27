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
| `jvm` | Java 11 | Java 11 |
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
| `jvm`, `linuxX64`, `macosArm64`, `mingwX64` | all |
| `js` and `wasmJs` in Node, `iosSimulatorArm64` | a selection of 80 |
| `wasmWasi`, `wasmJs` in a browser | none, these targets cannot read files |

The images are the 2,403 test files of ZXing. They include photos of skewed, blurred and badly lit symbols. ZXing does
not read every one of them, and neither does KiteQR. No test uses live camera frames.

The test workflow runs them on every push. The other targets compile, but no test runs on them.
