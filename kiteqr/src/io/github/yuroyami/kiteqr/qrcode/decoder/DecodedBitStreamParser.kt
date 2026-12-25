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
// Ported to Kotlin for KiteQR from ZXing core/.../DecodedBitStreamParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.qrcode.decoder

import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.common.BitSource
import io.github.yuroyami.kiteqr.common.CharacterSetECI
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.common.StringUtils
import io.github.yuroyami.kiteqr.common.charset.KiteCharset

/**
 * QR Codes can encode text as bits in one of several modes, and can use multiple modes
 * in one QR Code. This class decodes the bits back into text.
 *
 * See ISO 18004:2006, 6.4.3 - 6.4.7
 *
 */
internal object DecodedBitStreamParser {

    /**
     * See ISO 18004:2006, 6.4.4 Table 5
     */
    private val ALPHANUMERIC_CHARS: CharArray =
        "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ \$%*+-./:".toCharArray()
    private const val GB2312_SUBSET = 1

    fun decode(
        bytes: ByteArray,
        version: Version,
        ecLevel: ErrorCorrectionLevel?,
        hints: Map<DecodeHintType, *>?
    ): DecoderResult {
        val bits = BitSource(bytes)
        val result = StringBuilder(50)
        val byteSegments: MutableList<ByteArray> = ArrayList(1)
        var symbolSequence = -1
        var parityData = -1
        val symbologyModifier: Int

        // Not below, where an IllegalArgumentException means that the bits are wrong
        StringUtils.hintedCharset(hints)

        try {
            var currentCharacterSetECI: CharacterSetECI? = null
            var fc1InEffect = false
            var hasFNC1first = false
            var hasFNC1second = false
            var mode: Mode
            do {
                // While still another segment to read...
                mode = if (bits.available() < 4) {
                    // OK, assume we're done. Really, a TERMINATOR mode should have been recorded here
                    Mode.TERMINATOR
                } else {
                    Mode.forBits(bits.readBits(4)) // mode is encoded by 4 bits
                }
                when (mode) {
                    Mode.TERMINATOR -> {
                    }
                    Mode.FNC1_FIRST_POSITION -> {
                        hasFNC1first = true // symbology detection
                        // We do little with FNC1 except alter the parsed result a bit according to the spec
                        fc1InEffect = true
                    }
                    Mode.FNC1_SECOND_POSITION -> {
                        hasFNC1second = true // symbology detection
                        // We do little with FNC1 except alter the parsed result a bit according to the spec
                        fc1InEffect = true
                        decodeApplicationIndicator(bits, result)
                    }
                    Mode.STRUCTURED_APPEND -> {
                        if (bits.available() < 16) {
                            throw FormatException.getFormatInstance()
                        }
                        // sequence number and parity is added later to the result metadata
                        // Read next 8 bits (symbol sequence #) and 8 bits (parity data), then continue
                        symbolSequence = bits.readBits(8)
                        parityData = bits.readBits(8)
                    }
                    Mode.ECI -> {
                        // Count doesn't apply to ECI
                        val value = parseECIValue(bits)
                        currentCharacterSetECI = CharacterSetECI.getCharacterSetECIByValue(value)
                        if (currentCharacterSetECI == null) {
                            throw FormatException.getFormatInstance()
                        }
                    }
                    Mode.HANZI -> {
                        // First handle Hanzi mode which does not start with character count
                        // Chinese mode contains a sub set indicator right after mode indicator
                        val subset = bits.readBits(4)
                        val countHanzi = bits.readBits(mode.getCharacterCountBits(version))
                        if (subset == GB2312_SUBSET) {
                            decodeHanziSegment(bits, result, countHanzi)
                        }
                    }
                    else -> {
                        // "Normal" QR code modes:
                        // How many characters will follow, encoded in this mode?
                        val count = bits.readBits(mode.getCharacterCountBits(version))
                        when (mode) {
                            Mode.NUMERIC -> decodeNumericSegment(bits, result, count)
                            Mode.ALPHANUMERIC -> decodeAlphanumericSegment(bits, result, count, fc1InEffect)
                            Mode.BYTE -> decodeByteSegment(bits, result, count, currentCharacterSetECI, byteSegments, hints)
                            Mode.KANJI -> decodeKanjiSegment(bits, result, count)
                            else -> throw FormatException.getFormatInstance()
                        }
                    }
                }
            } while (mode != Mode.TERMINATOR)

            symbologyModifier = if (currentCharacterSetECI != null) {
                if (hasFNC1first) {
                    4
                } else if (hasFNC1second) {
                    6
                } else {
                    2
                }
            } else {
                if (hasFNC1first) {
                    3
                } else if (hasFNC1second) {
                    5
                } else {
                    1
                }
            }
        } catch (iae: IllegalArgumentException) {
            // from readBits() calls
            throw FormatException.getFormatInstance()
        }

        return DecoderResult(
            bytes,
            result.toString(),
            if (byteSegments.isEmpty()) null else byteSegments,
            if (ecLevel == null) null else ecLevel.toString(),
            symbolSequence,
            parityData,
            symbologyModifier
        )
    }

