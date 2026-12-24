/*
 * Copyright 2021 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../MinimalEncoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.encoder

import io.github.yuroyami.kiteqr.Dimension
import io.github.yuroyami.kiteqr.common.MinimalECIInput
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import kotlin.math.ceil

/**
 * Encoder that encodes minimally
 *
 * Algorithm:
 *
 * Uses Dijkstra to produce mathematically minimal encodings that are in some cases smaller than the results produced
 * by the algorithm described in annex S in the specification ISO/IEC 16022:200(E). The biggest improvment of this
 * algorithm over that one is the case when the algorithm enters the most inefficient mode, the B256 mode. The
 * algorithm from the specification algorithm will exit this mode only if it encounters digits so that arbitrarily
 * inefficient results can be produced if the postfix contains no digits.
 *
 * Multi ECI support and ECI switching:
 *
 * For multi language content the algorithm selects the most compact representation using ECI modes. Note that unlike
 * the compaction algorithm used for QR-Codes, this implementation operates in two stages and therfore is not
 * mathematically optimal. In the first stage, the input string is encoded minimally as a stream of ECI character set
 * selectors and bytes encoded in the selected encoding. In this stage the algorithm might for example decide to
 * encode ocurrences of the characters "ŐŜ" (O-double-acute, S-circumflex) in UTF-8 by a single ECI or
 * alternatively by multiple ECIs that switch between IS0-8859-2 and ISO-8859-3 (e.g. in the case that the input
 * contains many * characters from ISO-8859-2 (Latin 2) and few from ISO-8859-3 (Latin 3)).
 * In a second stage this stream of ECIs and bytes is minimally encoded using the various Data Matrix encoding modes.
 * While both stages encode mathematically minimally it is not ensured that the result is mathematically minimal since
 * the size growth for inserting an ECI in the first stage can only be approximated as the first stage does not know
 * in which mode the ECI will occur in the second stage (may, or may not require an extra latch to ASCII depending on
 * the current mode). The reason for this shortcoming are difficulties in implementing it in a straightforward and
 * readable manner.
 *
 * GS1 support
 *
 * FNC1 delimiters can be encoded in the input string by using the FNC1 character specified in the encoding function.
 * When a FNC1 character is specified then a leading FNC1 will be encoded and all ocurrences of delimiter characters
 * while result in FNC1 codewords in the symbol.
 *
 */
object MinimalEncoder {

    enum class Mode {
        ASCII,
        C40,
        TEXT,
        X12,
        EDF,
        B256
    }

    val C40_SHIFT2_CHARS = charArrayOf(
        '!', '"', '#', '$', '%', '&', '\'', '(', ')', '*', '+', ',', '-', '.', '/',
        ':', ';', '<', '=', '>', '?', '@', '[', '\\', ']', '^', '_'
    )

    fun isExtendedASCII(ch: Char, fnc1: Int): Boolean {
        return ch.code != fnc1 && ch.code >= 128 && ch.code <= 255
    }

    private fun isInC40Shift1Set(ch: Char): Boolean {
        return ch.code <= 31
    }

    private fun isInC40Shift2Set(ch: Char, fnc1: Int): Boolean {
        for (c40Shift2Char in C40_SHIFT2_CHARS) {
            if (c40Shift2Char == ch) {
                return true
            }
        }
        return ch.code == fnc1
    }

    private fun isInTextShift1Set(ch: Char): Boolean {
        return isInC40Shift1Set(ch)
    }

    private fun isInTextShift2Set(ch: Char, fnc1: Int): Boolean {
        return isInC40Shift2Set(ch, fnc1)
    }

    /**
     * Performs message encoding of a DataMatrix message
     *
     * @param msg the message
     * @return the encoded message (the char values range from 0 to 255)
     */
    fun encodeHighLevel(msg: String): String {
        return encodeHighLevel(msg, null, -1, SymbolShapeHint.FORCE_NONE)
    }

