# KiteQR

**One pure-Kotlin barcode engine for Kotlin Multiplatform.** Scan, decode, generate and render QR — and the rest of the ZXing symbologies — from `commonMain`, with the exact same code on every target.

KiteQR is a from-scratch Kotlin port of [ZXing](https://github.com/zxing/zxing)'s `core`. No platform barcode API underneath, no `expect`/`actual`, no JNI — just `kotlin-stdlib`.

```kotlin
val matrix = Qr.encode("https://github.com/yuroyami/KiteQR")
val svg    = matrix.toSvg()
val png    = matrix.toPng(scale = 8)

val result = Qr.decode(RGBLuminanceSource(w, h, pixels))
println(result.text)
```

## Modules

| Artifact | What it gives you |
|---|---|
| `io.github.yuroyami:kiteqr` | The engine: scan, decode, encode, and SVG + PNG rendering. Pure common, `kotlin-stdlib` only. |
| `io.github.yuroyami:kiteqr-compose` | Compose Multiplatform binding: `DrawScope` drawing, `ImageBitmap`, the `QrCode` composable. |

## Guides

- [Getting started](getting-started.md)
- [Generating codes](generating.md)
- [Scanning & decoding](scanning.md)
- [Rendering](rendering.md)
- [Compose binding](compose.md)
- [Supported platforms](platforms.md)

## Licence

Apache-2.0, derived from ZXing (Apache-2.0). See `NOTICE` for attribution.