    /**
     * See ISO/IEC 18004, FNC1 in second position: the mode indicator is followed by 8 bits, which stand for a number
     * from 00 to 99 or, plus 100, for a letter.
     */
    private fun decodeApplicationIndicator(bits: BitSource, result: StringBuilder) {
        val indicator = bits.readBits(8)
        if (indicator < 100) {
            result.append('0' + indicator / 10).append('0' + indicator % 10)
        } else {
            val letter = (indicator - 100).toChar()
            if (letter !in 'A'..'Z' && letter !in 'a'..'z') {
                throw FormatException.getFormatInstance()
            }
            result.append(letter)
        }
    }

    /**
     * See specification GBT 18284-2000
     */
    private fun decodeHanziSegment(
        bits: BitSource,
        result: StringBuilder,
        count: Int
    ) {
        var count = count
        if (StringUtils.GB2312_CHARSET == null) {
            // Not supported without charset support
            throw FormatException.getFormatInstance()
        }
        // Don't crash trying to read more bits than we have available.
        if (count * 13 > bits.available()) {
            throw FormatException.getFormatInstance()
        }

        // Each character will require 2 bytes. Read the characters as 2-byte pairs
        // and decode as GB2312 afterwards
        val buffer = ByteArray(2 * count)
        var offset = 0
        while (count > 0) {
            // Each 13 bits encodes a 2-byte character
            val twoBytes = bits.readBits(13)
            var assembledTwoBytes = ((twoBytes / 0x060) shl 8) or (twoBytes % 0x060)
            if (assembledTwoBytes < 0x00A00) {
                // In the 0xA1A1 to 0xAAFE range
                assembledTwoBytes += 0x0A1A1
            } else {
                // In the 0xB0A1 to 0xFAFE range
                assembledTwoBytes += 0x0A6A1
            }
            buffer[offset] = ((assembledTwoBytes shr 8) and 0xFF).toByte()
            buffer[offset + 1] = (assembledTwoBytes and 0xFF).toByte()
            offset += 2
            count--
        }

        result.append(StringUtils.GB2312_CHARSET!!.decode(buffer))
    }

    private fun decodeKanjiSegment(
        bits: BitSource,
        result: StringBuilder,
        count: Int
    ) {
        var count = count
        if (StringUtils.SHIFT_JIS_CHARSET == null) {
            // Not supported without charset support
            throw FormatException.getFormatInstance()
        }
        // Don't crash trying to read more bits than we have available.
        if (count * 13 > bits.available()) {
            throw FormatException.getFormatInstance()
        }

        // Each character will require 2 bytes. Read the characters as 2-byte pairs
        // and decode as Shift_JIS afterwards
        val buffer = ByteArray(2 * count)
        var offset = 0
        while (count > 0) {
            // Each 13 bits encodes a 2-byte character
            val twoBytes = bits.readBits(13)
            var assembledTwoBytes = ((twoBytes / 0x0C0) shl 8) or (twoBytes % 0x0C0)
            if (assembledTwoBytes < 0x01F00) {
                // In the 0x8140 to 0x9FFC range
                assembledTwoBytes += 0x08140
            } else {
                // In the 0xE040 to 0xEBBF range
                assembledTwoBytes += 0x0C140
            }
            buffer[offset] = (assembledTwoBytes shr 8).toByte()
            buffer[offset + 1] = assembledTwoBytes.toByte()
            offset += 2
            count--
        }
        result.append(StringUtils.SHIFT_JIS_CHARSET!!.decode(buffer))
    }