    /**
     * Performs message encoding of a DataMatrix message
     *
     * @param msg the message
     * @param priorityCharset The preferred [KiteCharset]. When the value of the argument is null, the algorithm
     *   chooses charsets that leads to a minimal representation. Otherwise the algorithm will use the priority
     *   charset to encode any character in the input that can be encoded by it if the charset is among the
     *   supported charsets.
     * @param fnc1 denotes the character in the input that represents the FNC1 character or -1 if this is not a GS1
     *   bar code. If the value is not -1 then a FNC1 is also prepended.
     * @param shape requested shape.
     * @param minSize the minimum symbol size, or null. If no symbol fits the limits they have no effect here, and
     *   [SymbolInfo.lookup] fails for the result.
     * @param maxSize the maximum symbol size, or null
     * @return the encoded message (the char values range from 0 to 255)
     */
    fun encodeHighLevel(
        msg: String,
        priorityCharset: KiteCharset?,
        fnc1: Int,
        shape: SymbolShapeHint,
        minSize: Dimension? = null,
        maxSize: Dimension? = null,
    ): String {
        var msg = msg
        var macroId = 0
        if (msg.startsWith(HighLevelEncoder.MACRO_05_HEADER) && msg.endsWith(HighLevelEncoder.MACRO_TRAILER)) {
            macroId = 5
            msg = msg.substring(HighLevelEncoder.MACRO_05_HEADER.length, msg.length - 2)
        } else if (msg.startsWith(HighLevelEncoder.MACRO_06_HEADER) && msg.endsWith(HighLevelEncoder.MACRO_TRAILER)) {
            macroId = 6
            msg = msg.substring(HighLevelEncoder.MACRO_06_HEADER.length, msg.length - 2)
        }
        return KiteCharsets.ISO_8859_1.decode(encode(msg, priorityCharset, fnc1, shape, macroId, minSize, maxSize))
    }

    /**
     * Encodes input minimally and returns an array of the codewords
     *
     * @param input The string to encode
     * @param priorityCharset The preferred [KiteCharset]. When the value of the argument is null, the algorithm
     *   chooses charsets that leads to a minimal representation. Otherwise the algorithm will use the priority
     *   charset to encode any character in the input that can be encoded by it if the charset is among the
     *   supported charsets.
     * @param fnc1 denotes the character in the input that represents the FNC1 character or -1 if this is not a GS1
     *   bar code. If the value is not -1 then a FNC1 is also prepended.
     * @param shape requested shape.
     * @param minSize the minimum symbol size, or null. If no symbol fits the limits they have no effect here, and
     *   [SymbolInfo.lookup] fails for the result.
     * @param maxSize the maximum symbol size, or null
     * @param macroId Prepends the specified macro function in case that a value of 5 or 6 is specified.
     * @return An array of bytes representing the codewords of a minimal encoding.
     */
    fun encode(
        input: String,
        priorityCharset: KiteCharset?,
        fnc1: Int,
        shape: SymbolShapeHint,
        macroId: Int,
        minSize: Dimension? = null,
        maxSize: Dimension? = null,
    ): ByteArray {
        // A FNC1 at the start of the contents is the one that is written ahead of the data
        val data = if (fnc1 > 0 && input.length > 1 && input[0].code == fnc1) input.substring(1) else input
        return encodeMinimally(Input(data, priorityCharset, fnc1, shape, macroId, minSize, maxSize)).getBytes()
    }

    fun addEdge(edges: Array<Array<Edge?>>, edge: Edge) {
        val vertexIndex = edge.fromPosition + edge.characterLength
        if (edges[vertexIndex][edge.getEndMode().ordinal] == null ||
            edges[vertexIndex][edge.getEndMode().ordinal]!!.cachedTotalSize > edge.cachedTotalSize
        ) {
            edges[vertexIndex][edge.getEndMode().ordinal] = edge
        }
    }

    /** @return the number of words in which the string starting at from can be encoded in c40 or text mode.
     *  The number of characters encoded is returned in characterLength.
     *  The number of characters encoded is also minimal in the sense that the algorithm stops as soon
     *  as a character encoding fills a C40 word competely (three C40 values). An exception is at the
     *  end of the string where two C40 values are allowed (according to the spec the third c40 value
     *  is filled  with 0 (Shift 1) in this case).
     */
    fun getNumberOfC40Words(input: Input, from: Int, c40: Boolean, characterLength: IntArray): Int {
        var thirdsCount = 0
        for (i in from until input.length()) {
            if (input.isECI(i)) {
                characterLength[0] = 0
                return 0
            }
            val ci = input.charAt(i)
            if (c40 && HighLevelEncoder.isNativeC40(ci) || !c40 && HighLevelEncoder.isNativeText(ci)) {
                thirdsCount++ //native
            } else if (!isExtendedASCII(ci, input.getFNC1Character())) {
                thirdsCount += 2 //shift
            } else {
                val asciiValue = ci.code and 0xff
                if (asciiValue >= 128 && (c40 && HighLevelEncoder.isNativeC40((asciiValue - 128).toChar()) ||
                            !c40 && HighLevelEncoder.isNativeText((asciiValue - 128).toChar()))
                ) {
                    thirdsCount += 3 // shift, Upper shift
                } else {
                    thirdsCount += 4 // shift, Upper shift, shift
                }
            }

            if (thirdsCount % 3 == 0 || ((thirdsCount - 2) % 3 == 0 && i + 1 == input.length())) {
                characterLength[0] = i - from + 1
                return ceil((thirdsCount.toDouble()) / 3.0).toInt()
            }
        }
        characterLength[0] = 0
        return 0
    }

