/*
 * Copyright 2006-2007 Jeremias Maerki.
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
// Ported to Kotlin for KiteQR from ZXing core/.../HighLevelEncoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.encoder

import io.github.yuroyami.kiteqr.Dimension
import kotlin.math.ceil

/**
 * DataMatrix ECC 200 data encoder following the algorithm described in ISO/IEC 16022:200(E) in
 * annex S.
 */
object HighLevelEncoder {

    /**
     * Padding character
     */
    private const val PAD: Char = '\u0081'

    /**
     * mode latch to C40 encodation mode
     */
    const val LATCH_TO_C40: Char = '\u00E6'

    /**
     * mode latch to Base 256 encodation mode
     */
    const val LATCH_TO_BASE256: Char = '\u00E7'

    /**
     * FNC1 Codeword
     */
    const val FNC1: Char = '\u00E8'

    /**
     * Structured Append Codeword
     */
    //private const val STRUCTURED_APPEND: Char = 233.toChar()

    /**
     * Reader Programming
     */
    //private const val READER_PROGRAMMING: Char = 234.toChar()

    /**
     * Upper Shift
     */
    const val UPPER_SHIFT: Char = '\u00EB'

    /**
     * 05 Macro
     */
    private const val MACRO_05: Char = '\u00EC'

    /**
     * 06 Macro
     */
    private const val MACRO_06: Char = '\u00ED'

    /**
     * mode latch to ANSI X.12 encodation mode
     */
    const val LATCH_TO_ANSIX12: Char = '\u00EE'

    /**
     * mode latch to Text encodation mode
     */
    const val LATCH_TO_TEXT: Char = '\u00EF'

    /**
     * mode latch to EDIFACT encodation mode
     */
    const val LATCH_TO_EDIFACT: Char = '\u00F0'

    /**
     * ECI character (Extended Channel Interpretation)
     */
    //private const val ECI: Char = 241.toChar()

    /**
     * Unlatch from C40 encodation
     */
    const val C40_UNLATCH: Char = '\u00FE'

    /**
     * Unlatch from X12 encodation
     */
    const val X12_UNLATCH: Char = '\u00FE'

    /**
     * 05 Macro header
     */
    const val MACRO_05_HEADER: String = "[)>\u001E05\u001D"

    /**
     * 06 Macro header
     */
    const val MACRO_06_HEADER: String = "[)>\u001E06\u001D"

    /**
     * Macro trailer
     */
    const val MACRO_TRAILER: String = "\u001E\u0004"

    const val ASCII_ENCODATION: Int = 0
    const val C40_ENCODATION: Int = 1
    const val TEXT_ENCODATION: Int = 2
    const val X12_ENCODATION: Int = 3
    const val EDIFACT_ENCODATION: Int = 4
    const val BASE256_ENCODATION: Int = 5

    private fun randomize253State(codewordPosition: Int): Char {
        val pseudoRandom = ((149 * codewordPosition) % 253) + 1
        val tempVariable = PAD.code + pseudoRandom
        return (if (tempVariable <= 254) tempVariable else tempVariable - 254).toChar()
    }

    /**
     * Performs message encoding of a DataMatrix message using the algorithm described in annex P
     * of ISO/IEC 16022:2000(E).
     *
     * @param msg the message
     * @return the encoded message (the char values range from 0 to 255)
     */
    fun encodeHighLevel(msg: String): String {
        return encodeHighLevel(msg, SymbolShapeHint.FORCE_NONE, null, null, false)
    }

    /**
     * Performs message encoding of a DataMatrix message using the algorithm described in annex P
     * of ISO/IEC 16022:2000(E).
     *
     * @param msg     the message
     * @param shape   requested shape. May be `SymbolShapeHint.FORCE_NONE`,
     *                `SymbolShapeHint.FORCE_SQUARE` or `SymbolShapeHint.FORCE_RECTANGLE`.
     * @param minSize the minimum symbol size constraint or null for no constraint
     * @param maxSize the maximum symbol size constraint or null for no constraint
     * @return the encoded message (the char values range from 0 to 255)
     */
    fun encodeHighLevel(
        msg: String,
        shape: SymbolShapeHint,
        minSize: Dimension?,
        maxSize: Dimension?,
    ): String {
        return encodeHighLevel(msg, shape, minSize, maxSize, false)
    }

