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

package io.github.yuroyami.kiteqr.render

import io.github.yuroyami.kiteqr.common.BitMatrix

/**
 * Renders a [BitMatrix] to a standalone SVG string: true vector output, no
 * rasteriser, no platform. Each dark module becomes a 1×1 path cell, so the
 * whole symbol is a single `<path>`.
 *
 * @param moduleSize pixel size of one module (drives the SVG's `width`/`height`).
 * @param quietZone margin around the code, in modules (the spec asks for 4).
 * @param dark CSS colour for set modules. It is escaped, so any text is safe here and in [light].
 * @param light CSS background colour, or `null` for a transparent background.
 */
fun BitMatrix.toSvg(
    moduleSize: Int = 10,
    quietZone: Int = 4,
    dark: String = "#000000",
    light: String? = "#FFFFFF",
): String {
    require(moduleSize > 0) { "moduleSize must be positive" }
    require(quietZone >= 0) { "quietZone must be >= 0" }

    val w = getWidth()
    val h = getHeight()
    val totalW = w + 2L * quietZone
    val totalH = h + 2L * quietZone
    require(totalW * moduleSize <= Int.MAX_VALUE && totalH * moduleSize <= Int.MAX_VALUE) {
        "The image is too large: ${totalW}x$totalH modules of $moduleSize pixels"
    }

    val sb = StringBuilder()
    sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ")
        .append(totalW).append(' ').append(totalH)
        .append("\" width=\"").append(totalW * moduleSize)
        .append("\" height=\"").append(totalH * moduleSize)
        .append("\" shape-rendering=\"crispEdges\">")
    if (light != null) {
        sb.append("<rect width=\"").append(totalW).append("\" height=\"").append(totalH)
            .append("\" fill=\"").append(escapeXml(light)).append("\"/>")
    }
    sb.append("<path fill=\"").append(escapeXml(dark)).append("\" d=\"")
    for (y in 0 until h) {
        for (x in 0 until w) {
            if (get(x, y)) {
                sb.append('M').append(x + quietZone).append(' ').append(y + quietZone).append("h1v1h-1z")
            }
        }
    }
    sb.append("\"/></svg>")
    return sb.toString()
}

private fun escapeXml(text: String): String =
    text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

/**
 * Renders a [BitMatrix] to PNG bytes via the dependency-free [Png] encoder.
 *
 * @param scale pixels per module.
 * @param quietZone margin around the code, in modules.
 * @param dark 0xRRGGBB colour for set modules.
 * @param light 0xRRGGBB background colour.
 */
fun BitMatrix.toPng(
    scale: Int = 8,
    quietZone: Int = 4,
    dark: Int = 0x000000,
    light: Int = 0xFFFFFF,
): ByteArray {
    require(scale > 0) { "scale must be positive" }
    require(quietZone >= 0) { "quietZone must be >= 0" }

    val w = getWidth()
    val h = getHeight()
    val totalW = (w + 2L * quietZone) * scale
    val totalH = (h + 2L * quietZone) * scale
    // 3 bytes per pixel, and one more per row in the file. The rest of the file needs less than 1 MiB.
    require(totalW <= MAX_PNG_BYTES && totalH <= MAX_PNG_BYTES && (3 * totalW + 1) * totalH <= MAX_PNG_BYTES) {
        "The image is too large: ${totalW}x$totalH pixels"
    }
    val pxW = totalW.toInt()
    val pxH = totalH.toInt()

    val dr = ((dark ushr 16) and 0xFF).toByte()
    val dg = ((dark ushr 8) and 0xFF).toByte()
    val db = (dark and 0xFF).toByte()
    val lr = ((light ushr 16) and 0xFF).toByte()
    val lg = ((light ushr 8) and 0xFF).toByte()
    val lb = (light and 0xFF).toByte()

    val rgb = ByteArray(pxW * pxH * 3)
    var i = 0
    for (py in 0 until pxH) {
        val my = py / scale - quietZone
        for (px in 0 until pxW) {
            val mx = px / scale - quietZone
            if (mx in 0 until w && my in 0 until h && get(mx, my)) {
                rgb[i] = dr; rgb[i + 1] = dg; rgb[i + 2] = db
            } else {
                rgb[i] = lr; rgb[i + 1] = lg; rgb[i + 2] = lb
            }
            i += 3
        }
    }
    return Png.encodeRgb(pxW, pxH, rgb)
}

private const val MAX_PNG_BYTES = Int.MAX_VALUE - (1 shl 20)
