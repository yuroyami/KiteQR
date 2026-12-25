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
// Ported to Kotlin for KiteQR from ZXing core/.../DecodedBitStreamParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.decoder

import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.common.BitSource
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.common.ECIStringBuilder
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets

/**
 * Data Matrix Codes can encode text as bits in one of several modes, and can use multiple modes
 * in one Data Matrix Code. This class decodes the bits back into text.
 *
 * See ISO 16022:2006, 5.2.1 - 5.2.9.2
 *
 */
internal object DecodedBitStreamParser {

    private enum class Mode {
        PAD_ENCODE, // Not really a mode
        ASCII_ENCODE,
        C40_ENCODE,
        TEXT_ENCODE,
        ANSIX12_ENCODE,
        EDIFACT_ENCODE,
        BASE256_ENCODE,
        ECI_ENCODE
    }

    /**
     * See ISO 16022:2006, Annex C Table C.1
     * The C40 Basic Character Set (*'s used for placeholders for the shift values)
     */
    private val C40_BASIC_SET_CHARS = charArrayOf(
        '*', '*', '*', ' ', '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
        'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I', 'J', 'K', 'L', 'M', 'N',
        'O', 'P', 'Q', 'R', 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z'
    )

    private val C40_SHIFT2_SET_CHARS = charArrayOf(
        '!', '"', '#', '$', '%', '&', '\'', '(', ')', '*', '+', ',', '-', '.',
        '/', ':', ';', '<', '=', '>', '?', '@', '[', '\\', ']', '^', '_'
    )

    /**
     * See ISO 16022:2006, Annex C Table C.2
     * The Text Basic Character Set (*'s used for placeholders for the shift values)
     */
    private val TEXT_BASIC_SET_CHARS = charArrayOf(
        '*', '*', '*', ' ', '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
        'a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'i', 'j', 'k', 'l', 'm', 'n',
        'o', 'p', 'q', 'r', 's', 't', 'u', 'v', 'w', 'x', 'y', 'z'
    )

    // Shift 2 for Text is the same encoding as C40
    private val TEXT_SHIFT2_SET_CHARS = C40_SHIFT2_SET_CHARS

    private val TEXT_SHIFT3_SET_CHARS = charArrayOf(
        '`', 'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I', 'J', 'K', 'L', 'M', 'N',
        'O', 'P', 'Q', 'R', 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z', '{', '|', '}', '~', 127.toChar()
    )

