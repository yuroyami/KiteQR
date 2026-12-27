# KiteQR

KiteQR is a barcode library for Kotlin Multiplatform. It scans barcodes in
images and generates new ones, all from common code. The API is [ZXing](https://github.com/zxing/zxing)'s, so code you
already wrote for Android reads the same here.

There is no platform barcode API underneath, no `expect`/`actual`, and no JNI.
The only dependency is `kotlin-stdlib`.

```kotlin
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.RGBLuminanceSource
import io.github.yuroyami.kiteqr.render.toPng
import io.github.yuroyami.kiteqr.render.toSvg

val matrix = Qr.encode("https://github.com/yuroyami/KiteQR")
val svg    = matrix.toSvg()
val png    = matrix.toPng(scale = 8)

val text: String? = Qr.decode(RGBLuminanceSource(w, h, pixels)).getText()
```

## Modules

Both artifacts are on Maven Central. See [Getting started](getting-started.md).

| Artifact | What it gives you |
|---|---|
| `io.github.yuroyami:kiteqr` | The engine: scan, decode, encode, and SVG + PNG rendering. Pure common, `kotlin-stdlib` only. |
| `io.github.yuroyami:kiteqr-compose` | The Compose Multiplatform binding: `DrawScope` drawing, `ImageBitmap`, the `QrCode` composable. Fewer targets, Android minSdk 24. |

## Guides

- [Getting started](getting-started.md)
- [Generating codes](generating.md)
- [Scanning and decoding](scanning.md)
- [Rendering](rendering.md)
- [Compose binding](compose.md)
- [Supported platforms](platforms.md)
- [Differences from ZXing](compatibility.md)

## License

Apache-2.0, derived from ZXing (Apache-2.0). See `NOTICE` for attribution.
