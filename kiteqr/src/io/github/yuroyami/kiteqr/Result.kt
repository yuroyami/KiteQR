/*
 * Copyright 2007 ZXing authors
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
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Ported to Kotlin for KiteQR from ZXing core/.../Result.java (Apache-2.0).

package io.github.yuroyami.kiteqr

import kotlin.time.Clock

/**
 * Encapsulates the result of decoding a barcode within an image.
 *
 */
class Result(
    private val text: String?,
    private val rawBytes: ByteArray?,
    private val numBits: Int,
    private var resultPoints: Array<ResultPoint>?,
    private val format: BarcodeFormat?,
    private val timestamp: Long
) {

    private var resultMetadata: MutableMap<ResultMetadataType, Any>? = null

    constructor(
        text: String?,
        rawBytes: ByteArray?,
        resultPoints: Array<ResultPoint>?,
        format: BarcodeFormat?
    ) : this(text, rawBytes, resultPoints, format, Clock.System.now().toEpochMilliseconds())

    constructor(
        text: String?,
        rawBytes: ByteArray?,
        resultPoints: Array<ResultPoint>?,
        format: BarcodeFormat?,
        timestamp: Long
    ) : this(
        text, rawBytes, if (rawBytes == null) 0 else 8 * rawBytes.size,
        resultPoints, format, timestamp
    )

    /**
     * @return raw text encoded by the barcode
     */
    fun getText(): String? = text

    /**
     * @return raw bytes encoded by the barcode, if applicable, otherwise `null`
     */
    fun getRawBytes(): ByteArray? = rawBytes

    /**
     * @return how many bits of [getRawBytes] are valid; typically 8 times its length
     * @since 3.3.0
     */
    fun getNumBits(): Int = numBits

    /**
     * @return points related to the barcode in the image. These are typically points
     *         identifying finder patterns or the corners of the barcode. The exact meaning is
     *         specific to the type of barcode that was decoded. The array never contains `null`: a
     *         PDF417 symbol of which only the start or the stop pattern was found has 4 points, not 8.
     */
    fun getResultPoints(): Array<ResultPoint>? = resultPoints

    /**
     * @return [BarcodeFormat] representing the format of the barcode that was decoded
     */
    fun getBarcodeFormat(): BarcodeFormat? = format

    /**
     * @return Map mapping [ResultMetadataType] keys to values. May be
     *   `null`. This contains optional metadata about what was detected about the barcode,
     *   like orientation.
     */
    fun getResultMetadata(): MutableMap<ResultMetadataType, Any>? = resultMetadata

    fun putMetadata(type: ResultMetadataType, value: Any) {
        var metadata = resultMetadata
        if (metadata == null) {
            metadata = HashMap()
            resultMetadata = metadata
        }
        metadata[type] = value
    }

    fun putAllMetadata(metadata: MutableMap<ResultMetadataType, Any>?) {
        if (metadata != null) {
            val existing = resultMetadata
            if (existing == null) {
                resultMetadata = metadata
            } else {
                existing.putAll(metadata)
            }
        }
    }

    fun addResultPoints(newPoints: Array<ResultPoint>?) {
        val oldPoints = resultPoints
        if (oldPoints == null) {
            resultPoints = newPoints
        } else if (newPoints != null && newPoints.isNotEmpty()) {
            val allPoints = arrayOfNulls<ResultPoint>(oldPoints.size + newPoints.size)
            oldPoints.copyInto(allPoints, 0, 0, oldPoints.size)
            newPoints.copyInto(allPoints, oldPoints.size, 0, newPoints.size)
            @Suppress("UNCHECKED_CAST")
            resultPoints = allPoints as Array<ResultPoint>
        }
    }

    fun getTimestamp(): Long = timestamp

    override fun toString(): String = text ?: ""
}