    fun decode(bytes: ByteArray): DecoderResult {
        val bits = BitSource(bytes)
        val result = ECIStringBuilder(100)
        val resultTrailer = StringBuilder(0)
        val byteSegments = ArrayList<ByteArray>(1)
        var mode = Mode.ASCII_ENCODE
        // Could look directly at 'bytes', if we're sure of not having to account for multi byte values
        val readerInit = bytes.isNotEmpty() && (bytes[0].toInt() and 0xFF) == 234
        if (bytes.isNotEmpty() && (bytes[0].toInt() and 0xFF) == 233) {
            // ISO/IEC 16022 5.6: Structured Append is followed by the position of the symbol in the sequence
            // and two codewords of file identification, which are not text
            if (bits.available() < 4 * 8) {
                throw FormatException.getFormatInstance()
            }
            bits.readBits(4 * 8)
        }
        val fnc1Positions = HashSet<Int>()
        val symbologyModifier: Int
        var isECIencoded = false
        do {
            if (mode == Mode.ASCII_ENCODE) {
                mode = decodeAsciiSegment(bits, result, resultTrailer, fnc1Positions)
            } else {
                when (mode) {
                    Mode.C40_ENCODE ->
                        decodeC40Segment(bits, result, fnc1Positions)
                    Mode.TEXT_ENCODE ->
                        decodeTextSegment(bits, result, fnc1Positions)
                    Mode.ANSIX12_ENCODE ->
                        decodeAnsiX12Segment(bits, result)
                    Mode.EDIFACT_ENCODE ->
                        decodeEdifactSegment(bits, result)
                    Mode.BASE256_ENCODE ->
                        decodeBase256Segment(bits, result, byteSegments)
                    Mode.ECI_ENCODE -> {
                        decodeECISegment(bits, result)
                        isECIencoded = true
                    }
                    else ->
                        throw FormatException.getFormatInstance()
                }
                mode = Mode.ASCII_ENCODE
            }
        } while (mode != Mode.PAD_ENCODE && (bits.available() > 0 || mode == Mode.ECI_ENCODE))
        if (resultTrailer.length > 0) {
            result.appendCharacters(resultTrailer)
        }
        if (isECIencoded) {
            // Examples for this numbers can be found in this documentation of a hardware barcode scanner:
            // https://honeywellaidc.force.com/supportppr/s/article/List-of-barcode-symbology-AIM-Identifiers
            symbologyModifier = if (fnc1Positions.contains(0)) {
                5
            } else if (fnc1Positions.contains(1)) {
                6
            } else {
                4
            }
        } else {
            symbologyModifier = if (fnc1Positions.contains(0)) {
                2
            } else if (fnc1Positions.contains(1)) {
                3
            } else {
                1
            }
        }

        val res = DecoderResult(
            bytes,
            result.toString(),
            if (byteSegments.isEmpty()) null else byteSegments,
            null,
            symbologyModifier
        )
        res.setReaderInit(readerInit)
        return res
    }

    /**
     * See ISO 16022:2006, 5.2.3 and Annex C, Table C.2
     */
    private fun decodeAsciiSegment(
        bits: BitSource,
        result: ECIStringBuilder,
        resultTrailer: StringBuilder,
        fnc1positions: MutableSet<Int>
    ): Mode {
        var upperShift = false
        do {
            var oneByte = bits.readBits(8)
            if (oneByte == 0) {
                throw FormatException.getFormatInstance()
            } else if (oneByte <= 128) {  // ASCII data (ASCII value + 1)
                if (upperShift) {
                    oneByte += 128
                    //upperShift = false;
                }
                result.append((oneByte - 1).toChar())
                return Mode.ASCII_ENCODE
            } else if (oneByte == 129) {  // Pad
                return Mode.PAD_ENCODE
            } else if (oneByte <= 229) {  // 2-digit data 00-99 (Numeric Value + 130)
                val value = oneByte - 130
                if (value < 10) { // pad with '0' for single digit values
                    result.append('0')
                }
                result.append(value)
            } else {
                when (oneByte) {
                    230 -> // Latch to C40 encodation
                        return Mode.C40_ENCODE
                    231 -> // Latch to Base 256 encodation
                        return Mode.BASE256_ENCODE
                    232 -> { // FNC1
                        fnc1positions.add(result.length())
                        result.append(29.toChar()) // translate as ASCII 29
                    }
                    233 -> {} // Structured Append
                        // Effective only as first codeword (handled above)
                    234 -> {} // Reader Programming
                        // Effective only as first codeword (handled above)
                    235 -> // Upper Shift (shift to Extended ASCII)
                        upperShift = true
                    236 -> { // 05 Macro
                        result.append("[)>\u001E05\u001D")
                        resultTrailer.insert(0, "\u001E\u0004")
                    }
                    237 -> { // 06 Macro
                        result.append("[)>\u001E06\u001D")
                        resultTrailer.insert(0, "\u001E\u0004")
                    }
                    238 -> // Latch to ANSI X12 encodation
                        return Mode.ANSIX12_ENCODE
                    239 -> // Latch to Text encodation
                        return Mode.TEXT_ENCODE
                    240 -> // Latch to EDIFACT encodation
                        return Mode.EDIFACT_ENCODE
                    241 -> // ECI Character
                        return Mode.ECI_ENCODE
                    else -> {
                        // Not to be used in ASCII encodation
                        // but work around encoders that end with 254, latch back to ASCII
                        if (oneByte != 254 || bits.available() != 0) {
                            throw FormatException.getFormatInstance()
                        }
                    }
                }
            }
        } while (bits.available() > 0)
        return Mode.ASCII_ENCODE
    }

