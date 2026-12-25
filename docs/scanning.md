# Scanning and decoding

Decoding works from any `LuminanceSource`. KiteQR ships several:

- `RGBLuminanceSource(width, height, argbPixels)` takes a still image, an `IntArray` of ARGB.
- `PlanarYUVLuminanceSource(...)` takes camera preview frames (YUV), with cropping.
- `GrayscaleLuminanceSource(...)` takes luminance bytes you already have.
- `InvertedLuminanceSource(...)` wraps another source and flips its luminance.
- `LuminanceSource` is an abstract class. Subclass it for anything else.

## A PNG file

```kotlin
import io.github.yuroyami.kiteqr.render.decodePng
import io.github.yuroyami.kiteqr.render.toLuminanceSource

val source = decodePng(pngBytes).toLuminanceSource()
```

`decodePng` reads every kind of PNG file on every target, with no image library.
Transparent pixels count as white. A file that is not a PNG, or is truncated or
damaged, throws `IllegalArgumentException`. For JPEG and other formats, decode the
image with your platform and pass its pixels to `RGBLuminanceSource`.

> Not in 0.1.0. `decodePng` is on `main` and comes with the next release.

## A single QR

```kotlin
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.RGBLuminanceSource

val result = Qr.decode(RGBLuminanceSource(width, height, argb))
println(result.getText())
```

`Qr.decode` wraps the source in a `HybridBinarizer` and runs the QR reader with
`TRY_HARDER`. Catch `ReaderException`, the parent of everything it throws:
`NotFoundException` if nothing is found, `ChecksumException` or `FormatException`
if a code is found but too damaged to read.

## Other barcode formats

```kotlin
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.MultiFormatReader
import io.github.yuroyami.kiteqr.common.HybridBinarizer

val bitmap = BinaryBitmap(HybridBinarizer(source))
val result = MultiFormatReader().decode(bitmap)
println("${result.getBarcodeFormat()}: ${result.getText()}")
```

To restrict which formats are tried (faster), pass `DecodeHintType.POSSIBLE_FORMATS`.
For several codes in one image, use `GenericMultipleBarcodeReader` or, for QR,
`QRCodeMultiReader`.

## Structured results

`ResultParser.parseResult(result)` turns a decoded string into a typed
`ParsedResult`: URL, Wi-Fi, vCard, geo, calendar event, email, SMS, product
code, and more.

> Calendar events written in **local** time (no trailing `Z`) are interpreted as
> UTC, because common Kotlin has no host timezone. See
> [Differences from ZXing](compatibility.md).