    fun addEdges(input: Input, edges: Array<Array<Edge?>>, from: Int, previous: Edge?) {

        val afterFullEDF = previous != null && previous.getEndMode() == Mode.EDF
        if (input.isECI(from)) {
            if (!afterFullEDF) { //an ECI is encoded in ASCII, which a full EDF edge cannot unlatch to
                addEdge(edges, Edge(input, Mode.ASCII, from, 1, previous))
            }
            return
        }

        val ch = input.charAt(from)
        if (!afterFullEDF) { //not possible to unlatch a full EDF edge to something
            //else
            if (HighLevelEncoder.isDigit(ch) && input.haveNCharacters(from, 2) &&
                HighLevelEncoder.isDigit(input.charAt(from + 1))
            ) {
                // two digits ASCII encoded
                addEdge(edges, Edge(input, Mode.ASCII, from, 2, previous))
            } else {
                // one ASCII encoded character or an extended character via Upper Shift
                addEdge(edges, Edge(input, Mode.ASCII, from, 1, previous))
            }

            val modes = arrayOf(Mode.C40, Mode.TEXT)
            for (mode in modes) {
                val characterLength = IntArray(1)
                if (getNumberOfC40Words(input, from, mode == Mode.C40, characterLength) > 0) {
                    addEdge(edges, Edge(input, mode, from, characterLength[0], previous))
                }
            }

            if (input.haveNCharacters(from, 3) &&
                HighLevelEncoder.isNativeX12(input.charAt(from)) &&
                HighLevelEncoder.isNativeX12(input.charAt(from + 1)) &&
                HighLevelEncoder.isNativeX12(input.charAt(from + 2))
            ) {
                addEdge(edges, Edge(input, Mode.X12, from, 3, previous))
            }

            if (!input.isFNC1(from)) { // Base 256 has no FNC1
                addEdge(edges, Edge(input, Mode.B256, from, 1, previous))
            }
        }

        //We create 4 EDF edges,  with 1, 2 3 or 4 characters length. The fourth normally doesn't have a latch to ASCII
        //unless it is 2 characters away from the end of the input.
        var i = 0
        while (i < 3) {
            val pos = from + i
            if (input.haveNCharacters(pos, 1) && HighLevelEncoder.isNativeEDIFACT(input.charAt(pos))) {
                addEdge(edges, Edge(input, Mode.EDF, from, i + 1, previous))
            } else {
                break
            }
            i++
        }
        if (i == 3 && input.haveNCharacters(from, 4) && HighLevelEncoder.isNativeEDIFACT(input.charAt(from + 3))) {
            addEdge(edges, Edge(input, Mode.EDF, from, 4, previous))
        }
    }

    fun encodeMinimally(input: Input): Result {

        /* The minimal encoding is computed by Dijkstra. The acyclic graph is modeled as follows:
         * A vertex represents a combination of a position in the input and an encoding mode where position 0
         * denotes the position left of the first character, 1 the position left of the second character and so on.
         * (see the original Java source for the full algorithm illustration)
         */

        val inputLength = input.length()

        // Array that represents vertices. There is a vertex for every character and mode.
        // The last dimension in the array below encodes the 6 modes ASCII, C40, TEXT, X12, EDF and B256
        val edges = Array(inputLength + 1) { arrayOfNulls<Edge>(6) }
        addEdges(input, edges, 0, null)

        for (i in 1..inputLength) {
            for (j in 0 until 6) {
                if (edges[i][j] != null && i < inputLength) {
                    addEdges(input, edges, i, edges[i][j])
                }
            }
            //optimize memory by removing edges that have been passed.
            for (j in 0 until 6) {
                edges[i - 1][j] = null
            }
        }

        var minimalJ = -1
        var minimalSize = Int.MAX_VALUE
        for (j in 0 until 6) {
            if (edges[inputLength][j] != null) {
                val edge = edges[inputLength][j]!!
                var size = if (j in 1..3) edge.cachedTotalSize + 1 else edge.cachedTotalSize //C40, TEXT and X12 need an
                // extra unlatch at the end
                if (j == Mode.EDF.ordinal && needsEDFUnlatch(edge, size)) {
                    size++
                }
                if (size < minimalSize) {
                    minimalSize = size
                    minimalJ = j
                }
            }
        }

        if (minimalJ < 0) {
            throw IllegalStateException("Failed to encode \"$input\"")
        }
        return Result(edges[inputLength][minimalJ]!!)
    }

