# KiteQR

A Kotlin Multiplatform port of ZXing's `core`: scan, decode, generate and render
barcodes from `commonMain`, with no platform code underneath.

[![Maven Central](https://img.shields.io/maven-central/v/io.github.yuroyami/kiteqr)](https://central.sonatype.com/artifact/io.github.yuroyami/kiteqr)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

## What you get

ZXing is the reference barcode implementation and it is written in Java, so a
Kotlin Multiplatform project normally binds a different engine on each target.
KiteQR is ZXing's `core` module translated class-for-class into common Kotlin —
all 239 classes, including the readers, the writers, the Reed–Solomon math, the
detectors and the ECI layer. There is no `expect`/`actual`, no `import java.*`,
and nothing on the classpath but `kotlin-stdlib`. The character-set layer is the
one part that is not a translation, because common Kotlin has no
`java.nio.charset`; KiteQR carries its own generated tables instead, checked
byte-for-byte against the JVM's.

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

Nothing is published yet. There is no `io.github.yuroyami:kiteqr` on Maven
Central, and the coordinates below only resolve after you build this repository
and install it locally:

```
./gradlew publishToMavenLocal
```

Then add `mavenLocal()` to your repositories and:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.yuroyami:kiteqr:0.1.0")
            // Optional Compose Multiplatform binding.
            implementation("io.github.yuroyami:kiteqr-compose:0.1.0")
        }
    }
}
```

The core's only dependency is `kotlin-stdlib`. It works in a plain Android or
JVM project as well — you do not have to be using Kotlin Multiplatform.

## Two API shapes

`Qr` is a two-function QR-only facade with Kotlin default arguments. Everything
else is ZXing's Java-shaped API carried over unchanged: `getText()`,
`getWidth()`, and raw `Map<EncodeHintType, *>` hint bags instead of named
parameters.

The two also disagree about what a `BitMatrix` is. `Qr.encode` returns a tight
matrix — one cell per module, no quiet zone, no scaling. `MultiFormatWriter.encode`
returns a matrix already scaled to the width and height you asked for, with a
margin. Same type, different contract. The render extensions below assume the
tight form, so pass `quietZone = 0` when you hand them a writer's output or you
get a margin around a margin.

## What it does

### Generate a QR code

```kotlin
val matrix = Qr.encode(
    contents = "https://example.com",
    ecLevel = ErrorCorrectionLevel.Q,   // L < M < Q < H redundancy
    characterSet = "Shift_JIS",         // forces an ECI; null to let the encoder decide
    version = null,                     // pin 1..40, or null to auto-size
)
```

Those four parameters are the whole facade. Anything else — a fixed mask
pattern (`EncodeHintType.QR_MASK_PATTERN`), a GS1 payload
(`EncodeHintType.GS1_FORMAT`), or the byte-mode minimal-encoding optimiser
(`EncodeHintType.QR_COMPACT`) — means dropping to `QRCodeWriter` or `Encoder`
and building the hint map yourself. In particular the minimal encoder is off
unless you set `QR_COMPACT`; `Qr.encode` never sets it, so it uses ZXing's
ordinary mode chooser.

Numeric, alphanumeric, byte and Kanji modes all work. Kanji goes through the
generated Shift_JIS table and round-trips in the test suite.

### Generate any other symbology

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
`Qr.decode` is the shorthand for the QR-only case and throws
`NotFoundException` when it finds nothing.

`ResultParser.parseResult(result)` turns the decoded string into a typed
`ParsedResult` — URL, Wi-Fi, vCard, geo, calendar, email, SMS and the rest.
`QRCodeMultiReader` and `GenericMultipleBarcodeReader` read several codes from
one image.

### Render to SVG or PNG

```kotlin
val svg = matrix.toSvg(moduleSize = 10, quietZone = 4, dark = "#101418", light = "#FFFFFF")
val png = matrix.toPng(scale = 8, quietZone = 4, dark = 0x101418, light = 0xFFFFFF)
```

`toSvg` emits the whole symbol as one `<path>` with `shape-rendering="crispEdges"`.
`toPng` writes 8-bit truecolour PNG through KiteQR's own encoder. Both are
common code with no platform behind them. Pass `light = null` to `toSvg` for a
transparent background.

### Draw in Compose

`kiteqr-compose` adds three things: a `QrCode` composable, a
`DrawScope.drawQrCode` extension, and `BitMatrix.toImageBitmap`.

```kotlin
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.yuroyami.kiteqr.compose.QrCode

