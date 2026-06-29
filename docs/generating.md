# Generating codes

## QR — the easy way

```kotlin
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel

val matrix = Qr.encode(
    contents = "https://example.com",
    ecLevel = ErrorCorrectionLevel.Q,   // L < M < Q < H redundancy
    characterSet = null,                 // e.g. "UTF-8", "Shift_JIS" to force an ECI
    version = null,                      // pin 1..40, or null to auto-size
)
```

`Qr.encode` returns a tight module [`BitMatrix`]; render it with
[`toSvg()` / `toPng()`](rendering.md) or the [Compose binding](compose.md).

The numeric, alphanumeric, byte and **Kanji (Shift_JIS)** modes and the full ECI
charset family are all supported — the minimal-encoding optimiser from ZXing
picks the smallest encoding for your input.

## Any symbology

For Aztec, Data Matrix, PDF417 and the 1D families, use `MultiFormatWriter`,
which returns a ready-scaled `BitMatrix`:

```kotlin
import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.MultiFormatWriter

val ean = MultiFormatWriter().encode("9780201379624", BarcodeFormat.EAN_13, 480, 120)
val dm  = MultiFormatWriter().encode("payload", BarcodeFormat.DATA_MATRIX, 240, 240)
```

Per-format options go in the hints map (`EncodeHintType.MARGIN`,
`ERROR_CORRECTION`, `CHARACTER_SET`, …).
