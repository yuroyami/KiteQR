# Compose binding

`kiteqr-compose` draws a `BitMatrix` onto a Compose Multiplatform surface. The
core engine stays UI-free. Everything Compose-specific lives in this opt-in
artifact.

Add it alongside the core:

```kotlin
implementation("io.github.yuroyami:kiteqr-compose:0.2.0")
```

It builds for fewer targets than the core, and its Android `minSdk` is 24 rather
than 21. See [Supported platforms](platforms.md) before you add it.

## The `QrCode` composable

```kotlin
import io.github.yuroyami.kiteqr.Qr
import io.github.yuroyami.kiteqr.compose.QrCode

@Composable
fun Ticket() {
    val matrix = remember { Qr.encode("TICKET-12345") }
    QrCode(
        matrix,
        modifier = Modifier.size(240.dp),
        dark = Color.Black,
        light = Color.White,
        quietZone = 4,
    )
}
```

It fills the modifier's bounds and stays square and centered. It draws all
dark modules as one path, so there are no anti-aliasing seams between them.

## Drawing yourself

For a custom canvas, `DrawScope.drawQrCode` puts the symbol wherever you want:

```kotlin
Canvas(Modifier.fillMaxSize()) {
    drawQrCode(matrix, dark = brandColor, light = Color.Transparent)
}
```

## An `ImageBitmap`

For `Image(bitmap = ...)`, sharing, or saving, rasterize to an `ImageBitmap`:

```kotlin
import io.github.yuroyami.kiteqr.compose.toImageBitmap

val bitmap = remember { Qr.encode("hello").toImageBitmap(scale = 8) }
Image(bitmap, contentDescription = "QR code")
```

## Pixels from KiteCanvas

`kiteqr-compose` also hands pixels to and from KiteCanvas, the Kite library for
pixel buffers. `BitMatrix.toPixelBuffer` draws a code into a `PixelBuffer` of
straight ARGB pixels, and `toImageBitmap` uses it. `PixelBuffer.toLuminanceSource`
turns any buffer, for example a camera frame or a decoded image, into the input of
`Qr.decode`.

```kotlin
import io.github.yuroyami.kitecanvas.pixels.toBufferedImage
import io.github.yuroyami.kiteqr.compose.toLuminanceSource
import io.github.yuroyami.kiteqr.compose.toPixelBuffer

val pixels = matrix.toPixelBuffer(scale = 8)       // straight ARGB, 8 pixels per module
val awt = pixels.toBufferedImage()                 // JVM; KiteCanvas also has Bitmap and CGImage
val text = Qr.decode(pixels.toLuminanceSource()).getText()
```
