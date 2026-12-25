/*
 * Copyright 2008 ZXing authors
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

package io.github.yuroyami.kiteqr.common

/**
 * Class that lets one easily build an array of bytes by appending bits at a time.
 *
 * @author Sean Owen
 */
class BitSourceBuilder {

  private val output = ArrayList<Byte>()
  private var nextByte = 0
  private var bitsLeftInNextByte = 8

  fun write(value: Int, numBits: Int) {
    if (numBits <= bitsLeftInNextByte) {
      nextByte = (nextByte shl numBits) or value
      bitsLeftInNextByte -= numBits
      if (bitsLeftInNextByte == 0) {
        output.add(nextByte.toByte())
        nextByte = 0
        bitsLeftInNextByte = 8
      }
    } else {
      val bitsToWriteNow = bitsLeftInNextByte
      val numRestOfBits = numBits - bitsToWriteNow
      val mask = 0xFF shr (8 - bitsToWriteNow)
      val valueToWriteNow = (value ushr numRestOfBits) and mask
      write(valueToWriteNow, bitsToWriteNow)
      write(value, numRestOfBits)
    }
  }

  fun toByteArray(): ByteArray {
    if (bitsLeftInNextByte < 8) {
      write(0, bitsLeftInNextByte)
    }
    return output.toByteArray()
  }

}