    private fun decodeByteSegment(
        bits: BitSource,
        result: StringBuilder,
        count: Int,
        currentCharacterSetECI: CharacterSetECI?,
        byteSegments: MutableCollection<ByteArray>,
        hints: Map<DecodeHintType, *>?
    ) {
        // Don't crash trying to read more bits than we have available.
        if (8 * count > bits.available()) {
            throw FormatException.getFormatInstance()
        }

        val readBytes = ByteArray(count)
        for (i in 0 until count) {
            readBytes[i] = bits.readBits(8).toByte()
        }
        val encoding: KiteCharset = if (currentCharacterSetECI == null) {
            // The spec isn't clear on this mode; see
            // section 6.4.5: t does not say which encoding to assuming
            // upon decoding. I have seen ISO-8859-1 used as well as
            // Shift_JIS -- without anything like an ECI designator to
            // give a hint.
            StringUtils.guessCharset(readBytes, hints)
        } else {
            // A resolved ECI always maps to a known charset (matches ZXing's non-null contract)
            currentCharacterSetECI.getCharset()!!
        }
        result.append(encoding.decode(readBytes))
        byteSegments.add(readBytes)
    }

    private fun toAlphaNumericChar(value: Int): Char {
        if (value >= ALPHANUMERIC_CHARS.size) {
            throw FormatException.getFormatInstance()
        }
        return ALPHANUMERIC_CHARS[value]
    }

    private fun decodeAlphanumericSegment(
        bits: BitSource,
        result: StringBuilder,
        count: Int,
        fc1InEffect: Boolean
    ) {
        var count = count
        // Read two characters at a time
        val start = result.length
        while (count > 1) {
            if (bits.available() < 11) {
                throw FormatException.getFormatInstance()
            }
            val nextTwoCharsBits = bits.readBits(11)
            result.append(toAlphaNumericChar(nextTwoCharsBits / 45))
            result.append(toAlphaNumericChar(nextTwoCharsBits % 45))
            count -= 2
        }
        if (count == 1) {
            // special case: one character left
            if (bits.available() < 6) {
                throw FormatException.getFormatInstance()
            }
            result.append(toAlphaNumericChar(bits.readBits(6)))
        }
        // See section 6.4.8.1, 6.4.8.2
        if (fc1InEffect) {
            // We need to massage the result a bit if in an FNC1 mode:
            var i = start
            while (i < result.length) {
                if (result[i] == '%') {
                    if (i < result.length - 1 && result[i + 1] == '%') {
                        // %% is rendered as %
                        result.deleteAt(i + 1)
                    } else {
                        // In alpha mode, % should be converted to FNC1 separator 0x1D
                        result[i] = 0x1D.toChar()
                    }
                }
                i++
            }
        }
    }

    private fun decodeNumericSegment(
        bits: BitSource,
        result: StringBuilder,
        count: Int
    ) {
        var count = count
        // Read three digits at a time
        while (count >= 3) {
            // Each 10 bits encodes three digits
            if (bits.available() < 10) {
                throw FormatException.getFormatInstance()
            }
            val threeDigitsBits = bits.readBits(10)
            if (threeDigitsBits >= 1000) {
                throw FormatException.getFormatInstance()
            }
            result.append(toAlphaNumericChar(threeDigitsBits / 100))
            result.append(toAlphaNumericChar((threeDigitsBits / 10) % 10))
            result.append(toAlphaNumericChar(threeDigitsBits % 10))
            count -= 3
        }
        if (count == 2) {
            // Two digits left over to read, encoded in 7 bits
            if (bits.available() < 7) {
                throw FormatException.getFormatInstance()
            }
            val twoDigitsBits = bits.readBits(7)
            if (twoDigitsBits >= 100) {
                throw FormatException.getFormatInstance()
            }
            result.append(toAlphaNumericChar(twoDigitsBits / 10))
            result.append(toAlphaNumericChar(twoDigitsBits % 10))
        } else if (count == 1) {
            // One digit left over to read
            if (bits.available() < 4) {
                throw FormatException.getFormatInstance()
            }
            val digitBits = bits.readBits(4)
            if (digitBits >= 10) {
                throw FormatException.getFormatInstance()
            }
            result.append(toAlphaNumericChar(digitBits))
        }
    }

    private fun parseECIValue(bits: BitSource): Int {
        val firstByte = bits.readBits(8)
        if ((firstByte and 0x80) == 0) {
            // just one byte
            return firstByte and 0x7F
        }
        if ((firstByte and 0xC0) == 0x80) {
            // two bytes
            val secondByte = bits.readBits(8)
            return ((firstByte and 0x3F) shl 8) or secondByte
        }
        if ((firstByte and 0xE0) == 0xC0) {
            // three bytes
            val secondThirdBytes = bits.readBits(16)
            return ((firstByte and 0x1F) shl 16) or secondThirdBytes
        }
        throw FormatException.getFormatInstance()
    }
}
