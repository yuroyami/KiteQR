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

## A single QR

```kotlin
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.RGBLuminanceSource

val result = Qr.decode(RGBLuminanceSource(width, height, argb))
println(result.getText())
```

`getText()` returns `String?`, and so do most accessors of `Result`:
`getRawBytes()`, `getResultPoints()`, `getBarcodeFormat()` and
`getResultMetadata()` can all be null.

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

### Supported formats

| Format | Scan | Generate |
|---|---|---|
| `QR_CODE`, `AZTEC`, `DATA_MATRIX`, `PDF_417` | yes | yes |
| `CODE_128`, `CODE_93`, `CODE_39`, `CODABAR`, `ITF` | yes | yes |
| `EAN_13`, `EAN_8`, `UPC_A`, `UPC_E` | yes | yes |
| `MAXICODE`, `RSS_14`, `RSS_EXPANDED` | yes | no |

`RSS_14` and `RSS_EXPANDED` are the ZXing names of GS1 DataBar and GS1 DataBar
Expanded. `UPC_EAN_EXTENSION` is not a format to ask for: the 2 or 5 extra digits
next to a UPC or EAN code come as `ResultMetadataType.UPC_EAN_EXTENSION` of that
code's result.

### Character sets

A barcode names its character set with an ECI code (Extended Channel
Interpretation). KiteQR covers 27 `CharacterSetECI` entries: the fifteen ISO-8859
variants, four windows-125x, Cp437, US-ASCII, UTF-8, UTF-16BE, Shift_JIS, GB18030,
Big5 and EUC-KR. The tables ship inside the library, so they work on every target.

## Structured results

`ResultParser.parseResult(result)` turns a decoded string into a typed
`ParsedResult`: URL, Wi-Fi, vCard, geo, calendar event, email, SMS, product
code, and more.

> Calendar events written in **local** time (no trailing `Z`) are interpreted as
> UTC, because common Kotlin has no host timezone. See
> [Differences from ZXing](compatibility.md).
