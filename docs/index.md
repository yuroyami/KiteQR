# KiteQR

A Kotlin Multiplatform port of ZXing's `core`: scan, decode, generate and render
barcodes from `commonMain`, with no platform code underneath.

KiteQR translates all 239 classes of [ZXing](https://github.com/zxing/zxing)'s
`core` into common Kotlin. No platform barcode API underneath, no
`expect`/`actual`, no JNI — just `kotlin-stdlib`.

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

Neither artifact is published yet. Build them with
`./gradlew publishToMavenLocal` — see [Getting started](getting-started.md).

| Artifact | What it gives you |
|---|---|
| `io.github.yuroyami:kiteqr` | The engine — scan, decode, encode, and SVG + PNG rendering. Pure common, `kotlin-stdlib` only. 22 targets. |
| `io.github.yuroyami:kiteqr-compose` | Compose Multiplatform binding — `DrawScope` drawing, `ImageBitmap`, the `QrCode` composable. 7 targets, Android minSdk 24. |

## Guides

- [Getting started](getting-started.md)
- [Generating codes](generating.md)
- [Scanning & decoding](scanning.md)
- [Rendering](rendering.md)
- [Compose binding](compose.md)
- [Supported platforms](platforms.md)
- [Compatibility with ZXing](compatibility.md)

## Licence

Apache-2.0, derived from ZXing (Apache-2.0). See `NOTICE` for attribution.
