# Getting started

## Add the dependency

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.yuroyami:kiteqr:0.1.0")
            // optional, for drawing onto Compose surfaces:
            // implementation("io.github.yuroyami:kiteqr-compose:0.1.0")
        }
    }
}
```

The core has a single transitive dependency, `kotlin-stdlib`. It works in a plain
Android or JVM project too — just add it to your normal `dependencies { }` block.

## Generate a QR code

```kotlin
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel

val matrix = Qr.encode(
    contents = "WIFI:T:WPA;S:MyNetwork;P:hunter2;;",
    ecLevel = ErrorCorrectionLevel.Q,
)

val svg: String    = matrix.toSvg()              // vector
val png: ByteArray = matrix.toPng(scale = 8)     // raster bytes
```

## Scan a QR code

Feed the decoder a `LuminanceSource`. From a packed ARGB image:

```kotlin
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.RGBLuminanceSource

val result = Qr.decode(RGBLuminanceSource(width, height, argbPixels))
println(result.text)
```

From a camera frame (YUV), use `PlanarYUVLuminanceSource`. To scan *any* supported
symbology at once, use the multi-format reader instead of `Qr`.

## Next

- [Generating codes](generating.md) — modes, ECI charsets, versions, masks.
- [Rendering](rendering.md) — SVG and PNG options, colours, quiet zone.
- [Compose binding](compose.md) — the `QrCode` composable.