    /**
     * Performs message encoding of a DataMatrix message using the algorithm described in annex P
     * of ISO/IEC 16022:2000(E).
     *
     * @param msg     the message
     * @param shape   requested shape. May be `SymbolShapeHint.FORCE_NONE`,
     *                `SymbolShapeHint.FORCE_SQUARE` or `SymbolShapeHint.FORCE_RECTANGLE`.
     * @param minSize the minimum symbol size constraint or null for no constraint
     * @param maxSize the maximum symbol size constraint or null for no constraint
     * @param forceC40 enforce C40 encoding
     * @param gs1      write a GS1 symbol: FNC1 comes first, and every group separator (0x1D) is written as FNC1
     * @return the encoded message (the char values range from 0 to 255)
     */
    fun encodeHighLevel(
        msg: String,
        shape: SymbolShapeHint,
        minSize: Dimension?,
        maxSize: Dimension?,
        forceC40: Boolean,
        gs1: Boolean = false,
    ): String {
        //the codewords 0..255 are encoded as Unicode characters
        val c40Encoder = C40Encoder()
        val encoders: Array<Encoder> = arrayOf(
            ASCIIEncoder(), c40Encoder, TextEncoder(),
            X12Encoder(), EdifactEncoder(), Base256Encoder()
        )

        val context = EncoderContext(msg)
        context.setSymbolShape(shape)
        context.setSizeConstraints(minSize, maxSize)
        context.gs1 = gs1

        if (gs1) {
            context.writeCodeword(FNC1)
            if (msg.length > 1 && context.isFnc1(msg[0])) {
                context.pos++ // the contents start with the FNC1 that was just written
            }
        }

        if (msg.startsWith(MACRO_05_HEADER) && msg.endsWith(MACRO_TRAILER)) {
            context.writeCodeword(MACRO_05)
            context.setSkipAtEnd(2)
            context.pos += MACRO_05_HEADER.length
        } else if (msg.startsWith(MACRO_06_HEADER) && msg.endsWith(MACRO_TRAILER)) {
            context.writeCodeword(MACRO_06)
            context.setSkipAtEnd(2)
            context.pos += MACRO_06_HEADER.length
        }

        var encodingMode = ASCII_ENCODATION //Default mode

        if (forceC40) {
            c40Encoder.encodeMaximal(context)
            encodingMode = context.getNewEncoding()
            context.resetEncoderSignal()
        }

        while (context.hasMoreCharacters()) {
            encoders[encodingMode].encode(context)
            if (context.getNewEncoding() >= 0) {
                encodingMode = context.getNewEncoding()
                context.resetEncoderSignal()
            }
        }
        val len = context.getCodewordCount()
        context.updateSymbolInfo()
        val capacity = context.getSymbolInfo()!!.getDataCapacity()
        if (len < capacity &&
            encodingMode != ASCII_ENCODATION &&
            encodingMode != BASE256_ENCODATION &&
            encodingMode != EDIFACT_ENCODATION
        ) {
            context.writeCodeword('\u00FE') //Unlatch (254)
        }
        //Padding
        val codewords = context.getCodewords()
        if (codewords.length < capacity) {
            codewords.append(PAD)
        }
        while (codewords.length < capacity) {
            codewords.append(randomize253State(codewords.length + 1))
        }

        return context.getCodewords().toString()
    }

    fun lookAheadTest(msg: CharSequence, startpos: Int, currentMode: Int, gs1: Boolean = false): Int {
        val newMode = lookAheadTestIntern(msg, startpos, currentMode, gs1)
        // X12 and EDIFACT take 3 or 4 characters before the next look-ahead, and cannot encode other characters.
        // This is as true for a switch to these modes as for staying in them.
        if (newMode == X12_ENCODATION) {
            val endpos = minOf(startpos + 3, msg.length)
            for (i in startpos until endpos) {
                if (!isNativeX12(msg[i])) {
                    return ASCII_ENCODATION
                }
            }
        } else if (newMode == EDIFACT_ENCODATION) {
            val endpos = minOf(startpos + 4, msg.length)
            for (i in startpos until endpos) {
                if (!isNativeEDIFACT(msg[i])) {
                    return ASCII_ENCODATION
                }
            }
        }
        return newMode
    }