    /**
     * An encoding that ends with a full EDIFACT triple is still in EDIFACT mode. If at least three codewords of the
     * symbol remain unused, the unlatch character must follow, or the padding would be read as EDIFACT data. With one
     * or two codewords left the decoder returns to ASCII on its own (see 5.2.8.2 EDIFACT encodation rules).
     */
    private fun needsEDFUnlatch(solution: Edge, size: Int): Boolean {
        return solution.getEndMode() == Mode.EDF && solution.getCodewordsRemaining(size) >= 3
    }

    class Edge(
        val input: Input,
        val mode: Mode, //the mode at the start of this edge.
        val fromPosition: Int,
        val characterLength: Int,
        val previous: Edge?,
    ) {
        val cachedTotalSize: Int

        init {
            // assert fromPosition + characterLength <= input.length()

            var size = if (previous != null) previous.cachedTotalSize else input.getPrefixLength()

            val previousMode = getPreviousMode()

            /*
             * Switching modes
             * ASCII -> C40: latch 230
             * ASCII -> TEXT: latch 239
             * ASCII -> X12: latch 238
             * ASCII -> EDF: latch 240
             * ASCII -> B256: latch 231
             * C40 -> ASCII: word(c1,c2,c3), 254
             * TEXT -> ASCII: word(c1,c2,c3), 254
             * X12 -> ASCII: word(c1,c2,c3), 254
             * EDIFACT -> ASCII: Unlatch character,0,0,0 or c1,Unlatch character,0,0 or c1,c2,Unlatch character,0 or
             * c1,c2,c3,Unlatch character
             * B256 -> ASCII: without latch after n bytes
             */
            when (mode) {
                Mode.ASCII -> {
                    size++
                    if (input.isECI(fromPosition) || isExtendedASCII(input.charAt(fromPosition), input.getFNC1Character())) {
                        size++
                    }
                    if (previousMode == Mode.C40 ||
                        previousMode == Mode.TEXT ||
                        previousMode == Mode.X12
                    ) {
                        size++ // unlatch 254 to ASCII
                    }
                }
                Mode.B256 -> {
                    size++
                    if (previousMode != Mode.B256) {
                        size++ //byte count
                    } else if (getB256Size() == 250) {
                        size++ //extra byte count
                    }
                    if (previousMode == Mode.ASCII) {
                        size++ //latch to B256
                    } else if (previousMode == Mode.C40 ||
                        previousMode == Mode.TEXT ||
                        previousMode == Mode.X12
                    ) {
                        size += 2 //unlatch to ASCII, latch to B256
                    }
                }
                Mode.C40, Mode.TEXT, Mode.X12 -> {
                    if (mode == Mode.X12) {
                        size += 2
                    } else {
                        val charLen = IntArray(1)
                        size += getNumberOfC40Words(input, fromPosition, mode == Mode.C40, charLen) * 2
                    }

                    if (previousMode == Mode.ASCII || previousMode == Mode.B256) {
                        size++ //additional byte for latch from ASCII to this mode
                    } else if (previousMode != mode && (previousMode == Mode.C40 ||
                                previousMode == Mode.TEXT ||
                                previousMode == Mode.X12)
                    ) {
                        size += 2 //unlatch 254 to ASCII followed by latch to this mode
                    }
                }
                Mode.EDF -> {
                    size += 3
                    if (previousMode == Mode.ASCII || previousMode == Mode.B256) {
                        size++ //additional byte for latch from ASCII to this mode
                    } else if (previousMode == Mode.C40 ||
                        previousMode == Mode.TEXT ||
                        previousMode == Mode.X12
                    ) {
                        size += 2 //unlatch 254 to ASCII followed by latch to this mode
                    }
                }
            }
            cachedTotalSize = size
        }

        // does not count beyond 250
        fun getB256Size(): Int {
            var cnt = 0
            var current: Edge? = this
            while (current != null && current.mode == Mode.B256 && cnt <= 250) {
                cnt++
                current = current.previous
            }
            return cnt
        }

        fun getPreviousStartMode(): Mode {
            return if (previous == null) Mode.ASCII else previous.mode
        }

        fun getPreviousMode(): Mode {
            return if (previous == null) Mode.ASCII else previous.getEndMode()
        }

        /** Returns Mode.ASCII in case that:
         *  - Mode is EDIFACT and characterLength is less than 4 or the remaining characters can be encoded in at most 2
         *    ASCII bytes.
         *  - Mode is C40, TEXT or X12 and the remaining characters can be encoded in at most 1 ASCII byte.
         *  Returns mode in all other cases.
         * */
        fun getEndMode(): Mode {
            if (mode == Mode.EDF) {
                if (characterLength < 4) {
                    return Mode.ASCII
                }
                val lastASCII = getLastASCII() // see 5.2.8.2 EDIFACT encodation Rules
                if (lastASCII > 0 && getCodewordsRemaining(cachedTotalSize + lastASCII) <= 2 - lastASCII) {
                    return Mode.ASCII
                }
            }
            if (mode == Mode.C40 ||
                mode == Mode.TEXT ||
                mode == Mode.X12
            ) {

                // see 5.2.5.2 C40 encodation rules and 5.2.7.2 ANSI X12 encodation rules
                if (fromPosition + characterLength >= input.length() && getCodewordsRemaining(cachedTotalSize) == 0) {
                    return Mode.ASCII
                }
                val lastASCII = getLastASCII()
                if (lastASCII == 1 && getCodewordsRemaining(cachedTotalSize + 1) == 0) {
                    return Mode.ASCII
                }
            }
            return mode
        }


        private fun isPlainDigit(pos: Int): Boolean {
            return !input.isECI(pos) && !input.isFNC1(pos) && HighLevelEncoder.isDigit(input.charAt(pos))
        }

        private fun isSingleCodewordASCII(pos: Int): Boolean {
            return !input.isECI(pos) &&
                (input.isFNC1(pos) || !isExtendedASCII(input.charAt(pos), input.getFNC1Character()))
        }

        /** Peeks ahead and returns 1 if the postfix consists of exactly two digits, 2 if the postfix consists of exactly
         *  two consecutive digits and a non extended character or of 4 digits.
         *  Returns 0 in any other case
         **/
        fun getLastASCII(): Int {
            val length = input.length()
            val from = fromPosition + characterLength
            if (length - from > 4 || from >= length) {
                return 0
            }
            if (length - from == 1) {
                return if (isSingleCodewordASCII(from)) 1 else 0
            }
            if (length - from == 2) {
                if (!isSingleCodewordASCII(from) || !isSingleCodewordASCII(from + 1)) {
                    return 0
                }
                if (isPlainDigit(from) && isPlainDigit(from + 1)) {
                    return 1
                }
                return 2
            }
            if (length - from == 3) {
                if (isPlainDigit(from) && isPlainDigit(from + 1) && isSingleCodewordASCII(from + 2)) {
                    return 2
                }
                if (isPlainDigit(from + 1) && isPlainDigit(from + 2) && isSingleCodewordASCII(from)) {
                    return 2
                }
                return 0
            }
            if (isPlainDigit(from) && isPlainDigit(from + 1) && isPlainDigit(from + 2) && isPlainDigit(from + 3)) {
                return 2
            }
            return 0
        }

        /** Returns the capacity in codewords of the smallest symbol that has enough capacity to fit the given minimal
         * number of codewords and has the requested shape and size.
         **/
        fun getMinSymbolSize(minimum: Int): Int {
            // If no symbol fits the request, the caller finds out when it looks up the symbol
            val symbol = input.lookupSymbol(minimum)
                ?: SymbolInfo.lookup(minimum, SymbolShapeHint.FORCE_NONE, null, null, false)
            return symbol?.getDataCapacity() ?: minimum
        }

        /** Returns the remaining capacity in codewords of the smallest symbol that has enough capacity to fit the given
         * minimal number of codewords.
         **/
        fun getCodewordsRemaining(minimum: Int): Int {
            return getMinSymbolSize(minimum) - minimum
        }

        fun getX12Words(): ByteArray {
            // assert characterLength % 3 == 0
            val result = ByteArray(characterLength / 3 * 2)
            var i = 0
            while (i < result.size) {
                setC40Word(
                    result, i, getX12Value(input.charAt(fromPosition + i / 2 * 3)),
                    getX12Value(input.charAt(fromPosition + i / 2 * 3 + 1)),
                    getX12Value(input.charAt(fromPosition + i / 2 * 3 + 2))
                )
                i += 2
            }
            return result
        }

        fun getC40Words(c40: Boolean, fnc1: Int): ByteArray {
            val c40Values = ArrayList<Byte>()
            for (i in 0 until characterLength) {
                val ci = input.charAt(fromPosition + i)
                if (c40 && HighLevelEncoder.isNativeC40(ci) || !c40 && HighLevelEncoder.isNativeText(ci)) {
                    c40Values.add(getC40Value(c40, ci, fnc1).toByte())
                } else if (!isExtendedASCII(ci, fnc1)) {
                    val shiftValue = getShiftValue(ci, c40, fnc1)
                    c40Values.add(shiftValue.toByte()) //Shift[123]
                    c40Values.add(getC40Value(c40, ci, fnc1).toByte())
                } else {
                    val asciiValue = ((ci.code and 0xff) - 128).toChar()
                    if (c40 && HighLevelEncoder.isNativeC40(asciiValue) ||
                        !c40 && HighLevelEncoder.isNativeText(asciiValue)
                    ) {
                        c40Values.add(1.toByte()) //Shift 2
                        c40Values.add(30.toByte()) //Upper Shift
                        c40Values.add(getC40Value(c40, asciiValue, fnc1).toByte())
                    } else {
                        c40Values.add(1.toByte()) //Shift 2
                        c40Values.add(30.toByte()) //Upper Shift
                        val shiftValue = getShiftValue(asciiValue, c40, fnc1)
                        c40Values.add(shiftValue.toByte()) // Shift[123]
                        c40Values.add(getC40Value(c40, asciiValue, fnc1).toByte())
                    }
                }
            }

            if ((c40Values.size % 3) != 0) {
                // assert (c40Values.size - 2) % 3 == 0 && fromPosition + characterLength == input.length()
                c40Values.add(0.toByte()) // pad with 0 (Shift 1)
            }

            val result = ByteArray(c40Values.size / 3 * 2)
            var byteIndex = 0
            var i = 0
            while (i < c40Values.size) {
                setC40Word(
                    result, byteIndex, c40Values[i].toInt() and 0xff, c40Values[i + 1].toInt() and 0xff,
                    c40Values[i + 2].toInt() and 0xff
                )
                byteIndex += 2
                i += 3
            }
            return result
        }

        fun getEDFBytes(): ByteArray {
            val numberOfThirds = ceil(characterLength / 4.0).toInt()
            val result = ByteArray(numberOfThirds * 3)
            var pos = fromPosition
            val endPos = minOf(fromPosition + characterLength - 1, input.length() - 1)
            var i = 0
            while (i < numberOfThirds) {
                val edfValues = IntArray(4)
                for (j in 0 until 4) {
                    if (pos <= endPos) {
                        edfValues[j] = input.charAt(pos++).code and 0x3f
                    } else {
                        edfValues[j] = if (pos == endPos + 1) 0x1f else 0
                    }
                }
                var val24 = edfValues[0] shl 18
                val24 = val24 or (edfValues[1] shl 12)
                val24 = val24 or (edfValues[2] shl 6)
                val24 = val24 or edfValues[3]
                result[i] = ((val24 shr 16) and 0xff).toByte()
                result[i + 1] = ((val24 shr 8) and 0xff).toByte()
                result[i + 2] = (val24 and 0xff).toByte()
                i += 3
            }
            return result
        }

        fun getLatchBytes(): ByteArray {
            when (getPreviousMode()) {
                Mode.ASCII, Mode.B256 -> { //after B256 ends (via length) we are back to ASCII
                    when (mode) {
                        Mode.B256 -> return getBytes(231)
                        Mode.C40 -> return getBytes(230)
                        Mode.TEXT -> return getBytes(239)
                        Mode.X12 -> return getBytes(238)
                        Mode.EDF -> return getBytes(240)
                        else -> {
                        }
                    }
                }
                Mode.C40, Mode.TEXT, Mode.X12 -> {
                    if (mode != getPreviousMode()) {
                        when (mode) {
                            Mode.ASCII -> return getBytes(254)
                            Mode.B256 -> return getBytes(254, 231)
                            Mode.C40 -> return getBytes(254, 230)
                            Mode.TEXT -> return getBytes(254, 239)
                            Mode.X12 -> return getBytes(254, 238)
                            Mode.EDF -> return getBytes(254, 240)
                        }
                    }
                }
                Mode.EDF -> {
                    // assert mode == Mode.EDF; //The rightmost EDIFACT edge always contains an unlatch character
                }
            }
            return ByteArray(0)
        }

        // Important: The function does not return the length bytes (one or two) in case of B256 encoding
        fun getDataBytes(): ByteArray {
            when (mode) {
                Mode.ASCII -> {
                    return if (input.isECI(fromPosition)) {
                        getBytes(241, input.getECIValue(fromPosition) + 1)
                    } else if (isExtendedASCII(input.charAt(fromPosition), input.getFNC1Character())) {
                        getBytes(235, input.charAt(fromPosition).code - 127)
                    } else if (characterLength == 2) {
                        getBytes((input.charAt(fromPosition).code - '0'.code) * 10 + input.charAt(fromPosition + 1).code - '0'.code + 130)
                    } else if (input.isFNC1(fromPosition)) {
                        getBytes(232)
                    } else {
                        getBytes(input.charAt(fromPosition).code + 1)
                    }
                }
                Mode.B256 -> return getBytes(input.charAt(fromPosition).code)
                Mode.C40 -> return getC40Words(true, input.getFNC1Character())
                Mode.TEXT -> return getC40Words(false, input.getFNC1Character())
                Mode.X12 -> return getX12Words()
                Mode.EDF -> return getEDFBytes()
            }
        }

        companion object {
            fun getBytes(c: Int): ByteArray {
                val result = ByteArray(1)
                result[0] = c.toByte()
                return result
            }

            fun getBytes(c1: Int, c2: Int): ByteArray {
                val result = ByteArray(2)
                result[0] = c1.toByte()
                result[1] = c2.toByte()
                return result
            }

            fun setC40Word(bytes: ByteArray, offset: Int, c1: Int, c2: Int, c3: Int) {
                val val16 = (1600 * (c1 and 0xff)) + (40 * (c2 and 0xff)) + (c3 and 0xff) + 1
                bytes[offset] = (val16 / 256).toByte()
                bytes[offset + 1] = (val16 % 256).toByte()
            }

            private fun getX12Value(c: Char): Int {
                return if (c.code == 13) 0
                else if (c.code == 42) 1
                else if (c.code == 62) 2
                else if (c.code == 32) 3
                else if (c.code in 48..57) c.code - 44
                else if (c.code in 65..90) c.code - 51
                else c.code
            }

            fun getShiftValue(c: Char, c40: Boolean, fnc1: Int): Int {
                if (c.code == fnc1) {
                    return 1 //FNC1 is in the Shift 2 set, even when its character (usually GS) is a control character
                }
                return if (c40 && isInC40Shift1Set(c) ||
                    !c40 && isInTextShift1Set(c)
                ) 0
                else if (c40 && isInC40Shift2Set(c, fnc1) ||
                    !c40 && isInTextShift2Set(c, fnc1)
                ) 1
                else 2
            }

            private fun getC40Value(c40: Boolean, c: Char, fnc1: Int): Int {
                if (c.code == fnc1) {
                    return 27 //FNC1 in the Shift 2 set
                }
                return if (c40) {
                    if (c.code <= 31) c.code
                    else if (c.code == 32) 3
                    else if (c.code <= 47) c.code - 33
                    else if (c.code <= 57) c.code - 44
                    else if (c.code <= 64) c.code - 43
                    else if (c.code <= 90) c.code - 51
                    else if (c.code <= 95) c.code - 69
                    else if (c.code <= 127) c.code - 96
                    else c.code
                } else {
                    if (c.code <= 31) c.code
                    else if (c.code == 32) 3
                    else if (c.code in 33..47) c.code - 33
                    else if (c.code in 48..57) c.code - 44
                    else if (c.code in 58..64) c.code - 43
                    else if (c.code in 65..90) c.code - 64
                    else if (c.code in 91..95) c.code - 69
                    else if (c.code == 96) 0
                    else if (c.code in 97..122) c.code - 83
                    else if (c.code in 123..127) c.code - 96
                    else c.code
                }
            }
        }
    }

