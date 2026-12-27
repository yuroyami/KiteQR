# Getting started

## Add the dependency

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.yuroyami:kiteqr:0.2.0")
            // optional, for drawing onto Compose surfaces:
            // implementation("io.github.yuroyami:kiteqr-compose:0.2.0")
        }
    }
}
```

A multiplatform project needs Kotlin 2.5.0 or newer with Gradle, or Kotlin
Toolchain 0.15.0 or newer. Older versions cannot read the Kotlin Archive format
(KAR) of these libraries.

The core has a single transitive dependency, `kotlin-stdlib`. It also works in a
plain Android or JVM project. Add it to your normal `dependencies { }` block.
If such a project uses an older Kotlin version, depend on `kiteqr-android` or
`kiteqr-jvm` directly. On the JVM, KiteQR needs Java 11 or newer.

With the Kotlin Toolchain, in `module.yaml`:

```yaml
dependencies:
  - io.github.yuroyami:kiteqr:0.2.0
  # Optional Compose Multiplatform binding.
  - io.github.yuroyami:kiteqr-compose:0.2.0
```

If you come from 0.1.0, read the
[changelog](https://github.com/yuroyami/KiteQR/blob/main/CHANGELOG.md) first: some
results and exceptions are different.

## Generate a QR code

```kotlin
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel
import io.github.yuroyami.kiteqr.render.toPng
import io.github.yuroyami.kiteqr.render.toSvg

val matrix = Qr.encode(
    contents = "WIFI:T:WPA;S:MyNetwork;P:hunter2;;",
    ecLevel = ErrorCorrectionLevel.Q,
)

val svg: String    = matrix.toSvg()              // vector
val png: ByteArray = matrix.toPng(scale = 8)     // raster bytes
```

`toSvg` and `toPng` are extensions in `io.github.yuroyami.kiteqr.render`. That
is a different package from `Qr`, so they need their own imports.

## Scan a QR code

Feed the decoder a `LuminanceSource`. From a packed ARGB image:

```kotlin
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.RGBLuminanceSource

val text: String? = Qr.decode(RGBLuminanceSource(width, height, argbPixels)).getText()
println(text)
```

`Result.getText()` returns `String?`, not `String`.

From a camera frame (YUV), use `PlanarYUVLuminanceSource`. To scan every
supported barcode format at once, use the multi-format reader instead of `Qr`.

## Next

- [Generating codes](generating.md): modes, ECI charsets, versions, masks.
- [Rendering](rendering.md): SVG and PNG options, colors, quiet zone.
- [Compose binding](compose.md): the `QrCode` composable.
