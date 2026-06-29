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
// Ported to Kotlin for KiteQR from ZXing core/.../BinaryShiftToken.java (Apache-2.0).

package io.github.yuroyami.kiteqr.aztec.encoder

import io.github.yuroyami.kiteqr.common.BitArray
import kotlin.math.min

internal class BinaryShiftToken(
  previous: Token?,
  private val binaryShiftStart: Int,
  private val binaryShiftByteCount: Int
) : Token(previous) {

  override fun appendTo(bitArray: BitArray, text: ByteArray) {
    val bsbc = binaryShiftByteCount
    for (i in 0 until bsbc) {
      if (i == 0 || (i == 31 && bsbc <= 62)) {
        // We need a header before the first character, and before
        // character 31 when the total byte code is <= 62
        bitArray.appendBits(31, 5)  // BINARY_SHIFT
        if (bsbc > 62) {
          bitArray.appendBits(bsbc - 31, 16)
        } else if (i == 0) {
          // 1 <= binaryShiftByteCode <= 62
          bitArray.appendBits(min(bsbc, 31), 5)
        } else {
          // 32 <= binaryShiftCount <= 62 and i == 31
          bitArray.appendBits(bsbc - 31, 5)
        }
      }
      bitArray.appendBits(text[binaryShiftStart + i].toInt(), 8)
    }
  }

  override fun toString(): String {
    return "<" + binaryShiftStart + "::" + (binaryShiftStart + binaryShiftByteCount - 1) + '>'
  }

}
