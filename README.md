# KiteQR

Scan, decode, generate and render barcodes from `commonMain` on Kotlin
Multiplatform. The API is ZXing's, so code you already wrote for Android reads
the same here.

<sub>AI tools wrote much of the code, tests and documentation in this project, under the
direction and review of its author.</sub>

[![Maven Central](https://img.shields.io/maven-central/v/io.github.yuroyami/kiteqr)](https://central.sonatype.com/artifact/io.github.yuroyami/kiteqr)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

**[Documentation](https://yuroyami.github.io/KiteQR/)** · a guide per task, plus
the generated API reference.

## What you get

KiteQR is one library and it runs on every Kotlin Multiplatform target. There is
no `expect`/`actual`, no `import java.*`, and nothing on the classpath but
`kotlin-stdlib`. It reads and writes QR codes, Aztec, Data Matrix, PDF417 and
the 1D barcode families. It also renders a finished barcode to SVG or PNG. The
character-set tables ship inside the library, so Shift_JIS, GB18030, Big5 and
the rest work on every target.

```kotlin
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.RGBLuminanceSource
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel
import io.github.yuroyami.kiteqr.render.toPng
import io.github.yuroyami.kiteqr.render.toSvg

val matrix = Qr.encode("HELLO WORLD", ErrorCorrectionLevel.Q)

val svg: String    = matrix.toSvg()
val png: ByteArray = matrix.toPng(scale = 4)

// pixels is an IntArray of packed ARGB, w * h long.
val text: String? = Qr.decode(RGBLuminanceSource(w, h, pixels)).getText()
```

`toSvg` and `toPng` live in `io.github.yuroyami.kiteqr.render`, not alongside
`Qr`, so they need their own imports.

## Install

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.yuroyami:kiteqr:0.2.0")
            // Optional Compose Multiplatform binding.
            implementation("io.github.yuroyami:kiteqr-compose:0.2.0")
        }
    }
}
```

With the Kotlin Toolchain, in `module.yaml`:

```yaml
dependencies:
  - io.github.yuroyami:kiteqr:0.2.0
  # Optional Compose Multiplatform binding.
  - io.github.yuroyami:kiteqr-compose:0.2.0
```

A multiplatform project needs Kotlin 2.5.0 or newer with Gradle, or Kotlin
Toolchain 0.15.0 or newer. Older versions cannot read the Kotlin Archive format
(KAR) of these libraries.

The core's only dependency is `kotlin-stdlib`. It also works in a plain Android
or JVM project. If such a project uses an older Kotlin version, depend on
`kiteqr-android` or `kiteqr-jvm` directly.

On the JVM, KiteQR needs Java 11 or newer. If you come from 0.1.0, read the
[changelog](CHANGELOG.md) first: some results and exceptions are different.

## Two API shapes

KiteQR has two API shapes over the same engine, and they do not look alike.

`Qr` is a QR-only facade. It gives you two functions and Kotlin default
arguments. Every other entry point uses Java-style accessors instead:
`getText()`, `getWidth()`, and a raw `Map<EncodeHintType, *>` of hints in place
of named parameters.

The two shapes also disagree about what a `BitMatrix` holds. `Qr.encode` returns
a tight matrix: one cell per module, no quiet zone, no scaling.
`MultiFormatWriter.encode` returns a matrix already scaled towards the width and
height you asked for (a PDF417 matrix can have another size). The type is the
same, but the contract is not. The render extensions below expect the tight
form. The writers for QR, PDF417 and the 1D formats add a margin, so pass
`quietZone = 0` when you render their output, or the image ends up with two
margins. The writers for Data Matrix and Aztec add none, and the default margin
of UPC-E is too narrow for some readers. Give those a quiet zone of their own
(see [Generating codes](docs/generating.md)).

## What it does

### Generate a QR code

```kotlin
val matrix = Qr.encode(
    contents = "https://example.com",
    ecLevel = ErrorCorrectionLevel.Q,   // L < M < Q < H redundancy
    characterSet = "Shift_JIS",         // forces an ECI; null writes non-ASCII text as UTF-8
    version = null,                     // pin 1..40, or null to auto-size
)
```

Those four parameters are everything the facade offers. For anything else, use
`QRCodeWriter` or `Encoder` and build the hint map yourself. That covers a fixed
mask pattern (`EncodeHintType.QR_MASK_PATTERN`), a GS1 payload
(`EncodeHintType.GS1_FORMAT`), and the minimal encoder, which mixes modes for the
smallest symbol (`EncodeHintType.QR_COMPACT`). The minimal encoder stays off unless you set
`QR_COMPACT`. `Qr.encode` never sets it, so it uses the ordinary mode chooser.

Numeric, alphanumeric, byte and Kanji modes all work. The test suite encodes
Kanji through the generated Shift_JIS table and reads it back unchanged.

### Generate other barcode formats

```kotlin
import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.MultiFormatWriter

