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
// Ported to Kotlin for KiteQR from ZXing core/.../Token.java (Apache-2.0).

package io.github.yuroyami.kiteqr.aztec.encoder

import io.github.yuroyami.kiteqr.common.BitArray

abstract class Token internal constructor(private val previous: Token?) {

  fun getPrevious(): Token? {
    return previous
  }

  fun add(value: Int, bitCount: Int): Token {
    return SimpleToken(this, value, bitCount)
  }

  fun addBinaryShift(start: Int, byteCount: Int): Token {
    //int bitCount = (byteCount * 8) + (byteCount <= 31 ? 10 : byteCount <= 62 ? 20 : 21);
    return BinaryShiftToken(this, start, byteCount)
  }

  abstract fun appendTo(bitArray: BitArray, text: ByteArray)

  companion object {
    val EMPTY: Token = SimpleToken(null, 0, 0)
  }

}
