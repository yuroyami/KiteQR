/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.HybridBinarizer

/** Draws [matrix] black on white, [scale] pixels per module, inside a quiet zone of [quiet] modules. */
internal fun luminanceOf(matrix: BitMatrix, scale: Int = 4, quiet: Int = 4): RGBLuminanceSource {
    val w = (matrix.getWidth() + 2 * quiet) * scale
    val h = (matrix.getHeight() + 2 * quiet) * scale
    val px = IntArray(w * h) {
        val x = it % w / scale - quiet
        val y = it / w / scale - quiet
        val dark = x in 0 until matrix.getWidth() && y in 0 until matrix.getHeight() && matrix.get(x, y)
        if (dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    }
    return RGBLuminanceSource(w, h, px)
}

internal fun bitmapOf(matrix: BitMatrix, scale: Int = 4, quiet: Int = 4): BinaryBitmap =
    BinaryBitmap(HybridBinarizer(luminanceOf(matrix, scale, quiet)))