val ean = MultiFormatWriter().encode("9780201379624", BarcodeFormat.EAN_13, 480, 120)
val dm  = MultiFormatWriter().encode("payload", BarcodeFormat.DATA_MATRIX, 240, 240)
```

Per-format options go in the optional fifth argument, a hints map
(`EncodeHintType.MARGIN`, `ERROR_CORRECTION`, `CHARACTER_SET`, and the
format-specific ones).

### Scan an image

```kotlin
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.MultiFormatReader
import io.github.yuroyami.kiteqr.common.HybridBinarizer

val result = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)))
println("${result.getBarcodeFormat()}: ${result.getText()}")
```

`source` is any `LuminanceSource`. KiteQR ships `RGBLuminanceSource` for packed
ARGB, `GrayscaleLuminanceSource` for raw luminance bytes,
`PlanarYUVLuminanceSource` for camera frames, and `InvertedLuminanceSource`.
`LuminanceSource` is an abstract class, so subclass it for anything else.
For a PNG file, `decodePng(bytes).toLuminanceSource()` works on every target.
`Qr.decode` is the shorthand for the QR-only case. Catch `ReaderException`: it
throws `NotFoundException` when it finds nothing, and `ChecksumException` or
`FormatException` when it finds a code that is too damaged to read.

`ResultParser.parseResult(result)` turns the decoded string into a typed
`ParsedResult`: URL, Wi-Fi, vCard, geo, calendar, email, SMS and the rest.
`QRCodeMultiReader` and `GenericMultipleBarcodeReader` read several codes from
one image.

### Render to SVG or PNG

```kotlin
val svg = matrix.toSvg(moduleSize = 10, quietZone = 4, dark = "#101418", light = "#FFFFFF")
val png = matrix.toPng(scale = 8, quietZone = 4, dark = 0x101418, light = 0xFFFFFF)
```

`toSvg` emits the whole symbol as one `<path>` with `shape-rendering="crispEdges"`.
`toPng` writes 8-bit truecolor PNG through KiteQR's own encoder. Both are common
code with no platform behind them. Pass `light = null` to `toSvg` for a
transparent background.

### Draw in Compose

`kiteqr-compose` adds a `QrCode` composable, a `DrawScope.drawQrCode` extension,
and `BitMatrix.toImageBitmap`.

```kotlin
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.yuroyami.kiteqr.compose.QrCode

QrCode(matrix, modifier = Modifier.size(240.dp), dark = Color.Black, light = Color.White, quietZone = 4)
```

Those five parameters are the whole composable. It fills the modifier's bounds
and stays square and centered. It draws all dark modules as one path, so there
are no anti-aliasing seams between them.

### Pixels from KiteCanvas

`kiteqr-compose` also hands pixels to and from KiteCanvas, the Kite library for pixel
buffers. `BitMatrix.toPixelBuffer` draws a code into a `PixelBuffer` of straight ARGB
pixels, and `toImageBitmap` uses it. `PixelBuffer.toLuminanceSource` turns any buffer,
for example a camera frame or a decoded image, into the input of `Qr.decode`.

```kotlin
import io.github.yuroyami.kitecanvas.pixels.toBufferedImage
import io.github.yuroyami.kiteqr.compose.toLuminanceSource
import io.github.yuroyami.kiteqr.compose.toPixelBuffer