    /**
     * See ISO 16022:2006, 5.2.5 and Annex C, Table C.1
     */
    private fun decodeC40Segment(bits: BitSource, result: ECIStringBuilder, fnc1positions: MutableSet<Int>) {
        // Three C40 values are encoded in a 16-bit value as
        // (1600 * C1) + (40 * C2) + C3 + 1
        // TODO(bbrown): The Upper Shift with C40 doesn't work in the 4 value scenario all the time
        var upperShift = false

        val cValues = IntArray(3)
        var shift = 0

        do {
            // If there is only one byte left then it will be encoded as ASCII
            if (bits.available() == 8) {
                return
            }
            val firstByte = bits.readBits(8)
            if (firstByte == 254) {  // Unlatch codeword
                return
            }

            parseTwoBytes(firstByte, bits.readBits(8), cValues)

            for (i in 0 until 3) {
                val cValue = cValues[i]
                when (shift) {
                    0 -> {
                        if (cValue < 3) {
                            shift = cValue + 1
                        } else if (cValue < C40_BASIC_SET_CHARS.size) {
                            val c40char = C40_BASIC_SET_CHARS[cValue]
                            if (upperShift) {
                                result.append((c40char.code + 128).toChar())
                                upperShift = false
                            } else {
                                result.append(c40char)
                            }
                        } else {
                            throw FormatException.getFormatInstance()
                        }
                    }
                    1 -> {
                        if (upperShift) {
                            result.append((cValue + 128).toChar())
                            upperShift = false
                        } else {
                            result.append(cValue.toChar())
                        }
                        shift = 0
                    }
                    2 -> {
                        if (cValue < C40_SHIFT2_SET_CHARS.size) {
                            val c40char = C40_SHIFT2_SET_CHARS[cValue]
                            if (upperShift) {
                                result.append((c40char.code + 128).toChar())
                                upperShift = false
                            } else {
                                result.append(c40char)
                            }
                        } else {
                            when (cValue) {
                                27 -> { // FNC1
                                    fnc1positions.add(result.length())
                                    result.append(29.toChar()) // translate as ASCII 29
                                }
                                30 -> // Upper Shift
                                    upperShift = true
                                else ->
                                    throw FormatException.getFormatInstance()
                            }
                        }
                        shift = 0
                    }
                    3 -> {
                        if (upperShift) {
                            result.append((cValue + 224).toChar())
                            upperShift = false
                        } else {
                            result.append((cValue + 96).toChar())
                        }
                        shift = 0
                    }
                    else ->
                        throw FormatException.getFormatInstance()
                }
            }
        } while (bits.available() > 0)
    }

