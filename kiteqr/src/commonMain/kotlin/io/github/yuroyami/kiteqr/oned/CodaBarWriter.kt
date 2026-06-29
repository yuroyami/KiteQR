/*
 * Copyright 2011 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../CodaBarWriter.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat

/**
 * This class renders CodaBar as `boolean[]`.
 *
 * @author dsbnatut@gmail.com (Kazuki Nishiura)
 */
class CodaBarWriter : OneDimensionalCodeWriter() {

    override fun getSupportedWriteFormats(): Collection<BarcodeFormat>? {
        return setOf(BarcodeFormat.CODABAR)
    }

    override fun encode(contents: String): BooleanArray {
        var contents = contents

        if (contents.length < 2) {
            // Can't have a start/end guard, so tentatively add default guards
            contents = DEFAULT_GUARD + contents + DEFAULT_GUARD
        } else {
            // Verify input and calculate decoded length.
            val firstChar = contents[0].uppercaseChar()
            val lastChar = contents[contents.length - 1].uppercaseChar()
            val startsNormal = CodaBarReader.arrayContains(START_END_CHARS, firstChar)
            val endsNormal = CodaBarReader.arrayContains(START_END_CHARS, lastChar)
            val startsAlt = CodaBarReader.arrayContains(ALT_START_END_CHARS, firstChar)
            val endsAlt = CodaBarReader.arrayContains(ALT_START_END_CHARS, lastChar)
            if (startsNormal) {
                if (!endsNormal) {
                    throw IllegalArgumentException("Invalid start/end guards: " + contents)
                }
                // else already has valid start/end
            } else if (startsAlt) {
                if (!endsAlt) {
                    throw IllegalArgumentException("Invalid start/end guards: " + contents)
                }
                // else already has valid start/end
            } else {
                // Doesn't start with a guard
                if (endsNormal || endsAlt) {
                    throw IllegalArgumentException("Invalid start/end guards: " + contents)
                }
                // else doesn't end with guard either, so add a default
                contents = DEFAULT_GUARD + contents + DEFAULT_GUARD
            }
        }

        // The start character and the end character are decoded to 10 length each.
        var resultLength = 20
        for (i in 1 until contents.length - 1) {
            if (contents[i].isDigit() || contents[i] == '-' || contents[i] == '$') {
                resultLength += 9
            } else if (CodaBarReader.arrayContains(CHARS_WHICH_ARE_TEN_LENGTH_EACH_AFTER_DECODED, contents[i])) {
                resultLength += 10
            } else {
                throw IllegalArgumentException("Cannot encode : '" + contents[i] + '\'')
            }
        }
        // A blank is placed between each character.
        resultLength += contents.length - 1

        val result = BooleanArray(resultLength)
        var position = 0
        for (index in contents.indices) {
            var c = contents[index].uppercaseChar()
            if (index == 0 || index == contents.length - 1) {
                // The start/end chars are not in the CodaBarReader.ALPHABET.
                when (c) {
                    'T' -> c = 'A'
                    'N' -> c = 'B'
                    '*' -> c = 'C'
                    'E' -> c = 'D'
                }
            }
            var code = 0
            for (i in CodaBarReader.ALPHABET.indices) {
                // Found any, because I checked above.
                if (c == CodaBarReader.ALPHABET[i]) {
                    code = CodaBarReader.CHARACTER_ENCODINGS[i]
                    break
                }
            }
            var color = true
            var counter = 0
            var bit = 0
            while (bit < 7) { // A character consists of 7 digit.
                result[position] = color
                position++
                if (((code shr (6 - bit)) and 1) == 0 || counter == 1) {
                    color = !color // Flip the color.
                    bit++
                    counter = 0
                } else {
                    counter++
                }
            }
            if (index < contents.length - 1) {
                result[position] = false
                position++
            }
        }
        return result
    }

    companion object {
        private val START_END_CHARS = charArrayOf('A', 'B', 'C', 'D')
        private val ALT_START_END_CHARS = charArrayOf('T', 'N', '*', 'E')
        private val CHARS_WHICH_ARE_TEN_LENGTH_EACH_AFTER_DECODED = charArrayOf('/', ':', '+', '.')
        private val DEFAULT_GUARD = START_END_CHARS[0]
    }
}