val pixels = matrix.toPixelBuffer(scale = 8)       // straight ARGB, 8 pixels per module
val awt = pixels.toBufferedImage()                 // JVM; KiteCanvas also has Bitmap and CGImage
val text = Qr.decode(pixels.toLuminanceSource()).getText()
```

The `kiteqr` core still depends on the Kotlin standard library only.

## Formats

| Format | Read | Write |
| --- | --- | --- |
| `QR_CODE` | yes | yes |
| `AZTEC` | yes | yes |
| `DATA_MATRIX` | yes | yes |
| `PDF_417` | yes | yes |
| `CODE_128`, `CODE_93`, `CODE_39` | yes | yes |
| `CODABAR`, `ITF` | yes | yes |
| `EAN_13`, `EAN_8`, `UPC_A`, `UPC_E` | yes | yes |
| `MAXICODE` | yes | no |
| `RSS_14`, `RSS_EXPANDED` | yes | no |

`MAXICODE`, `RSS_14` and `RSS_EXPANDED` have no encoder. `UPC_EAN_EXTENSION` is
not a format to ask for: the 2 or 5 extra digits next to a UPC or EAN code come
as `ResultMetadataType.UPC_EAN_EXTENSION` of that code's result.

A barcode names its character set with an ECI code (Extended Channel
Interpretation). KiteQR covers 27 `CharacterSetECI` entries: the fifteen
ISO-8859 variants, four windows-125x, Cp437, US-ASCII, UTF-8, UTF-16BE,
Shift_JIS, GB18030, Big5 and EUC-KR.

## Targets

The two artifacts do not build for the same set. `kiteqr-compose` supports only
the targets that Compose Multiplatform supports, and its Android minSdk is
higher.

| Target | `kiteqr` | `kiteqr-compose` |
| --- | --- | --- |
| `android` | minSdk 21 | minSdk 24 |
| `jvm` | yes | yes |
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

Neither module builds
`macosX64`, `tvosX64` or `watchosX64`.

## Limits

### No phone camera has been tested

The test suite reads the 2,403 test files of ZXing, which include photos of
skewed, blurred and badly lit symbols, and meets ZXing's own thresholds with one
[recorded exception](CONTRIBUTING.md#tests-ported-from-zxing). ZXing does not
read every one of those images, and neither does KiteQR. No test uses live camera
frames, so try KiteQR with your own images before you depend on it.

### Not every target runs every test

The JVM, linuxX64, macosArm64 and mingwX64 (Windows) pass with all images. JS and
wasmJs in Node and the iOS simulator pass with a selection of 80 images, and
wasmWasi and wasmJs in a browser pass without images. The
[test workflow](.github/workflows/test.yml) runs all of these. The other targets
compile, but no test runs on them.

### Smaller things

- Most `Result` accessors are nullable: `getText()`, `getRawBytes()`,
  `getResultPoints()`, `getBarcodeFormat()` and `getResultMetadata()` all return
  a nullable type.
- Calendar events written in local time (no trailing `Z`) are read as UTC,
  because common Kotlin has no host timezone, and
  `CalendarParsedResult.getDisplayResult()` renders a fixed `yyyy-MM-dd HH:mm:ss`
  instead of a locale-aware format. See
  [docs/compatibility.md](docs/compatibility.md).
- 0.2.0 is not a stable API. There is no ABI guard on this repository yet.

## Building

KiteQR builds with the Kotlin Toolchain (`./kotlin`), which downloads its own JDK.
Android steps need the Android SDK in `ANDROID_HOME`.

```bash
./kotlin build
```

```bash
./kotlin test -p jvm
```

The first run downloads the ZXing test images with Git. The
[test workflow](.github/workflows/test.yml) runs the tests on every push and pull
request, and [CONTRIBUTING.md](CONTRIBUTING.md) explains which target runs what.

`./kotlin test` cannot run the JS and wasmWasi tests. This script runs the JS,
wasmJs and wasmWasi tests in Node 24.4 or newer:

```bash
python3 .github/scripts/web-tests/run.py
```

`./kotlin run -m sample` opens the desktop sample. The toolchain builds klibs
only, so a script links the `KiteQR` and `KiteQRCompose` Apple frameworks:

```bash
python3 .github/scripts/apple_frameworks.py --build-type release
```

## License

Apache-2.0. KiteQR is a derivative work of
[ZXing](https://github.com/zxing/zxing), which is also Apache-2.0. See
[NOTICE](NOTICE) for full attribution.

Part of the Kite family: [KiteCore](https://github.com/yuroyami/KiteCore),
[KitePDF](https://github.com/yuroyami/KitePDF),
[KiteImage](https://github.com/yuroyami/KiteImage).
