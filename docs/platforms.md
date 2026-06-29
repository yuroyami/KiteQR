# Supported platforms

The `:kiteqr` engine is **100% common Kotlin** (`kotlin-stdlib` only, no
`expect`/`actual`, no `java.*`, no native binaries), so it compiles for every
target Kotlin ships:

| Tier | Targets |
|---|---|
| JVM | `jvm`, Android (`minSdk 21`) |
| Apple | `iosArm64`, `iosSimulatorArm64`, `iosX64`, `macosArm64`, `tvos*`, `watchos*` |
| Native | `linuxX64`, `linuxArm64`, `mingwX64`, `androidNative*` |
| Web | `js(IR)` (browser + node), `wasmJs`, `wasmWasi` |

The same scanning, encoding and SVG/PNG rendering code runs unchanged on all of
them — when a symbol decodes wrong, it is one bug in one place.

## What needs a platform

Only drawing onto a screen. That lives in the opt-in
[`:kiteqr-compose`](compose.md) binding (Compose Multiplatform: Android, iOS,
desktop JVM, macOS, JS, Wasm). The core never depends on it.

> Cross-target compilation is verified on JVM and via
> `compileCommonMainKotlinMetadata`; full per-target binaries are wired in the
> Gradle build but may need the relevant Kotlin/Native toolchains on first build.