    /**
     * See ISO 16022:2006, 5.2.6 and Annex C, Table C.2
     */
    private fun decodeTextSegment(bits: BitSource, result: ECIStringBuilder, fnc1positions: MutableSet<Int>) {
        // Three Text values are encoded in a 16-bit value as
        // (1600 * C1) + (40 * C2) + C3 + 1
        // TODO(bbrown): The Upper Shift with Text doesn't work in the 4 value scenario all the time
        var upperShift = false

        val cValues = IntArray(3)
        var shift = 0
        do {
            // If there is only one byte left then it will be encoded as ASCII
            if (bits.available() == 8) {
                return
            }
            val firstByte = bits.readBits(8)
            if (firstByte == 254) {  // Unlatch codeword
                return
            }

            parseTwoBytes(firstByte, bits.readBits(8), cValues)

            for (i in 0 until 3) {
                val cValue = cValues[i]
                when (shift) {
                    0 -> {
                        if (cValue < 3) {
                            shift = cValue + 1
                        } else if (cValue < TEXT_BASIC_SET_CHARS.size) {
                            val textChar = TEXT_BASIC_SET_CHARS[cValue]
                            if (upperShift) {
                                result.append((textChar.code + 128).toChar())
                                upperShift = false
                            } else {
                                result.append(textChar)
                            }
                        } else {
                            throw FormatException.getFormatInstance()
                        }
                    }
                    1 -> {
                        if (upperShift) {
                            result.append((cValue + 128).toChar())
                            upperShift = false
                        } else {
                            result.append(cValue.toChar())
                        }
                        shift = 0
                    }
                    2 -> {
                        // Shift 2 for Text is the same encoding as C40
                        if (cValue < TEXT_SHIFT2_SET_CHARS.size) {
                            val textChar = TEXT_SHIFT2_SET_CHARS[cValue]
                            if (upperShift) {
                                result.append((textChar.code + 128).toChar())
                                upperShift = false
                            } else {
                                result.append(textChar)
                            }
                        } else {
                            when (cValue) {
                                27 -> { // FNC1
                                    fnc1positions.add(result.length())
                                    result.append(29.toChar()) // translate as ASCII 29
                                }
                                30 -> // Upper Shift
                                    upperShift = true
                                else ->
                                    throw FormatException.getFormatInstance()
                            }
                        }
                        shift = 0
                    }
                    3 -> {
                        if (cValue < TEXT_SHIFT3_SET_CHARS.size) {
                            val textChar = TEXT_SHIFT3_SET_CHARS[cValue]
                            if (upperShift) {
                                result.append((textChar.code + 128).toChar())
                                upperShift = false
                            } else {
                                result.append(textChar)
                            }
                            shift = 0
                        } else {
                            throw FormatException.getFormatInstance()
                        }
                    }
                    else ->
                        throw FormatException.getFormatInstance()
                }
            }
        } while (bits.available() > 0)
    }

    /**
     * See ISO 16022:2006, 5.2.7
     */
    private fun decodeAnsiX12Segment(bits: BitSource, result: ECIStringBuilder) {
        // Three ANSI X12 values are encoded in a 16-bit value as
        // (1600 * C1) + (40 * C2) + C3 + 1

        val cValues = IntArray(3)
        do {
            // If there is only one byte left then it will be encoded as ASCII
            if (bits.available() == 8) {
                return
            }
            val firstByte = bits.readBits(8)
            if (firstByte == 254) {  // Unlatch codeword
                return
            }

            parseTwoBytes(firstByte, bits.readBits(8), cValues)

            for (i in 0 until 3) {
                val cValue = cValues[i]
                when (cValue) {
                    0 -> // X12 segment terminator <CR>
                        result.append('\r')
                    1 -> // X12 segment separator *
                        result.append('*')
                    2 -> // X12 sub-element separator >
                        result.append('>')
                    3 -> // space
                        result.append(' ')
                    else -> {
                        if (cValue < 14) {  // 0 - 9
                            result.append((cValue + 44).toChar())
                        } else if (cValue < 40) {  // A - Z
                            result.append((cValue + 51).toChar())
                        } else {
                            throw FormatException.getFormatInstance()
                        }
                    }
                }
            }
        } while (bits.available() > 0)
    }

    private fun parseTwoBytes(firstByte: Int, secondByte: Int, result: IntArray) {
        var fullBitValue = (firstByte shl 8) + secondByte - 1
        var temp = fullBitValue / 1600
        result[0] = temp
        fullBitValue -= temp * 1600
        temp = fullBitValue / 40
        result[1] = temp
        result[2] = fullBitValue - temp * 40
    }

