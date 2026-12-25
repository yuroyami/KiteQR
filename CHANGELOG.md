# Changelog

## 0.2.0

This release fixes the 139 findings of a full audit, most of them bugs in the library, and runs ZXing's own tests and test images against
KiteQR for the first time. Update from 0.1.0: it writes PNG files that many programs refuse, and it loses characters
in some codes.

### Check these when you update

**Platforms**

- The JVM artifacts need Java 11. 0.1.0 needed Java 21.
- `watchosArm32` is gone, because Kotlin 2.5.0 no longer builds it.
- The libraries are built with Kotlin 2.5.0, and `kiteqr-compose` with Compose Multiplatform 1.13.0.
- Both libraries use the Kotlin Archive format (KAR): one file holds the common code and all native, JS and Wasm
  targets. Multiplatform projects need Kotlin 2.5.0 or newer with Gradle, or Kotlin Toolchain 0.15.0 or newer.
- The artifacts of single native, JS and Wasm targets, such as `kiteqr-iosarm64` and `kiteqr-js`, are gone. Depend on
  `kiteqr` or `kiteqr-compose` instead. The artifacts that end in `-jvm` and `-android` stay.

**Exceptions**

- `ReaderException` and `WriterException` are now unchecked (`RuntimeException`), and the public functions declare what
  they throw. Java and Swift code can catch them. In Swift, calls to these functions now need `try`.
- `Qr.encode`, all writers and the QR reader throw `IllegalArgumentException` for a character set they do not know.
  0.1.0 ignored it or crashed.
- Negative margins, and crops or sizes that do not fit, throw `IllegalArgumentException`.
- `PDF417Reader.decodeMultiple` throws `NotFoundException` when there is no code, like the other multi readers. It
  returned an empty array.
- The PDF417 writer refuses text and sizes that it cannot encode. It wrote something else, or crashed.

**Generated codes**

- `Qr.encode` without a character set writes text beyond ASCII as UTF-8 with an ECI. Codes with only ASCII text do not
  change.
- Data Matrix symbols of 144x144 use the block order of ISO/IEC 16022:2024. KiteQR reads the old order too, but an old
  scanner may not read the new one.
- PDF417 symbols have at least 3 rows.

**Results**

- `ORIENTATION` of linear codes had 90 and 270 swapped.
- PDF417 result points contain no nulls: a partly visible symbol has 4 points, not 8. The points of a turned symbol
  refer to the original image.
- GS1-128 codes always contain the separators between fields (ASCII 29).
- `QRCodeMultiReader` joins structured append codes only when the set is complete.
- PDF417 symbols with error correction level 0 or 1 are no longer repaired by guessing, so a damaged one may not be read.
- VIN results use the ISO country codes `KR` and `GB`, not `KO` and `UK`.
- Impossible calendar dates are rejected, and links made to mislead, such as `http://google.com@evil.example/`, stay
  plain text in every kind of link code.

**Low-level API**

- `HighLevelEncoder` and `MinimalEncoder` of Data Matrix, `DataBlock.getDataBlocks` and `MinimalECIInput` have new
  parameters. Most have default values, but code compiled against 0.1.0 must be compiled again.

### New

- `decodePng` reads every kind of PNG file on every target, with no image library.
  `decodePng(bytes).toLuminanceSource()` is ready for `Qr.decode`.
- `kiteqr-compose`: `BitMatrix.toPixelBuffer` and `PixelBuffer.toLuminanceSource` hand pixels to and from KiteCanvas.

### Fixed: generating

- `toPng` wrote a wrong checksum into almost every file, so strict decoders refused it.
- `Qr.encode` replaced every character outside ISO-8859-1 with `?`, and other automatic encoders split emoji in half.
- Data Matrix: some accented text, some EDI text with `*` or `>`, `FORCE_C40`, GS1 data and compact mode gave wrong
  symbols or an exception.
- PDF417: `PDF417_AUTO_ECI` wrote part of the text twice, and `Compaction` settings could change the text.
- Aztec symbols with 12 or 27 layers missed their outer grid lines.
- QR: `%` in GS1 data is kept, and `QR_COMPACT` respects `QR_VERSION` and gives up at once on text that is too long.
- `toSvg` escapes its colour arguments, so a colour from user input cannot add markup.
- Compose: `QrCode` and `drawQrCode` leave no light lines between rows.

### Fixed: scanning

- Some clean QR images could not be read.
- `ALSO_INVERTED` never found light-on-dark linear codes.
- Text in UTF-16 came back as garbage.
- 144x144 Data Matrix symbols could not be read.
- DataBar: about 1 of 15 valid Omnidirectional numbers could never be read, and Expanded codes lost fields or returned
  wrong ones.
- `PDF417Reader.decodeMultiple` could search forever, and a short MaxiCode message crashed the reader.
- Damaged codes could return wrong text instead of an error, because the Reed-Solomon decoder accepted invalid
  corrections.

### Fixed: contacts, links and other contents

- Wi-Fi: a network called `SHOP:2G` no longer gives the password `2G`.
- vCards with group names, escapes, quoted parameters and URIs, `mailto:` addresses with `+`, calendars with a time
  zone block, and VIN model years after 2009 are read right.
- A short text such as `a@a.a.a.a...` crashed the process on Kotlin/Native, and long texts took quadratic time.
- Every `ResultParser` call failed in Safari before 16.4. This fix was not tested on such a Safari.

### Faster

- Noisy images: the QR scan of one test photo takes 66 ms on the JVM, not 1.8 s.
- `QRCodeMultiReader` reads a page of 100 labels in 0.1 s, not 17 s.

### Tested

540 of the 541 tests of ZXing `core` run against KiteQR, with its 2,403 test files. The JVM, Linux, macOS and Windows run
all images, and JS, wasmJs and the iOS simulator a selection. wasmWasi and browsers run the tests that need no images.
No test uses a live camera, and no test ran on Android for this release.

The [closed issues](https://github.com/yuroyami/KiteQR/issues?q=is%3Aissue+is%3Aclosed) describe every bug in detail.

## 0.1.0

First release, on 25 July 2026.