QrCode(matrix, modifier = Modifier.size(240.dp), dark = Color.Black, light = Color.White, quietZone = 4)
```

Those five parameters are the whole composable. It fills the modifier's bounds,
stays square and centred, and merges adjacent dark modules into horizontal runs
so there are no anti-aliasing seams.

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
| `UPC_EAN_EXTENSION` | yes | no |

The four read-only formats have no writer upstream either; that is ZXing's
shape, not a gap in the port.

The ECI layer covers 27 `CharacterSetECI` entries: the fifteen ISO-8859
variants, four windows-125x, Cp437, US-ASCII, UTF-8, UTF-16BE, Shift_JIS,
GB18030, Big5 and EUC-KR.

## Targets

The two artifacts do not build for the same set. `kiteqr-compose` covers the
targets Compose Multiplatform itself ships for, which is a subset, and its
Android minSdk is higher.

| Target | `kiteqr` | `kiteqr-compose` |
| --- | --- | --- |
| `androidTarget` | minSdk 21 | minSdk 24 |
| `jvm` | yes | yes |
| `iosArm64`, `iosSimulatorArm64` | yes | yes |
| `iosX64` | yes | no |
| `macosArm64` | yes | yes |
| `tvosArm64`, `tvosSimulatorArm64` | yes | no |
| `watchosArm32`, `watchosArm64`, `watchosSimulatorArm64`, `watchosDeviceArm64` | yes | no |
| `linuxX64`, `linuxArm64`, `mingwX64` | yes | no |
| `androidNativeArm32`, `androidNativeArm64`, `androidNativeX86`, `androidNativeX64` | yes | no |
| `js(IR)` | browser + Node | browser |
| `wasmJs` | browser + Node | browser |
| `wasmWasi` | Node | no |

That is 22 targets for `kiteqr` and 7 for `kiteqr-compose`. Neither builds
`macosX64`, `tvosX64` or `watchosX64`.

## Limits

### The detector has never seen a photograph

There are 22 tests over about 43,800 lines of code. Every decode test encodes a
matrix, renders it with this library, and reads it straight back —
pixel-perfect, axis-aligned, evenly lit. None of ZXing's 146 test classes were
ported, and none of its 2,426-file photographic blackbox corpus. So
`FinderPatternFinder`, `AlignmentPatternFinder`, `WhiteRectangleDetector`,
`PerspectiveTransform` and `HybridBinarizer` have never been run against a
camera frame, a skewed symbol, a blurred one or a damaged one. The code is a
faithful translation of upstream, but all that has been demonstrated is that it
compiles and handles the clean case. This is the largest correctness risk in the
project, and it is the reason to test KiteQR against your own inputs before
shipping.

### Only the JVM has been run

22 targets are declared and the metadata compiles, but no test has been executed
on Native, JS, Wasm or Android in this tree. The only GitHub Actions workflow
builds and deploys the documentation; nothing runs the test suite on a push, on
any target.

### Smaller things

- Every `Result` accessor is nullable: `getText()`, `getRawBytes()`,
  `getResultPoints()`, `getBarcodeFormat()` and `getResultMetadata()` all return
  a nullable type.
- `PDF417HighLevelEncoderTestAdapter` is a public object in `commonMain` whose
  own KDoc says it exists solely for unit tests. It will ship in the published
  API until it is made `internal`.
- Calendar events written in local time (no trailing `Z`) are read as UTC,
  because common Kotlin has no host timezone, and
  `CalendarParsedResult.getDisplayResult()` renders a fixed `yyyy-MM-dd HH:mm:ss`
  instead of a locale-aware format. See
  [docs/compatibility.md](docs/compatibility.md).
- 0.1.0 is not a stable API. There is no ABI guard on this repository yet.

## Documentation

The guides live in [`docs/`](docs/):
[getting started](docs/getting-started.md),
[generating](docs/generating.md),
[scanning](docs/scanning.md),
[rendering](docs/rendering.md),
[Compose](docs/compose.md),
[platforms](docs/platforms.md),
[ZXing compatibility](docs/compatibility.md).

Build the generated API reference locally with `./gradlew dokkaGenerate`; it
lands in `build/dokka/html`.

## License

Apache-2.0. KiteQR is a derivative work of
[ZXing](https://github.com/zxing/zxing), also Apache-2.0. Each ported file keeps
its upstream header and a pointer to its origin; see [NOTICE](NOTICE) for full
attribution.

Part of the Kite family: [KiteCore](https://github.com/yuroyami/KiteCore),
[KitePDF](https://github.com/yuroyami/KitePDF),
[KiteImage](https://github.com/yuroyami/KiteImage).