    /**
     * See ISO 16022:2006, 5.2.8 and Annex C Table C.3
     */
    private fun decodeEdifactSegment(bits: BitSource, result: ECIStringBuilder) {
        do {
            // If there is only two or less bytes left then it will be encoded as ASCII
            if (bits.available() <= 16) {
                return
            }

            for (i in 0 until 4) {
                var edifactValue = bits.readBits(6)

                // Check for the unlatch character
                if (edifactValue == 0x1F) {  // 011111
                    // Read rest of byte, which should be 0, and stop
                    val bitsLeft = 8 - bits.getBitOffset()
                    if (bitsLeft != 8) {
                        bits.readBits(bitsLeft)
                    }
                    return
                }

                if ((edifactValue and 0x20) == 0) {  // no 1 in the leading (6th) bit
                    edifactValue = edifactValue or 0x40  // Add a leading 01 to the 6 bit binary value
                }
                result.append(edifactValue.toChar())
            }
        } while (bits.available() > 0)
    }

    /**
     * See ISO 16022:2006, 5.2.9 and Annex B, B.2
     */
    private fun decodeBase256Segment(
        bits: BitSource,
        result: ECIStringBuilder,
        byteSegments: MutableCollection<ByteArray>
    ) {
        // Figure out how long the Base 256 Segment is.
        var codewordPosition = 1 + bits.getByteOffset() // position is 1-indexed
        val d1 = unrandomize255State(bits.readBits(8), codewordPosition++)
        val count: Int
        if (d1 == 0) {  // Read the remainder of the symbol
            count = bits.available() / 8
        } else if (d1 < 250) {
            count = d1
        } else {
            if (bits.available() < 8) {
                throw FormatException.getFormatInstance()
            }
            count = 250 * (d1 - 249) + unrandomize255State(bits.readBits(8), codewordPosition++)
        }

        // We're seeing NegativeArraySizeException errors from users.
        if (count < 0) {
            throw FormatException.getFormatInstance()
        }

        val bytes = ByteArray(count)
        for (i in 0 until count) {
            // Have seen this particular error in the wild, such as at
            // http://www.bcgen.com/demo/IDAutomationStreamingDataMatrix.aspx?MODE=3&D=Fred&PFMT=3&PT=F&X=0.3&O=0&LM=0.2
            if (bits.available() < 8) {
                throw FormatException.getFormatInstance()
            }
            bytes[i] = unrandomize255State(bits.readBits(8), codewordPosition++).toByte()
        }
        byteSegments.add(bytes)
        result.append(KiteCharsets.ISO_8859_1.decode(bytes))
    }

    /**
     * See ISO 16022:2007, 5.4.1
     */
    private fun decodeECISegment(bits: BitSource, result: ECIStringBuilder) {
        if (bits.available() < 8) {
            throw FormatException.getFormatInstance()
        }
        val c1 = bits.readBits(8)
        val eci = when (c1) {
            in 1..127 -> c1 - 1
            in 128..191 -> (c1 - 128) * 254 + readECICodeword(bits) + 127
            in 192..207 -> (c1 - 192) * 64516 + readECICodeword(bits) * 254 + readECICodeword(bits) + 16383
            else -> throw FormatException.getFormatInstance()
        }
        result.appendECI(eci)
    }

    /** Reads the second or third codeword of an ECI: 1 to 254, for the values 0 to 253. */
    private fun readECICodeword(bits: BitSource): Int {
        if (bits.available() < 8) {
            throw FormatException.getFormatInstance()
        }
        val codeword = bits.readBits(8)
        if (codeword == 0 || codeword == 255) {
            throw FormatException.getFormatInstance()
        }
        return codeword - 1
    }

    /**
     * See ISO 16022:2006, Annex B, B.2
     */
    private fun unrandomize255State(randomizedBase256Codeword: Int, base256CodewordPosition: Int): Int {
        val pseudoRandomNumber = ((149 * base256CodewordPosition) % 255) + 1
        val tempVariable = randomizedBase256Codeword - pseudoRandomNumber
        return if (tempVariable >= 0) tempVariable else tempVariable + 256
    }

}
