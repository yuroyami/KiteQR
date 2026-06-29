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
 * Renders a [BitMatrix] to a standalone SVG string — true vector output, no
 * rasteriser, no platform. Each dark module becomes a 1×1 path cell, so the
 * whole symbol is a single `<path>`.
 *
 * @param moduleSize pixel size of one module (drives the SVG's `width`/`height`).
 * @param quietZone margin around the code, in modules (the spec asks for 4).
 * @param dark CSS colour for set modules.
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
    val totalW = w + 2 * quietZone
    val totalH = h + 2 * quietZone

    val sb = StringBuilder()
    sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ")
        .append(totalW).append(' ').append(totalH)
        .append("\" width=\"").append(totalW * moduleSize)
        .append("\" height=\"").append(totalH * moduleSize)
        .append("\" shape-rendering=\"crispEdges\">")
    if (light != null) {
        sb.append("<rect width=\"").append(totalW).append("\" height=\"").append(totalH)
            .append("\" fill=\"").append(light).append("\"/>")
    }
    sb.append("<path fill=\"").append(dark).append("\" d=\"")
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
    val pxW = (w + 2 * quietZone) * scale
    val pxH = (h + 2 * quietZone) * scale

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
