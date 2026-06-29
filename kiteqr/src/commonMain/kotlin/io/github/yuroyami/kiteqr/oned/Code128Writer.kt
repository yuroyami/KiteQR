/*
 * Copyright 2010 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../Code128Writer.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.EncodeHintType

/**
 * This object renders a CODE128 code as a [io.github.yuroyami.kiteqr.common.BitMatrix].
 *
 * @author erik.barbara@gmail.com (Erik Barbara)
 */
class Code128Writer : OneDimensionalCodeWriter() {

    // Results of minimal lookahead for code C
    private enum class CType {
        UNCODABLE,
        ONE_DIGIT,
        TWO_DIGITS,
        FNC_1
    }

    override fun getSupportedWriteFormats(): Collection<BarcodeFormat>? {
        return setOf(BarcodeFormat.CODE_128)
    }

    override fun encode(contents: String): BooleanArray {
        return encode(contents, null)
    }

    override fun encode(contents: String, hints: Map<EncodeHintType, *>?): BooleanArray {

        val forcedCodeSet = check(contents, hints)

        val hasCompactionHint = hints != null && hints.containsKey(EncodeHintType.CODE128_COMPACT) &&
            hints[EncodeHintType.CODE128_COMPACT].toString().toBoolean()

        return if (hasCompactionHint) MinimalEncoder().encode(contents) else encodeFast(contents, forcedCodeSet)
    }

