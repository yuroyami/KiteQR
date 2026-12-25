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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import io.github.yuroyami.kitecanvas.pixels.compose.toImageBitmap
import io.github.yuroyami.kiteqr.common.BitMatrix

/**
 * Draws a QR (or any) [BitMatrix] as a Composable, scaling to fill [modifier]'s
 * bounds while staying square and centred. All dark modules are one path, so there
 * are no seams between them.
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
    require(quietZone >= 0) { "quietZone must be >= 0" }
    val cols = matrix.getWidth() + 2f * quietZone
    val rows = matrix.getHeight() + 2f * quietZone
    val cell = minOf(size.width / cols, size.height / rows)
    if (cell <= 0f) return

    val originX = (size.width - cell * cols) / 2f
    val originY = (size.height - cell * rows) / 2f

    if (light.alpha > 0f) {
        drawRect(light, topLeft = Offset(originX, originY), size = Size(cell * cols, cell * rows))
    }

    val w = matrix.getWidth()
    val h = matrix.getHeight()
    // One path: rows drawn on their own leave light lines where they meet inside a pixel
    val modules = Path()
    for (y in 0 until h) {
        var x = 0
        while (x < w) {
            if (matrix.get(x, y)) {
                var x2 = x
                while (x2 < w && matrix.get(x2, y)) x2++
                modules.addRect(
                    Rect(
                        left = originX + (x + quietZone) * cell,
                        top = originY + (y + quietZone) * cell,
                        right = originX + (x2 + quietZone) * cell,
                        bottom = originY + (y + 1 + quietZone) * cell,
                    )
                )
                x = x2
            } else {
                x++
            }
        }
    }
    drawPath(modules, dark)
}

/**
 * Rasterises [this] matrix into an [ImageBitmap]. Useful for `Image(bitmap = ...)`,
 * sharing, or saving. [scale] is pixels per module. The pixels come from
 * [toPixelBuffer], and the KiteCanvas pixels layer makes the image.
 */
fun BitMatrix.toImageBitmap(
    scale: Int = 8,
    quietZone: Int = 4,
    dark: Color = Color.Black,
    light: Color = Color.White,
): ImageBitmap = toPixelBuffer(scale, quietZone, dark.toArgb(), light.toArgb()).toImageBitmap()
