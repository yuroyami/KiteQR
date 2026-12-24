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

package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.HybridBinarizer
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import io.github.yuroyami.kiteqr.qrcode.QRCodeReader
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel
import io.github.yuroyami.kiteqr.qrcode.encoder.Encoder

/**
 * Friendly one-call facade over the QR engine.
 *
 * For full control (other symbologies, custom binarizers, multi-format reading)
 * drop down to [Encoder], [QRCodeReader] and the `MultiFormat*` classes directly.
 */
object Qr {

    /**
     * Encodes [contents] into a tight QR [BitMatrix]: one cell per module, no
     * quiet zone, no scaling. Add margins and scale at render time with
     * `toSvg()` / `toPng()` (see `io.github.yuroyami.kiteqr.render`).
     *
     * @param ecLevel error-correction level (L < M < Q < H redundancy).
     * @param characterSet forces a specific ECI charset (e.g. "UTF-8", "Shift_JIS"). Characters that
     *   the charset does not have become `?`. When null, text with any character above U+007F is
     *   written as UTF-8 with an ECI, so that no character is lost and readers need not guess.
     * @param version pins the QR version (1..40); omit to auto-size.
     * @throws IllegalArgumentException if [contents] is empty or [characterSet] is not supported.
     * @throws WriterException if [contents] is too long.
     */
    @Throws(WriterException::class, IllegalArgumentException::class)
    fun encode(
        contents: String,
        ecLevel: ErrorCorrectionLevel = ErrorCorrectionLevel.M,
        characterSet: String? = null,
        version: Int? = null,
    ): BitMatrix {
        require(contents.isNotEmpty()) { "Found empty contents" }

        val hints = HashMap<EncodeHintType, Any?>()
        if (characterSet != null) {
            require(KiteCharsets.forName(characterSet) != null) { "Unsupported character set: $characterSet" }
            hints[EncodeHintType.CHARACTER_SET] = characterSet
        } else if (contents.any { it.code > 0x7F }) {
            hints[EncodeHintType.CHARACTER_SET] = "UTF-8"
        }
        if (version != null) hints[EncodeHintType.QR_VERSION] = version

        val code = Encoder.encode(contents, ecLevel, if (hints.isEmpty()) null else hints)
        val byteMatrix = code.getMatrix()
            ?: throw IllegalStateException("QR encoding produced no matrix")

        val w = byteMatrix.getWidth()
        val h = byteMatrix.getHeight()
        val bits = BitMatrix(w, h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (byteMatrix.get(x, y).toInt() == 1) bits.set(x, y)
            }
        }
        return bits
    }

    /**
     * Decodes a single QR code from a [LuminanceSource] (e.g.
     * [RGBLuminanceSource] for a still image, [PlanarYUVLuminanceSource] for a
     * camera frame), using the hybrid binarizer.
     *
     * @throws ReaderException if no QR code could be read: [NotFoundException] if none was found,
     *   [ChecksumException] or [FormatException] if one was found but is damaged.
     */
    @Throws(ReaderException::class, IllegalArgumentException::class)
    fun decode(
        source: LuminanceSource,
        tryHarder: Boolean = true,
    ): Result {
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        val hints: Map<DecodeHintType, Any?>? =
            if (tryHarder) mapOf(DecodeHintType.TRY_HARDER to true) else null
        try {
            return QRCodeReader().decode(bitmap, hints)
        } catch (e: ReaderException) {
            // The detector now and then misjudges the grid of a clean, unrotated image. That one needs no detector.
            try {
                return QRCodeReader().decode(bitmap, mapOf(DecodeHintType.PURE_BARCODE to true))
            } catch (ignored: ReaderException) {
                throw e
            }
        }
    }
}
