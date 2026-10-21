/*
 * Copyright 2013 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../QRCodeDecoderMetaData.java (Apache-2.0).

package io.github.yuroyami.kiteqr.qrcode.decoder

import io.github.yuroyami.kiteqr.ResultPoint

/**
 * Meta-data container for QR Code decoding. Instances of this class may be used to convey information back to the
 * decoding caller. Callers are expected to process this.
 *
 * @see io.github.yuroyami.kiteqr.common.DecoderResult.getOther
 */
class QRCodeDecoderMetaData internal constructor(private val mirrored: Boolean) {

    /**
     * @return true if the QR Code was mirrored.
     */
    fun isMirrored(): Boolean {
        return mirrored
    }

    /**
     * Apply the result points' order correction due to mirroring.
     *
     * @param points Array of points to apply mirror correction to.
     */
    fun applyMirroredCorrection(points: Array<ResultPoint>?) {
        if (!mirrored || points == null || points.size < 3) {
            return
        }
        val bottomLeft = points[0]
        points[0] = points[2]
        points[2] = bottomLeft
        // No need to 'fix' top-left and alignment pattern.
    }
}
