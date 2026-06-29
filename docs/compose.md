# Compose binding

`kiteqr-compose` draws a `BitMatrix` onto a Compose Multiplatform surface. The
core engine stays UI-free; everything Compose-specific lives in this opt-in
artifact.

```kotlin
implementation("io.github.yuroyami:kiteqr-compose:0.1.0")
```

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

It fills the modifier's bounds, stays square and centred, and merges adjacent
dark modules into horizontal runs so there are no anti-aliasing seams.

## Drawing yourself

Need a custom canvas? `DrawScope.drawQrCode` puts the symbol wherever you want:

```kotlin
Canvas(Modifier.fillMaxSize()) {
    drawQrCode(matrix, dark = brandColor, light = Color.Transparent)
}
```

## An `ImageBitmap`

For `Image(bitmap = ...)`, sharing, or saving, rasterise to an `ImageBitmap`:

```kotlin
import io.github.yuroyami.kiteqr.compose.toImageBitmap

val bitmap = remember { Qr.encode("hello").toImageBitmap(scale = 8) }
Image(bitmap, contentDescription = "QR code")
```