    fun lookAheadTestIntern(msg: CharSequence, startpos: Int, currentMode: Int, gs1: Boolean = false): Int {
        if (startpos >= msg.length) {
            return currentMode
        }
        val charCounts: FloatArray
        //step J
        if (currentMode == ASCII_ENCODATION) {
            charCounts = floatArrayOf(0f, 1f, 1f, 1f, 1f, 1.25f)
        } else {
            charCounts = floatArrayOf(1f, 2f, 2f, 2f, 2f, 2.25f)
            charCounts[currentMode] = 0f
        }

        var charsProcessed = 0
        val mins = ByteArray(6)
        val intCharCounts = IntArray(6)
        while (true) {
            //step K
            if ((startpos + charsProcessed) == msg.length) {
                mins.fill(0.toByte())
                intCharCounts.fill(0)
                val min = findMinimums(charCounts, intCharCounts, Int.MAX_VALUE, mins)
                val minCount = getMinimumCount(mins)

                if (intCharCounts[ASCII_ENCODATION] == min) {
                    return ASCII_ENCODATION
                }
                if (minCount == 1) {
                    if (mins[BASE256_ENCODATION] > 0) {
                        return BASE256_ENCODATION
                    }
                    if (mins[EDIFACT_ENCODATION] > 0) {
                        return EDIFACT_ENCODATION
                    }
                    if (mins[TEXT_ENCODATION] > 0) {
                        return TEXT_ENCODATION
                    }
                    if (mins[X12_ENCODATION] > 0) {
                        return X12_ENCODATION
                    }
                }
                return C40_ENCODATION
            }

            val c = msg[startpos + charsProcessed]
            charsProcessed++

            //step L
            if (isDigit(c)) {
                charCounts[ASCII_ENCODATION] += 0.5f
            } else if (isExtendedASCII(c)) {
                charCounts[ASCII_ENCODATION] = ceil(charCounts[ASCII_ENCODATION].toDouble()).toFloat()
                charCounts[ASCII_ENCODATION] += 2.0f
            } else {
                charCounts[ASCII_ENCODATION] = ceil(charCounts[ASCII_ENCODATION].toDouble()).toFloat()
                charCounts[ASCII_ENCODATION]++
            }

            //step M
            if (isNativeC40(c)) {
                charCounts[C40_ENCODATION] += 2.0f / 3.0f
            } else if (isExtendedASCII(c)) {
                charCounts[C40_ENCODATION] += 8.0f / 3.0f
            } else {
                charCounts[C40_ENCODATION] += 4.0f / 3.0f
            }

            //step N
            if (isNativeText(c)) {
                charCounts[TEXT_ENCODATION] += 2.0f / 3.0f
            } else if (isExtendedASCII(c)) {
                charCounts[TEXT_ENCODATION] += 8.0f / 3.0f
            } else {
                charCounts[TEXT_ENCODATION] += 4.0f / 3.0f
            }

            //step O
            if (isNativeX12(c)) {
                charCounts[X12_ENCODATION] += 2.0f / 3.0f
            } else if (isExtendedASCII(c)) {
                charCounts[X12_ENCODATION] += 13.0f / 3.0f
            } else {
                charCounts[X12_ENCODATION] += 10.0f / 3.0f
            }

            //step P
            if (isNativeEDIFACT(c)) {
                charCounts[EDIFACT_ENCODATION] += 3.0f / 4.0f
            } else if (isExtendedASCII(c)) {
                charCounts[EDIFACT_ENCODATION] += 17.0f / 4.0f
            } else {
                charCounts[EDIFACT_ENCODATION] += 13.0f / 4.0f
            }

            // step Q
            if (isSpecialB256(c, gs1)) {
                charCounts[BASE256_ENCODATION] += 4.0f
            } else {
                charCounts[BASE256_ENCODATION]++
            }

            //step R
            if (charsProcessed >= 4) {
                mins.fill(0.toByte())
                intCharCounts.fill(0)
                findMinimums(charCounts, intCharCounts, Int.MAX_VALUE, mins)

                if (intCharCounts[ASCII_ENCODATION] < min(
                        intCharCounts[BASE256_ENCODATION],
                        intCharCounts[C40_ENCODATION], intCharCounts[TEXT_ENCODATION], intCharCounts[X12_ENCODATION],
                        intCharCounts[EDIFACT_ENCODATION]
                    )
                ) {
                    return ASCII_ENCODATION
                }
                if (intCharCounts[BASE256_ENCODATION] < intCharCounts[ASCII_ENCODATION] ||
                    intCharCounts[BASE256_ENCODATION] + 1 < min(
                        intCharCounts[C40_ENCODATION],
                        intCharCounts[TEXT_ENCODATION], intCharCounts[X12_ENCODATION], intCharCounts[EDIFACT_ENCODATION]
                    )
                ) {
                    return BASE256_ENCODATION
                }
                if (intCharCounts[EDIFACT_ENCODATION] + 1 < min(
                        intCharCounts[BASE256_ENCODATION],
                        intCharCounts[C40_ENCODATION], intCharCounts[TEXT_ENCODATION], intCharCounts[X12_ENCODATION],
                        intCharCounts[ASCII_ENCODATION]
                    )
                ) {
                    return EDIFACT_ENCODATION
                }
                if (intCharCounts[TEXT_ENCODATION] + 1 < min(
                        intCharCounts[BASE256_ENCODATION],
                        intCharCounts[C40_ENCODATION], intCharCounts[EDIFACT_ENCODATION], intCharCounts[X12_ENCODATION],
                        intCharCounts[ASCII_ENCODATION]
                    )
                ) {
                    return TEXT_ENCODATION
                }
                if (intCharCounts[X12_ENCODATION] + 1 < min(
                        intCharCounts[BASE256_ENCODATION],
                        intCharCounts[C40_ENCODATION], intCharCounts[EDIFACT_ENCODATION], intCharCounts[TEXT_ENCODATION],
                        intCharCounts[ASCII_ENCODATION]
                    )
                ) {
                    return X12_ENCODATION
                }
                if (intCharCounts[C40_ENCODATION] + 1 < min(
                        intCharCounts[ASCII_ENCODATION],
                        intCharCounts[BASE256_ENCODATION], intCharCounts[EDIFACT_ENCODATION], intCharCounts[TEXT_ENCODATION]
                    )
                ) {
                    if (intCharCounts[C40_ENCODATION] < intCharCounts[X12_ENCODATION]) {
                        return C40_ENCODATION
                    }
                    if (intCharCounts[C40_ENCODATION] == intCharCounts[X12_ENCODATION]) {
                        var p = startpos + charsProcessed + 1
                        while (p < msg.length) {
                            val tc = msg[p]
                            if (isX12TermSep(tc)) {
                                return X12_ENCODATION
                            }
                            if (!isNativeX12(tc)) {
                                break
                            }
                            p++
                        }
                        return C40_ENCODATION
                    }
                }
            }
        }
    }

