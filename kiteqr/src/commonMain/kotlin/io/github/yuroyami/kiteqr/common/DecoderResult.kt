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
// Ported to Kotlin for KiteQR from ZXing core/.../DecoderResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common

/**
 * Encapsulates the result of decoding a matrix of bits. This typically
 * applies to 2D barcode formats. For now it contains the raw bytes obtained,
 * as well as a String interpretation of those bytes, if applicable.
 *
 * @author Sean Owen
 */
class DecoderResult(
  private val rawBytes: ByteArray?,
  private val text: String?,
  private val byteSegments: List<ByteArray>?,
  private val ecLevel: String?,
  saSequence: Int,
  saParity: Int,
  private val symbologyModifier: Int,
) {

  private var numBits: Int = if (rawBytes == null) 0 else 8 * rawBytes.size
  private val structuredAppendParity: Int = saParity
  private val structuredAppendSequenceNumber: Int = saSequence

  private var errorsCorrected: Int? = null
  private var erasures: Int? = null
  private var other: Any? = null
  private var readerInit: Boolean? = null

  constructor(
    rawBytes: ByteArray?,
    text: String?,
    byteSegments: List<ByteArray>?,
    ecLevel: String?,
  ) : this(rawBytes, text, byteSegments, ecLevel, -1, -1, 0)

  constructor(
    rawBytes: ByteArray?,
    text: String?,
    byteSegments: List<ByteArray>?,
    ecLevel: String?,
    symbologyModifier: Int,
  ) : this(rawBytes, text, byteSegments, ecLevel, -1, -1, symbologyModifier)

  constructor(
    rawBytes: ByteArray?,
    text: String?,
    byteSegments: List<ByteArray>?,
    ecLevel: String?,
    saSequence: Int,
    saParity: Int,
  ) : this(rawBytes, text, byteSegments, ecLevel, saSequence, saParity, 0)

  /**
   * @return raw bytes representing the result, or `null` if not applicable
   */
  fun getRawBytes(): ByteArray? {
    return rawBytes
  }

  /**
   * @return how many bits of [getRawBytes] are valid; typically 8 times its length
   * @since 3.3.0
   */
  fun getNumBits(): Int {
    return numBits
  }

  /**
   * @param numBits overrides the number of bits that are valid in [getRawBytes]
   * @since 3.3.0
   */
  fun setNumBits(numBits: Int) {
    this.numBits = numBits
  }

  /**
   * @return text representation of the result
   */
  fun getText(): String? {
    return text
  }

  /**
   * @return list of byte segments in the result, or `null` if not applicable
   */
  fun getByteSegments(): List<ByteArray>? {
    return byteSegments
  }

  /**
   * @return name of error correction level used, or `null` if not applicable
   */
  fun getECLevel(): String? {
    return ecLevel
  }

  /**
   * @return number of errors corrected, or `null` if not applicable
   */
  fun getErrorsCorrected(): Int? {
    return errorsCorrected
  }

  fun setErrorsCorrected(errorsCorrected: Int?) {
    this.errorsCorrected = errorsCorrected
  }

  /**
   * @return number of erasures corrected, or `null` if not applicable
   */
  fun getErasures(): Int? {
    return erasures
  }

  fun setErasures(erasures: Int?) {
    this.erasures = erasures
  }

  /**
   * @return arbitrary additional metadata
   */
  fun getOther(): Any? {
    return other
  }

  fun setOther(other: Any?) {
    this.other = other
  }

  /**
   * @return whether or not the message is a reader initialization message,
   * or `null` if not applicable
   */
  fun getReaderInit(): Boolean? {
    return readerInit
  }

  fun setReaderInit(readerInit: Boolean?) {
    this.readerInit = readerInit
  }

  fun hasStructuredAppend(): Boolean {
    return structuredAppendParity >= 0 && structuredAppendSequenceNumber >= 0
  }

  fun getStructuredAppendParity(): Int {
    return structuredAppendParity
  }

  fun getStructuredAppendSequenceNumber(): Int {
    return structuredAppendSequenceNumber
  }

  fun getSymbologyModifier(): Int {
    return symbologyModifier
  }
}