    class Result(solution: Edge) {

        private val bytes: ByteArray

        init {
            val input = solution.input
            var size = 0
            val bytesAL = ArrayList<Byte>()
            val randomizePostfixLength = ArrayList<Int>()
            val randomizeLengths = ArrayList<Int>()
            if ((solution.mode == Mode.C40 ||
                        solution.mode == Mode.TEXT ||
                        solution.mode == Mode.X12) &&
                solution.getEndMode() != Mode.ASCII
            ) {
                size += prepend(Edge.getBytes(254), bytesAL)
            }
            var current: Edge? = solution
            while (current != null) {
                size += prepend(current.getDataBytes(), bytesAL)

                if (current.previous == null || current.getPreviousStartMode() != current.mode) {
                    if (current.mode == Mode.B256) {
                        if (size <= 249) {
                            bytesAL.add(0, size.toByte())
                            size++
                        } else {
                            bytesAL.add(0, (size % 250).toByte())
                            bytesAL.add(0, (size / 250 + 249).toByte())
                            size += 2
                        }
                        randomizePostfixLength.add(bytesAL.size)
                        randomizeLengths.add(size)
                    }
                    prepend(current.getLatchBytes(), bytesAL)
                    size = 0
                }

                current = current.previous
            }
            if (input.getMacroId() == 5) {
                size += prepend(Edge.getBytes(236), bytesAL)
            } else if (input.getMacroId() == 6) {
                size += prepend(Edge.getBytes(237), bytesAL)
            }

            if (input.hasFNC1Prefix()) {
                size += prepend(Edge.getBytes(232), bytesAL)
            }
            for (i in 0 until randomizePostfixLength.size) {
                applyRandomPattern(bytesAL, bytesAL.size - randomizePostfixLength[i], randomizeLengths[i])
            }
            if (needsEDFUnlatch(solution, bytesAL.size)) {
                bytesAL.add((0x1f shl 2).toByte()) // unlatch character followed by two zero bits
            }
            //add padding
            val capacity = solution.getMinSymbolSize(bytesAL.size)
            if (bytesAL.size < capacity) {
                bytesAL.add(129.toByte())
            }
            while (bytesAL.size < capacity) {
                bytesAL.add(randomize253State(bytesAL.size + 1).toByte())
            }

            bytes = ByteArray(bytesAL.size)
            for (i in bytes.indices) {
                bytes[i] = bytesAL[i]
            }
        }

