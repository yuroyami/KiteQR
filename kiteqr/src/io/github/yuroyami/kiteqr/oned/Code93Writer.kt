/*
 * Copyright 2015 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../Code93Writer.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat

/**
 * This object renders a CODE93 code as a BitMatrix
 */
open class Code93Writer : OneDimensionalCodeWriter() {

    override fun getSupportedWriteFormats(): Collection<BarcodeFormat>? {
        return setOf(BarcodeFormat.CODE_93)
    }

    /**
     * @param contents barcode contents to encode. It should not be encoded for extended characters.
     * @return a `boolean[]` of horizontal pixels (false = white, true = black)
     */
    override fun encode(contents: String): BooleanArray {
        var contents = contents
        contents = convertToExtended(contents)
        val length = contents.length
        if (length > 80) {
            throw IllegalArgumentException(
                "Requested contents should be less than 80 digits long after " +
                    "converting to extended encoding, but got " + length
            )
        }

        //length of code + 2 start/stop characters + 2 checksums, each of 9 bits, plus a termination bar
        val codeWidth = (contents.length + 2 + 2) * 9 + 1

        val result = BooleanArray(codeWidth)

        //start character (*)
        var pos = appendPattern(result, 0, Code93Reader.ASTERISK_ENCODING)

        for (i in 0 until length) {
            val indexInString = Code93Reader.ALPHABET_STRING.indexOf(contents[i])
            pos += appendPattern(result, pos, Code93Reader.CHARACTER_ENCODINGS[indexInString])
        }

        //add two checksums
        val check1 = computeChecksumIndex(contents, 20)
        pos += appendPattern(result, pos, Code93Reader.CHARACTER_ENCODINGS[check1])

        //append the contents to reflect the first checksum added
        contents += Code93Reader.ALPHABET_STRING[check1]

        val check2 = computeChecksumIndex(contents, 15)
        pos += appendPattern(result, pos, Code93Reader.CHARACTER_ENCODINGS[check2])

        //end character (*)
        pos += appendPattern(result, pos, Code93Reader.ASTERISK_ENCODING)

        //termination bar (single black bar)
        result[pos] = true

        return result
    }

    companion object {

        /**
         * @param target output to append to
         * @param pos start position
         * @param pattern pattern to append
         * @param startColor unused
         * @return 9
         */
        @Deprecated("without replacement; intended as an internal-only method")
        fun appendPattern(target: BooleanArray, pos: Int, pattern: IntArray, startColor: Boolean): Int {
            var pos = pos
            for (bit in pattern) {
                target[pos++] = bit != 0
            }
            return 9
        }

        private fun appendPattern(target: BooleanArray, pos: Int, a: Int): Int {
            for (i in 0 until 9) {
                val temp = a and (1 shl (8 - i))
                target[pos + i] = temp != 0
            }
            return 9
        }

        private fun computeChecksumIndex(contents: String, maxWeight: Int): Int {
            var weight = 1
            var total = 0

            for (i in contents.length - 1 downTo 0) {
                val indexInString = Code93Reader.ALPHABET_STRING.indexOf(contents[i])
                total += indexInString * weight
                if (++weight > maxWeight) {
                    weight = 1
                }
            }
            return total % 47
        }

        fun convertToExtended(contents: String): String {
            val length = contents.length
            val extendedContent = StringBuilder(length * 2)
            for (i in 0 until length) {
                val character = contents[i]
                // ($)=a, (%)=b, (/)=c, (+)=d. see Code93Reader.ALPHABET_STRING
                if (character.code == 0) {
                    // NUL: (%)U
                    extendedContent.append("bU")
                } else if (character.code <= 26) {
                    // SOH - SUB: ($)A - ($)Z
                    extendedContent.append('a')
                    extendedContent.append(('A'.code + character.code - 1).toChar())
                } else if (character.code <= 31) {
                    // ESC - US: (%)A - (%)E
                    extendedContent.append('b')
                    extendedContent.append(('A'.code + character.code - 27).toChar())
                } else if (character == ' ' || character == '$' || character == '%' || character == '+') {
                    // space $ % +
                    extendedContent.append(character)
                } else if (character <= ',') {
                    // ! " # & ' ( ) * ,: (/)A - (/)L
                    extendedContent.append('c')
                    extendedContent.append(('A'.code + character.code - '!'.code).toChar())
                } else if (character <= '9') {
                    extendedContent.append(character)
                } else if (character == ':') {
                    // :: (/)Z
                    extendedContent.append("cZ")
                } else if (character <= '?') {
                    // ; - ?: (%)F - (%)J
                    extendedContent.append('b')
                    extendedContent.append(('F'.code + character.code - ';'.code).toChar())
                } else if (character == '@') {
                    // @: (%)V
                    extendedContent.append("bV")
                } else if (character <= 'Z') {
                    // A - Z
                    extendedContent.append(character)
                } else if (character <= '_') {
                    // [ - _: (%)K - (%)O
                    extendedContent.append('b')
                    extendedContent.append(('K'.code + character.code - '['.code).toChar())
                } else if (character == '`') {
                    // `: (%)W
                    extendedContent.append("bW")
                } else if (character <= 'z') {
                    // a - z: (*)A - (*)Z
                    extendedContent.append('d')
                    extendedContent.append(('A'.code + character.code - 'a'.code).toChar())
                } else if (character.code <= 127) {
                    // { - DEL: (%)P - (%)T
                    extendedContent.append('b')
                    extendedContent.append(('P'.code + character.code - '{'.code).toChar())
                } else {
                    throw IllegalArgumentException(
                        "Requested content contains a non-encodable character: '" + character + "'"
                    )
                }
            }
            return extendedContent.toString()
        }
    }
}
