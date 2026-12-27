<picture>
  <source media="(prefers-color-scheme: light)" srcset="art/readme/hero-light.svg">
  <img src="art/readme/hero-dark.svg" width="100%" alt="KiteQR, a barcode library for Kotlin Multiplatform. The pixels of an owl fly apart and land as a QR code, an Aztec code, a Data Matrix code, a PDF417 code and an EAN-13 barcode.">
</picture>

KiteQR is a barcode library for Kotlin Multiplatform. It scans barcodes in images and generates new ones, all from common code.

It is a Kotlin port of [ZXing](https://github.com/zxing/zxing) and keeps the class and method names of ZXing. The only dependency is `kotlin-stdlib`.

[Documentation](https://yuroyami.github.io/KiteQR/) · [API reference](https://yuroyami.github.io/KiteQR/api/) · [Changelog](CHANGELOG.md)

## Install

```kotlin
commonMain.dependencies {
    implementation("io.github.yuroyami:kiteqr:0.2.0")
}
```

You need Kotlin 2.5.0 or newer with Gradle, or Kotlin Toolchain 0.15.0 or newer. For an older Android or JVM project, see [Getting started](docs/getting-started.md).

## Generate a QR code

```kotlin
val code = Qr.encode("https://example.com")

val svg = code.toSvg()
val png = code.toPng(scale = 8)
```

`svg` is a `String` and `png` is a `ByteArray`. For Aztec, EAN-13 and the other formats, use [`MultiFormatWriter`](docs/generating.md#other-barcode-formats).

## Scan a QR code

```kotlin
val image = decodePng(bytes).toLuminanceSource()

val text = Qr.decode(image).getText()
```

`Qr.decode` throws a `ReaderException` when it cannot find or read a code. The [scanning guide](docs/scanning.md) covers camera frames, other image types and other barcode formats.

## Show it in Compose

Add `io.github.yuroyami:kiteqr-compose:0.2.0`, then:

```kotlin
QrCode(code, Modifier.size(240.dp))
```

## Formats

| | |
| --- | --- |
| **Scan and generate** | QR Code, Aztec, Data Matrix, PDF417, Code 128, Code 93, Code 39, Codabar, ITF, EAN-13, EAN-8, UPC-A, UPC-E |
| **Scan only** | MaxiCode, GS1 DataBar, GS1 DataBar Expanded |

## Good to know

- **No live camera test yet.** KiteQR is tested on the 2,403 test files of ZXing, which include blurred and skewed photos. Try it with your own camera before you depend on it.
- **Some targets only compile.** No test runs on tvOS, watchOS or real phones. The [platforms page](docs/platforms.md) lists what runs where.
- **The API can still change.** 0.2.0 is not a stable version.

## More

- [Generate codes](docs/generating.md): error correction, margins and other formats
- [Scan codes](docs/scanning.md): several codes in one image, and typed results such as Wi-Fi or contacts
- [SVG and PNG](docs/rendering.md): colors, size and the empty border
- [Compose](docs/compose.md): draw a code yourself, or make an `ImageBitmap`
- [Differences from ZXing](docs/compatibility.md)
- [Build and test KiteQR](CONTRIBUTING.md)

## License

Apache-2.0. KiteQR is a derivative work of ZXing, which is also Apache-2.0. See [NOTICE](NOTICE).

<sub>AI tools wrote much of the code, tests and documentation in this project, under the direction and review of its author.</sub>