    companion object {

        private const val CODE_START_A = 103
        private const val CODE_START_B = 104
        private const val CODE_START_C = 105
        private const val CODE_CODE_A = 101
        private const val CODE_CODE_B = 100
        private const val CODE_CODE_C = 99
        private const val CODE_STOP = 106

        // Dummy characters used to specify control characters in input
        private const val ESCAPE_FNC_1 = 'ñ'
        private const val ESCAPE_FNC_2 = 'ò'
        private const val ESCAPE_FNC_3 = 'ó'
        private const val ESCAPE_FNC_4 = 'ô'

        private const val CODE_FNC_1 = 102   // Code A, Code B, Code C
        private const val CODE_FNC_2 = 97    // Code A, Code B
        private const val CODE_FNC_3 = 96    // Code A, Code B
        private const val CODE_FNC_4_A = 101 // Code A
        private const val CODE_FNC_4_B = 100 // Code B

        private fun check(contents: String, hints: Map<EncodeHintType, *>?): Int {
            // Check for forced code set hint.
            var forcedCodeSet = -1
            if (hints != null && hints.containsKey(EncodeHintType.FORCE_CODE_SET)) {
                val codeSetHint = hints[EncodeHintType.FORCE_CODE_SET].toString()
                forcedCodeSet = when (codeSetHint) {
                    "A" -> CODE_CODE_A
                    "B" -> CODE_CODE_B
                    "C" -> CODE_CODE_C
                    else -> throw IllegalArgumentException("Unsupported code set hint: " + codeSetHint)
                }
            }

            // Check content
            val length = contents.length
            for (i in 0 until length) {
                val c = contents[i]
                // check for non ascii characters that are not special GS1 characters
                when (c) {
                    // special function characters
                    ESCAPE_FNC_1, ESCAPE_FNC_2, ESCAPE_FNC_3, ESCAPE_FNC_4 -> {
                    }
                    // non ascii characters
                    else ->
                        if (c.code > 127) {
                            // no full Latin-1 character set available at the moment
                            // shift and manual code change are not supported
                            throw IllegalArgumentException("Bad character in input: ASCII value=" + c.code)
                        }
                }
                // check characters for compatibility with forced code set
                when (forcedCodeSet) {
                    CODE_CODE_A ->
                        // allows no ascii above 95 (no lower caps, no special symbols)
                        if (c.code > 95 && c.code <= 127) {
                            throw IllegalArgumentException("Bad character in input for forced code set A: ASCII value=" + c.code)
                        }
                    CODE_CODE_B ->
                        // allows no ascii below 32 (terminal symbols)
                        if (c.code < 32) {
                            throw IllegalArgumentException("Bad character in input for forced code set B: ASCII value=" + c.code)
                        }
                    CODE_CODE_C ->
                        // allows only numbers and no FNC 2/3/4
                        if (c.code < 48 || (c.code > 57 && c.code <= 127) || c == ESCAPE_FNC_2 || c == ESCAPE_FNC_3 || c == ESCAPE_FNC_4) {
                            throw IllegalArgumentException("Bad character in input for forced code set C: ASCII value=" + c.code)
                        }
                }
            }
            return forcedCodeSet
        }

        private fun encodeFast(contents: String, forcedCodeSet: Int): BooleanArray {
            val length = contents.length

            val patterns = ArrayList<IntArray>() // temporary storage for patterns
            var checkSum = 0
            var checkWeight = 1
            var codeSet = 0 // selected code (CODE_CODE_B or CODE_CODE_C)
            var position = 0 // position in contents

            while (position < length) {
                //Select code to use
                val newCodeSet: Int
                if (forcedCodeSet == -1) {
                    newCodeSet = chooseCode(contents, position, codeSet)
                } else {
                    newCodeSet = forcedCodeSet
                }

                //Get the pattern index
                var patternIndex: Int
                if (newCodeSet == codeSet) {
                    // Encode the current character
                    // First handle escapes
                    when (contents[position]) {
                        ESCAPE_FNC_1 ->
                            patternIndex = CODE_FNC_1
                        ESCAPE_FNC_2 ->
                            patternIndex = CODE_FNC_2
                        ESCAPE_FNC_3 ->
                            patternIndex = CODE_FNC_3
                        ESCAPE_FNC_4 ->
                            patternIndex = if (codeSet == CODE_CODE_A) CODE_FNC_4_A else CODE_FNC_4_B
                        else ->
                            // Then handle normal characters otherwise
                            when (codeSet) {
                                CODE_CODE_A -> {
                                    patternIndex = contents[position].code - ' '.code
                                    if (patternIndex < 0) {
                                        // everything below a space character comes behind the underscore in the code patterns table
                                        patternIndex += '`'.code
                                    }
                                }
                                CODE_CODE_B ->
                                    patternIndex = contents[position].code - ' '.code
                                else -> {
                                    // CODE_CODE_C
                                    if (position + 1 == length) {
                                        // this is the last character, but the encoding is C, which always encodes two characers
                                        throw IllegalArgumentException("Bad number of characters for digit only encoding.")
                                    }
                                    patternIndex = contents.substring(position, position + 2).toInt()
                                    position++ // Also incremented below
                                }
                            }
                    }
                    position++
                } else {
                    // Should we change the current code?
                    // Do we have a code set?
                    if (codeSet == 0) {
                        // No, we don't have a code set
                        patternIndex = when (newCodeSet) {
                            CODE_CODE_A -> CODE_START_A
                            CODE_CODE_B -> CODE_START_B
                            else -> CODE_START_C
                        }
                    } else {
                        // Yes, we have a code set
                        patternIndex = newCodeSet
                    }
                    codeSet = newCodeSet
                }

                // Get the pattern
                patterns.add(Code128Reader.CODE_PATTERNS[patternIndex])

                // Compute checksum
                checkSum += patternIndex * checkWeight
                if (position != 0) {
                    checkWeight++
                }
            }
            return produceResult(patterns, checkSum)
        }

        fun produceResult(patterns: MutableCollection<IntArray>, checkSum: Int): BooleanArray {
            var checkSum = checkSum
            // Compute and append checksum
            checkSum %= 103
            if (checkSum < 0) {
                throw IllegalArgumentException("Unable to compute a valid input checksum")
            }
            patterns.add(Code128Reader.CODE_PATTERNS[checkSum])

            // Append stop code
            patterns.add(Code128Reader.CODE_PATTERNS[CODE_STOP])

            // Compute code width
            var codeWidth = 0
            for (pattern in patterns) {
                for (width in pattern) {
                    codeWidth += width
                }
            }

            // Compute result
            val result = BooleanArray(codeWidth)
            var pos = 0
            for (pattern in patterns) {
                pos += appendPattern(result, pos, pattern, true)
            }

            return result
        }

        private fun findCType(value: CharSequence, start: Int): CType {
            val last = value.length
            if (start >= last) {
                return CType.UNCODABLE
            }
            var c = value[start]
            if (c == ESCAPE_FNC_1) {
                return CType.FNC_1
            }
            if (c < '0' || c > '9') {
                return CType.UNCODABLE
            }
            if (start + 1 >= last) {
                return CType.ONE_DIGIT
            }
            c = value[start + 1]
            if (c < '0' || c > '9') {
                return CType.ONE_DIGIT
            }
            return CType.TWO_DIGITS
        }

        private fun chooseCode(value: CharSequence, start: Int, oldCode: Int): Int {
            var lookahead = findCType(value, start)
            if (lookahead == CType.ONE_DIGIT) {
                if (oldCode == CODE_CODE_A) {
                    return CODE_CODE_A
                }
                return CODE_CODE_B
            }
            if (lookahead == CType.UNCODABLE) {
                if (start < value.length) {
                    val c = value[start]
                    if (c < ' ' || (oldCode == CODE_CODE_A && (c < '`' || (c >= ESCAPE_FNC_1 && c <= ESCAPE_FNC_4)))) {
                        // can continue in code A, encodes ASCII 0 to 95 or FNC1 to FNC4
                        return CODE_CODE_A
                    }
                }
                return CODE_CODE_B // no choice
            }
            if (oldCode == CODE_CODE_A && lookahead == CType.FNC_1) {
                return CODE_CODE_A
            }
            if (oldCode == CODE_CODE_C) { // can continue in code C
                return CODE_CODE_C
            }
            if (oldCode == CODE_CODE_B) {
                if (lookahead == CType.FNC_1) {
                    return CODE_CODE_B // can continue in code B
                }
                // Seen two consecutive digits, see what follows
                lookahead = findCType(value, start + 2)
                if (lookahead == CType.UNCODABLE || lookahead == CType.ONE_DIGIT) {
                    return CODE_CODE_B // not worth switching now
                }
                if (lookahead == CType.FNC_1) { // two digits, then FNC_1...
                    lookahead = findCType(value, start + 3)
                    if (lookahead == CType.TWO_DIGITS) { // then two more digits, switch
                        return CODE_CODE_C
                    } else {
                        return CODE_CODE_B // otherwise not worth switching
                    }
                }
                // At this point, there are at least 4 consecutive digits.
                // Look ahead to choose whether to switch now or on the next round.
                var index = start + 4
                while (findCType(value, index).also { lookahead = it } == CType.TWO_DIGITS) {
                    index += 2
                }
                if (lookahead == CType.ONE_DIGIT) { // odd number of digits, switch later
                    return CODE_CODE_B
                }
                return CODE_CODE_C // even number of digits, switch now
            }
            // Here oldCode == 0, which means we are choosing the initial code
            if (lookahead == CType.FNC_1) { // ignore FNC_1
                lookahead = findCType(value, start + 1)
            }
            if (lookahead == CType.TWO_DIGITS) { // at least two digits, start in code C
                return CODE_CODE_C
            }
            return CODE_CODE_B
        }

        /**
         * Encodes minimally using Divide-And-Conquer with Memoization
         **/
        private class MinimalEncoder {

            private enum class Charset { A, B, C, NONE }
            private enum class Latch { A, B, C, SHIFT, NONE }

            private var memoizedCost: Array<IntArray>? = null
            private var minPath: Array<Array<Latch?>>? = null

            fun encode(contents: String): BooleanArray {
                memoizedCost = Array(4) { IntArray(contents.length) }
                minPath = Array(4) { arrayOfNulls<Latch>(contents.length) }

                encode(contents, Charset.NONE, 0)

                val patterns = ArrayList<IntArray>()
                val checkSum = intArrayOf(0)
                val checkWeight = intArrayOf(1)
                val length = contents.length
                var charset = Charset.NONE
                var i = 0
                while (i < length) {
                    val latch = minPath!![charset.ordinal][i]
                    when (latch) {
                        Latch.A -> {
                            charset = Charset.A
                            addPattern(patterns, if (i == 0) CODE_START_A else CODE_CODE_A, checkSum, checkWeight, i)
                        }
                        Latch.B -> {
                            charset = Charset.B
                            addPattern(patterns, if (i == 0) CODE_START_B else CODE_CODE_B, checkSum, checkWeight, i)
                        }
                        Latch.C -> {
                            charset = Charset.C
                            addPattern(patterns, if (i == 0) CODE_START_C else CODE_CODE_C, checkSum, checkWeight, i)
                        }
                        Latch.SHIFT ->
                            addPattern(patterns, CODE_SHIFT, checkSum, checkWeight, i)
                        else -> {
                        }
                    }
                    if (charset == Charset.C) {
                        if (contents[i] == ESCAPE_FNC_1) {
                            addPattern(patterns, CODE_FNC_1, checkSum, checkWeight, i)
                        } else {
                            addPattern(patterns, contents.substring(i, i + 2).toInt(), checkSum, checkWeight, i)
                            // the algorithm never leads to a single trailing digit in character set C
                            if (i + 1 < length) {
                                i++
                            }
                        }
                    } else { // charset A or B
                        val patternIndex: Int
                        when (contents[i]) {
                            ESCAPE_FNC_1 ->
                                patternIndex = CODE_FNC_1
                            ESCAPE_FNC_2 ->
                                patternIndex = CODE_FNC_2
                            ESCAPE_FNC_3 ->
                                patternIndex = CODE_FNC_3
                            ESCAPE_FNC_4 ->
                                patternIndex = if (charset == Charset.A && latch != Latch.SHIFT ||
                                    charset == Charset.B && latch == Latch.SHIFT
                                ) {
                                    CODE_FNC_4_A
                                } else {
                                    CODE_FNC_4_B
                                }
                            else -> {
                                var pi = contents[i].code - ' '.code
                                if ((charset == Charset.A && latch != Latch.SHIFT ||
                                        charset == Charset.B && latch == Latch.SHIFT) &&
                                    pi < 0
                                ) {
                                    pi += '`'.code
                                }
                                addPattern(patterns, pi, checkSum, checkWeight, i)
                                i++
                                continue
                            }
                        }
                        addPattern(patterns, patternIndex, checkSum, checkWeight, i)
                    }
                    i++
                }
                memoizedCost = null
                minPath = null
                return produceResult(patterns, checkSum[0])
            }

            private fun canEncode(contents: CharSequence, charset: Charset, position: Int): Boolean {
                val c = contents[position]
                return when (charset) {
                    Charset.A -> c == ESCAPE_FNC_1 ||
                        c == ESCAPE_FNC_2 ||
                        c == ESCAPE_FNC_3 ||
                        c == ESCAPE_FNC_4 ||
                        A.indexOf(c) >= 0
                    Charset.B -> c == ESCAPE_FNC_1 ||
                        c == ESCAPE_FNC_2 ||
                        c == ESCAPE_FNC_3 ||
                        c == ESCAPE_FNC_4 ||
                        B.indexOf(c) >= 0
                    Charset.C -> c == ESCAPE_FNC_1 ||
                        (position + 1 < contents.length &&
                            isDigit(c) &&
                            isDigit(contents[position + 1]))
                    else -> false
                }
            }

            /**
             * Encode the string starting at position position starting with the character set charset
             **/
            private fun encode(contents: CharSequence, charset: Charset, position: Int): Int {
                val mCost = memoizedCost!![charset.ordinal][position]
                if (mCost > 0) {
                    return mCost
                }

                var minCost = Int.MAX_VALUE
                var minLatch = Latch.NONE
                val atEnd = position + 1 >= contents.length

                val sets = arrayOf(Charset.A, Charset.B)
                for (i in 0..1) {
                    if (canEncode(contents, sets[i], position)) {
                        var cost = 1
                        var latch = Latch.NONE
                        if (charset != sets[i]) {
                            cost++
                            latch = Latch.valueOf(sets[i].toString())
                        }
                        if (!atEnd) {
                            cost += encode(contents, sets[i], position + 1)
                        }
                        if (cost < minCost) {
                            minCost = cost
                            minLatch = latch
                        }
                        cost = 1
                        if (charset == sets[(i + 1) % 2]) {
                            cost++
                            latch = Latch.SHIFT
                            if (!atEnd) {
                                cost += encode(contents, charset, position + 1)
                            }
                            if (cost < minCost) {
                                minCost = cost
                                minLatch = latch
                            }
                        }
                    }
                }
                if (canEncode(contents, Charset.C, position)) {
                    var cost = 1
                    var latch = Latch.NONE
                    if (charset != Charset.C) {
                        cost++
                        latch = Latch.C
                    }
                    val advance = if (contents[position] == ESCAPE_FNC_1) 1 else 2
                    if (position + advance < contents.length) {
                        cost += encode(contents, Charset.C, position + advance)
                    }
                    if (cost < minCost) {
                        minCost = cost
                        minLatch = latch
                    }
                }
                if (minCost == Int.MAX_VALUE) {
                    throw IllegalArgumentException("Bad character in input: ASCII value=" + contents[position].code)
                }
                memoizedCost!![charset.ordinal][position] = minCost
                minPath!![charset.ordinal][position] = minLatch
                return minCost
            }

            companion object {

                const val A = " !\"#\$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_\u0000\u0001\u0002\u0003\u0004\u0005\u0006\u0007\u0008\u0009\u000A\u000B\u000C\u000D\u000E\u000F\u0010\u0011\u0012\u0013\u0014\u0015\u0016\u0017\u0018\u0019\u001A\u001B\u001C\u001D\u001E\u001F\u00FF"
                const val B = " !\"#\$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`abcdefghijklmnopqrstuvwxyz{|}~\u007F\u00FF"

                private const val CODE_SHIFT = 98

                private fun addPattern(
                    patterns: MutableCollection<IntArray>,
                    patternIndex: Int,
                    checkSum: IntArray,
                    checkWeight: IntArray,
                    position: Int
                ) {
                    patterns.add(Code128Reader.CODE_PATTERNS[patternIndex])
                    if (position != 0) {
                        checkWeight[0]++
                    }
                    checkSum[0] += patternIndex * checkWeight[0]
                }

                private fun isDigit(c: Char): Boolean {
                    return c in '0'..'9'
                }
            }
        }
    }
}
