/*
 * Copyright 2026 yuroyami
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 */

package io.github.yuroyami.kiteqr.compose

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.github.yuroyami.kiteqr.common.BitMatrix

/**
 * Draws a QR (or any) [BitMatrix] as a Composable, scaling to fill [modifier]'s
 * bounds while staying square and centred. Adjacent dark modules are merged into
 * horizontal runs so the symbol stays crisp with no seams.
 *
 * ```
 * QrCode(Qr.encode("hello"), Modifier.size(240.dp))
 * ```
 *
 * @param quietZone margin around the code, in modules (the spec asks for 4).
 */
@Composable
fun QrCode(
    matrix: BitMatrix,
    modifier: Modifier = Modifier,
    dark: Color = Color.Black,
    light: Color = Color.White,
    quietZone: Int = 4,
) {
    Canvas(modifier) { drawQrCode(matrix, dark, light, quietZone) }
}

/** Draws [matrix] into the current [DrawScope], centred and square. */
fun DrawScope.drawQrCode(
    matrix: BitMatrix,
    dark: Color = Color.Black,
    light: Color = Color.White,
    quietZone: Int = 4,
) {
    val cols = matrix.getWidth() + 2 * quietZone
    val rows = matrix.getHeight() + 2 * quietZone
    val cell = minOf(size.width / cols, size.height / rows)
    if (cell <= 0f) return

    val originX = (size.width - cell * cols) / 2f
    val originY = (size.height - cell * rows) / 2f

    if (light.alpha > 0f) {
        drawRect(light, topLeft = Offset(originX, originY), size = Size(cell * cols, cell * rows))
    }

    val w = matrix.getWidth()
    val h = matrix.getHeight()
    for (y in 0 until h) {
        var x = 0
        while (x < w) {
            if (matrix.get(x, y)) {
                var x2 = x
                while (x2 < w && matrix.get(x2, y)) x2++
                drawRect(
                    dark,
                    topLeft = Offset(originX + (x + quietZone) * cell, originY + (y + quietZone) * cell),
                    size = Size(cell * (x2 - x), cell),
                )
                x = x2
            } else {
                x++
            }
        }
    }
}

/**
 * Rasterises [this] matrix into an [ImageBitmap] — useful for `Image(bitmap = ...)`,
 * sharing, or saving. [scale] is pixels per module.
 */
fun BitMatrix.toImageBitmap(
    scale: Int = 8,
    quietZone: Int = 4,
    dark: Color = Color.Black,
    light: Color = Color.White,
): ImageBitmap {
    require(scale > 0) { "scale must be positive" }
    require(quietZone >= 0) { "quietZone must be >= 0" }

    val w = getWidth()
    val h = getHeight()
    val pxW = (w + 2 * quietZone) * scale
    val pxH = (h + 2 * quietZone) * scale

    val image = ImageBitmap(pxW, pxH)
    val canvas = Canvas(image)
    val paint = Paint()

    paint.color = light
    canvas.drawRect(0f, 0f, pxW.toFloat(), pxH.toFloat(), paint)

    paint.color = dark
    for (y in 0 until h) {
        var x = 0
        while (x < w) {
            if (get(x, y)) {
                var x2 = x
                while (x2 < w && get(x2, y)) x2++
                val left = ((x + quietZone) * scale).toFloat()
                val top = ((y + quietZone) * scale).toFloat()
                val right = ((x2 + quietZone) * scale).toFloat()
                val bottom = top + scale
                canvas.drawRect(left, top, right, bottom, paint)
                x = x2
            } else {
                x++
            }
        }
    }
    return image
}