        fun getBytes(): ByteArray {
            return bytes
        }

        companion object {
            fun prepend(bytes: ByteArray, into: ArrayList<Byte>): Int {
                for (i in bytes.size - 1 downTo 0) {
                    into.add(0, bytes[i])
                }
                return bytes.size
            }

            private fun randomize253State(codewordPosition: Int): Int {
                val pseudoRandom = ((149 * codewordPosition) % 253) + 1
                val tempVariable = 129 + pseudoRandom
                return if (tempVariable <= 254) tempVariable else tempVariable - 254
            }

            fun applyRandomPattern(bytesAL: ArrayList<Byte>, startPosition: Int, length: Int) {
                for (i in 0 until length) {
                    //See "B.1 253-state algorithm
                    val padCodewordPosition = startPosition + i
                    val padCodewordValue = bytesAL[padCodewordPosition].toInt() and 0xff
                    val pseudoRandomNumber = ((149 * (padCodewordPosition + 1)) % 255) + 1
                    val tempVariable = padCodewordValue + pseudoRandomNumber
                    bytesAL[padCodewordPosition] = (if (tempVariable <= 255) tempVariable else tempVariable - 256).toByte()
                }
            }
        }
    }

    class Input(
        stringToEncode: String,
        priorityCharset: KiteCharset?,
        fnc1: Int,
        private val shape: SymbolShapeHint,
        private val macroId: Int,
        private val minSize: Dimension? = null,
        private val maxSize: Dimension? = null,
    ) : MinimalECIInput(stringToEncode, priorityCharset, fnc1) {

        fun getMacroId(): Int {
            return macroId
        }

        /** Returns the number of codewords written ahead of the data: a macro and/or a leading FNC1. */
        internal fun getPrefixLength(): Int {
            return (if (macroId == 5 || macroId == 6) 1 else 0) + (if (hasFNC1Prefix()) 1 else 0)
        }

        /** Whether a FNC1 codeword is written ahead of the data, which makes this a GS1 symbol. */
        internal fun hasFNC1Prefix(): Boolean {
            return getFNC1Character() > 0
        }

        fun getShapeHint(): SymbolShapeHint {
            return shape
        }

        /** Returns the smallest symbol for the number of codewords that has the requested shape and size, or null. */
        internal fun lookupSymbol(codewords: Int): SymbolInfo? {
            return SymbolInfo.lookup(codewords, shape, minSize, maxSize, false)
        }
    }
}
