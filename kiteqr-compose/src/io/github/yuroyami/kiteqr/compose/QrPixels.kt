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

import io.github.yuroyami.kitecanvas.pixels.AlphaKind
import io.github.yuroyami.kitecanvas.pixels.PixelBuffer
import io.github.yuroyami.kiteqr.RGBLuminanceSource
import io.github.yuroyami.kiteqr.common.BitMatrix

/**
 * Rasterises [this] matrix into a KiteCanvas [PixelBuffer] of straight ARGB pixels, [scale] pixels
 * per module, with a [quietZone] of light modules around it. A [dark] colour with alpha is drawn
 * over [light], as on a canvas. Hand the buffer to a platform image with the KiteCanvas pixels layer.
 */
fun BitMatrix.toPixelBuffer(
    scale: Int = 8,
    quietZone: Int = 4,
    dark: Int = 0xFF000000.toInt(),
    light: Int = 0xFFFFFFFF.toInt(),
): PixelBuffer {
    require(scale > 0) { "scale must be positive" }
    require(quietZone >= 0) { "quietZone must be >= 0" }
    val w = getWidth()
    val h = getHeight()
    val totalW = (w + 2L * quietZone) * scale
    val totalH = (h + 2L * quietZone) * scale
    require(totalW <= Int.MAX_VALUE && totalH <= Int.MAX_VALUE && totalW * totalH <= Int.MAX_VALUE) {
        "The image is too large: ${totalW}x$totalH pixels"
    }
    val pxW = totalW.toInt()
    val pxH = totalH.toInt()
    val darkOverLight = sourceOver(dark, light)
    val pixels = IntArray(pxW * pxH)
    pixels.fill(light)
    for (y in 0 until h) {
        val top = (y + quietZone) * scale
        for (x in 0 until w) {
            if (!get(x, y)) continue
            val left = (x + quietZone) * scale
            for (row in top until top + scale) pixels.fill(darkOverLight, row * pxW + left, row * pxW + left + scale)
        }
    }
    return PixelBuffer.ofInts(pixels, pxW, pxH, AlphaKind.Straight)
}

/**
 * A [RGBLuminanceSource] of [this] buffer, for `Qr.decode`. Any layout and alpha kind works.
 * Transparent pixels count as white paper behind the code.
 */
fun PixelBuffer.toLuminanceSource(): RGBLuminanceSource {
    val argb = IntArray(width * height) { sourceOver(argbAt(it % width, it / width), 0xFFFFFFFF.toInt()) }
    return RGBLuminanceSource(width, height, argb)
}

/** Straight ARGB [top] composited over straight ARGB [bottom]. */
private fun sourceOver(top: Int, bottom: Int): Int {
    val ta = top ushr 24
    if (ta == 255) return top
    val ba = bottom ushr 24
    if (ta == 0) return bottom
    // Out alpha and colour in 0..255 * 255 units, then back to straight colour.
    val outA = ta * 255 + ba * (255 - ta)
    if (outA == 0) return 0
    fun channel(shift: Int): Int {
        val t = (top ushr shift) and 0xFF
        val b = (bottom ushr shift) and 0xFF
        return ((t * ta * 255 + b * ba * (255 - ta)) + outA / 2) / outA
    }
    return ((outA + 127) / 255 shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}