    private fun min(f1: Int, f2: Int, f3: Int, f4: Int, f5: Int): Int {
        return minOf(min(f1, f2, f3, f4), f5)
    }

    private fun min(f1: Int, f2: Int, f3: Int, f4: Int): Int {
        return minOf(f1, minOf(f2, minOf(f3, f4)))
    }

    private fun findMinimums(charCounts: FloatArray, intCharCounts: IntArray, min: Int, mins: ByteArray): Int {
        var min = min
        for (i in 0 until 6) {
            val current = ceil(charCounts[i].toDouble()).toInt().also { intCharCounts[i] = it }
            if (min > current) {
                min = current
                mins.fill(0.toByte())
            }
            if (min == current) {
                mins[i]++
            }
        }
        return min
    }

    private fun getMinimumCount(mins: ByteArray): Int {
        var minCount = 0
        for (i in 0 until 6) {
            minCount += mins[i]
        }
        return minCount
    }

    fun isDigit(ch: Char): Boolean {
        return ch >= '0' && ch <= '9'
    }

    fun isExtendedASCII(ch: Char): Boolean {
        return ch.code >= 128 && ch.code <= 255
    }

    fun isNativeC40(ch: Char): Boolean {
        return (ch == ' ') || (ch >= '0' && ch <= '9') || (ch >= 'A' && ch <= 'Z')
    }

    fun isNativeText(ch: Char): Boolean {
        return (ch == ' ') || (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'z')
    }

    fun isNativeX12(ch: Char): Boolean {
        return isX12TermSep(ch) || (ch == ' ') || (ch >= '0' && ch <= '9') || (ch >= 'A' && ch <= 'Z')
    }

    private fun isX12TermSep(ch: Char): Boolean {
        return (ch == '\r') //CR
                || (ch == '*')
                || (ch == '>')
    }

    fun isNativeEDIFACT(ch: Char): Boolean {
        return ch >= ' ' && ch <= '^'
    }

    private fun isSpecialB256(ch: Char, gs1: Boolean): Boolean {
        return gs1 && ch == '\u001D' // FNC1
    }

    /**
     * Determines the number of consecutive characters that are encodable using numeric compaction.
     *
     * @param msg      the message
     * @param startpos the start position within the message
     * @return the requested character count
     */
    fun determineConsecutiveDigitCount(msg: CharSequence, startpos: Int): Int {
        val len = msg.length
        var idx = startpos
        while (idx < len && isDigit(msg[idx])) {
            idx++
        }
        return idx - startpos
    }

    fun illegalCharacter(c: Char) {
        var hex = c.code.toString(16)
        hex = "0000".substring(0, 4 - hex.length) + hex
        throw IllegalArgumentException("Illegal character: $c (0x$hex)")
    }

}
