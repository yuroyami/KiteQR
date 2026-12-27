# Generating codes

## QR codes

```kotlin
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel

val matrix = Qr.encode(
    contents = "https://example.com",
    ecLevel = ErrorCorrectionLevel.Q,   // L < M < Q < H redundancy
    characterSet = null,                 // null writes non-ASCII text as UTF-8; "Shift_JIS" etc. forces an ECI
    version = null,                      // pin 1..40, or null to auto-size
)
```

`Qr.encode` returns a tight module `BitMatrix`: one cell per module, no quiet
zone, no scaling. Render it with [`toSvg()` / `toPng()`](rendering.md) or the
[Compose binding](compose.md).

Numeric, alphanumeric, byte and Kanji (Shift_JIS) modes all work, as does the
full ECI charset family. Mode selection uses the ordinary chooser.

When `characterSet` is null, ASCII text is written without an ECI, and text with
any other character is written as UTF-8 with an ECI, so nothing is lost. A name
that KiteQR does not support throws `IllegalArgumentException`. The classes
below `Qr` also throw it for such a name in `EncodeHintType.CHARACTER_SET`, but
otherwise keep ZXing's behaviour: without `EncodeHintType.CHARACTER_SET`, the
QR encoder writes ISO-8859-1 and puts `?` for every character it lacks.

## Two ways to call KiteQR

`Qr` is a small facade for QR codes only. It has two functions and Kotlin default
arguments. All other classes keep the Java style of ZXing: `getText()`,
`getWidth()`, and a map of hints in place of named parameters.

Both return a `BitMatrix`, but not the same kind:

| Call | What the matrix holds |
|---|---|
| `Qr.encode` | One cell per module. No margin, no scaling. |
| `MultiFormatWriter.encode`, `QRCodeWriter.encode` | Scaled towards the width and height that you ask for. Some formats add a margin, see [Margins and sizes](#margins-and-sizes). |

## Beyond the four parameters

Those four arguments are everything `Qr.encode` exposes. For anything else, use
`QRCodeWriter` or `Encoder` and pass an `EncodeHintType` map yourself.
`QRCodeWriter` scales the matrix and adds a margin. `Encoder` returns a `QRCode`.

| Hint | Effect |
|---|---|
| `QR_MASK_PATTERN` | Pins the mask (0..7) instead of letting the encoder score them. |
| `QR_COMPACT` | Runs `MinimalEncoder`, which mixes modes for the smallest symbol. `QRCode.getMode()` then says `BYTE`. |
| `GS1_FORMAT` | Encodes a GS1 payload. |
| `ERROR_CORRECTION` | EC level. `QRCodeWriter` defaults to `L`, where `Qr.encode` defaults to `M`. |
| `MARGIN` | Quiet zone. The unit depends on the writer, see below. |

`MARGIN` is not the same for every writer:

| Writer | `MARGIN` |
|---|---|
| QR | Modules on each side. Default 4. |
| 1D formats | Modules of both sides together: 10 gives 5 on the left and 5 on the right. |
| PDF417 | Output pixels on each side, whatever the module size. Default 30. |
| Data Matrix, Aztec | Ignored. These writers add no quiet zone. |

`MinimalEncoder` is the optimizer that searches for the smallest encoding. It
runs only when `QR_COMPACT` is set. `Qr.encode` never sets it, so the facade
does not use it.

```kotlin
import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.EncodeHintType
import io.github.yuroyami.kiteqr.qrcode.QRCodeWriter

val matrix = QRCodeWriter().encode(
    "https://example.com", BarcodeFormat.QR_CODE, 480, 480,
    mapOf(
        EncodeHintType.QR_MASK_PATTERN to 3,
        EncodeHintType.QR_COMPACT to true,
        EncodeHintType.MARGIN to 2,
    ),
)
```

Note the difference in contract. `Qr.encode` gives you a tight matrix.
`QRCodeWriter` gives you one already scaled to the requested width and height,
with a margin. Do not pass that to `toSvg()` / `toPng()` without setting
`quietZone = 0`, or you get two margins.

## Other barcode formats

For Aztec, Data Matrix, PDF417 and the 1D families, use `MultiFormatWriter`,
which returns a ready-scaled `BitMatrix`:

```kotlin
import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.MultiFormatWriter

val ean = MultiFormatWriter().encode("9780201379624", BarcodeFormat.EAN_13, 480, 120)
val dm  = MultiFormatWriter().encode("payload", BarcodeFormat.DATA_MATRIX, 240, 240)
```

### Margins and sizes

Every code needs an empty border, the quiet zone. Not every writer adds one:

| Writer | Margin in the matrix |
|---|---|
| QR, PDF417, 1D | yes, set it with `EncodeHintType.MARGIN` |
| UPC-E | about 4 modules a side by default, too narrow for some readers, KiteQR's included. Pass `MARGIN to 18`. |
| Data Matrix, Aztec | none. Only what is left over when the code is centred, which can be 0 pixels. |

So render a QR, PDF417 or 1D matrix with `quietZone = 0`, and a Data Matrix or
Aztec matrix with a quiet zone of at least one module. `quietZone` counts matrix
cells there, so one module of 10 pixels needs `quietZone = 10`.

A PDF417 matrix does not always have the size you ask for: it is the code at the
largest whole scale that the size suggests, and it can be smaller or larger.

Per-format options go in the hints map (`EncodeHintType.MARGIN`,
`ERROR_CORRECTION`, `CHARACTER_SET`, and the format-specific ones).
