# KiteQR

[![Maven Central](https://img.shields.io/badge/Maven%20Central-0.1.0-blue)](https://central.sonatype.com/namespace/io.github.yuroyami)
[![Docs](https://img.shields.io/badge/docs-yuroyami.github.io-1f6feb)](https://yuroyami.github.io/KiteQR/)
![status](https://img.shields.io/badge/status-pre--1.0-orange)
![kotlin](https://img.shields.io/badge/Kotlin-2.4.0-7F52FF?logo=kotlin&logoColor=white)
![license](https://img.shields.io/badge/license-Apache--2.0-blue)

**One pure-Kotlin barcode engine for Kotlin Multiplatform. Scan, decode, generate and render QR — and the rest of the ZXing symbologies — from `commonMain`, with the exact same code on every target.**

> ## 📖 [Read the documentation →](https://yuroyami.github.io/KiteQR/)
> Getting started, guides, recipes, and the full API reference.

KiteQR is a from-scratch Kotlin port of [ZXing](https://github.com/zxing/zxing)'s `core`: the readers, the writers, the Reed–Solomon math, the detectors, the ECI/charset layer — translated line-for-line into pure common Kotlin. You call it from common code and it runs unchanged on Android, iOS, desktop (JVM), the web (JS / Wasm) and Kotlin/Native. There is no platform barcode API underneath, no `expect`/`actual`, no JNI.

```kotlin
// commonMain. Nothing platform-specific. This runs everywhere Kotlin runs.

// generate
val matrix = Qr.encode("https://github.com/yuroyami/KiteQR", ecLevel = ErrorCorrectionLevel.M)

// render — pure common, no UI framework needed
val svg: String     = matrix.toSvg()          // true vector
val png: ByteArray  = matrix.toPng(scale = 8) // raster bytes

// scan — feed it luminance and get the text back
val result = Qr.decode(RGBLuminanceSource(width, height, pixels))
println(result.text)   // "https://github.com/yuroyami/KiteQR"
```

## Why KiteQR

Almost every Kotlin / KMP "QR library" is a thin `expect`/`actual` wrapper: ZXing-Android-Embedded or MLKit on Android, an `AVCaptureMetadataOutput` / CoreImage detector on iOS, a JS library in the browser. You inherit four engines, four feature sets and four sets of bugs that never quite line up — and most can only *scan*, or only *generate*, never both with the same options.

KiteQR is the opposite: a **single standalone engine, 100% common Kotlin**, zero `expect`/`actual` in the core. Decode and encode behave identically on every target because it is literally the same code. When a tricky symbol misreads, it is one bug in one place, and it is ours to fix.

Drawing to a screen is the only thing that needs a platform — and KiteQR keeps that cleanly separate (see [Rendering](#rendering)), so the engine stays pure and portable.

## Install

The engine is one dependency. Add it to `commonMain`:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.yuroyami:kiteqr:0.1.0")
        }
    }
}
```

That covers scanning, decoding, encoding, and **vector (SVG) + raster (PNG) rendering** on every Kotlin target. Its only dependency is `kotlin-stdlib`.

Not using KMP? The same artifact works in a plain Android or JVM project — add `io.github.yuroyami:kiteqr:0.1.0` to your normal `dependencies { }`.

Drawing onto a Compose surface is opt-in:

```kotlin
implementation("io.github.yuroyami:kiteqr-compose:0.1.0")
```

## What it does

### Generate

- **QR codes** with full control: error-correction level (L/M/Q/H), version, mask, ECI charset, quiet zone.
- **Numeric, alphanumeric, byte and Kanji** modes, with the minimal-encoding optimiser ported from ZXing — including **Shift_JIS Kanji** and the full **ECI charset family** (ISO-8859-x, windows-125x, UTF-8, Shift_JIS, GB18030, Big5, EUC-KR …).
- The other ZXing writers come along for the ride: **Aztec, Data Matrix, PDF417** and the 1D families (EAN/UPC, Code 39/93/128, ITF, Codabar …).

### Scan / decode

- Decode from any luminance source: `RGBLuminanceSource`, `PlanarYUVLuminanceSource` (camera frames), grayscale, or your own `LuminanceSource`.
- Global-histogram and **hybrid binarizers**, perspective-correcting grid sampler, finder/alignment-pattern detection — the real ZXing detection pipeline.
- **Multi-format** reading and **multi-QR** detection in a single image.
- Structured **result parsing** (URL, Wi-Fi, vCard, geo, calendar, email …).

### Render

- **`toSvg()`** — true vector output, no platform, no rasteriser. Drop it in an `<img>`, a PDF, or print it.
- **`toPng()`** — a pure-Kotlin PNG encoder, so you get image bytes with zero native dependencies.
- **`:kiteqr-compose`** — draw straight onto a Compose `DrawScope`, get an `ImageBitmap`, or use the `QrCode` composable with custom module colours and an optional centre logo.

## Provenance & licence

KiteQR is a derivative work of ZXing, used under the **Apache License 2.0**. Each ported file keeps its upstream header and a pointer to its origin; see [`NOTICE`](NOTICE) for full attribution. KiteQR itself is Apache-2.0.
