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

package io.github.yuroyami.kiteqr.qrcode.encoder

import io.github.yuroyami.kiteqr.WriterException
import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.common.ECIEncoderSet
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.qrcode.decoder.ErrorCorrectionLevel
import io.github.yuroyami.kiteqr.qrcode.decoder.Mode
import io.github.yuroyami.kiteqr.qrcode.decoder.Version

/**
 * Encoder that encodes minimally
 *
 * Algorithm:
 *
 * The eleventh commandment was "Thou Shalt Compute" or "Thou Shalt Not Compute" - I forget which (Alan Perilis).
 *
 * This implementation computes. As an alternative, the QR-Code specification suggests heuristics like this one:
 *
 * If initial input data is in the exclusive subset of the Alphanumeric character set AND if there are less than
 * [6,7,8] characters followed by data from the remainder of the 8-bit byte character set, THEN select the 8-
 * bit byte mode ELSE select Alphanumeric mode;
 *
 * This is probably right for 99.99% of cases but there is at least this one counter example: The string "AAAAAAa"
 * encodes 2 bits smaller as ALPHANUMERIC(AAAAAA), BYTE(a) than by encoding it as BYTE(AAAAAAa).
 * Perhaps that is the only counter example but without having proof, it remains unclear.
 *
 * ECI switching:
 *
 * In multi language content the algorithm selects the most compact representation using ECI modes.
 * For example the most compact representation of the string "ŐŜ" (O-double-acute, S-circumflex) is
 * ECI(UTF-8), BYTE(ŐŜ) while prepending one or more times the same leading character as in
 * "ŐŐŜ", the most compact representation uses two ECIs so that the string is encoded as
 * ECI(ISO-8859-2), BYTE(ŐŐ), ECI(ISO-8859-3), BYTE(Ŝ).
 *
 */
internal class MinimalEncoder
/**
 * Creates a MinimalEncoder
 *
 * @param stringToEncode The string to encode
 * @param priorityCharset The preferred [KiteCharset]. When the value of the argument is null, the algorithm
 *   chooses charsets that leads to a minimal representation. Otherwise the algorithm will use the priority
 *   charset to encode any character in the input that can be encoded by it if the charset is among the
 *   supported charsets.
 * @param isGS1 `true` if a FNC1 is to be prepended; `false` otherwise
 * @param ecLevel The error correction level.
 * @see ResultList.getVersion
 */
(
    private val stringToEncode: String,
    priorityCharset: KiteCharset?,
    private val isGS1: Boolean,
    private val ecLevel: ErrorCorrectionLevel
) {

    internal enum class VersionSize(private val description: String) {
        SMALL("version 1-9"),
        MEDIUM("version 10-26"),
        LARGE("version 27-40");

        override fun toString(): String {
            return description
        }
    }

    private val encoders: ECIEncoderSet = ECIEncoderSet(stringToEncode, priorityCharset, -1)

    /**
     * Index 0 is ISO-8859-1 as the default of QR Code, which has no ECI at the start. Readers guess the character set
     * then, often wrongly, so it is only used for ASCII. This extra index after the encoders is ISO-8859-1 with ECI.
     */
    private val explicitLatin1 = encoders.length()
    private val charsetCount = encoders.length() + 1

    private fun encoderIndex(charsetIndex: Int): Int = if (charsetIndex == explicitLatin1) 0 else charsetIndex

    fun encode(version: Version?): ResultList {
        if (!canFit(version ?: Version.getVersionForNumber(40))) {
            throw WriterException(if (version == null) "Data too big for any version" else "Data too big for requested version")
        }
        if (version == null) { // compute minimal encoding trying the three version sizes.
            val versions = arrayOf(
                getVersion(VersionSize.SMALL),
                getVersion(VersionSize.MEDIUM),
                getVersion(VersionSize.LARGE)
            )
            val results = arrayOf(
                encodeSpecificVersion(versions[0]),
                encodeSpecificVersion(versions[1]),
                encodeSpecificVersion(versions[2])
            )
            var smallestSize = Int.MAX_VALUE
            var smallestResult = -1
            for (i in 0 until 3) {
                val size = results[i].getSize()
                if (Encoder.willFit(size, versions[i], ecLevel) && size < smallestSize) {
                    smallestSize = size
                    smallestResult = i
                }
            }
            if (smallestResult < 0) {
                throw WriterException("Data too big for any version")
            }
            return results[smallestResult]
        } else { // compute minimal encoding for a given version
            val result = encodeSpecificVersion(version)
            if (!Encoder.willFit(result.getSize(), getVersion(getVersionSize(result.getVersion())), ecLevel)) {
                throw WriterException("Data too big for requested version")
            }
            return result
        }
    }

    /** False if the text cannot fit even without headers. The search needs much time and memory for a long text. */
    private fun canFit(version: Version): Boolean {
        val codewords = version.getTotalCodewords() - version.getECBlocksForLevel(ecLevel).getTotalECCodewords()
        val capacity = codewords * 8L * 6
        var size = 0L // in sixths of a bit
        for (c in stringToEncode) {
            size += when {
                c in '0'..'9' -> 20 // three in ten bits
                Encoder.getAlphanumericCode(c.code) != -1 -> 33 // two in eleven bits
                else -> 48 // at least one byte
            }
            if (size > capacity) {
                return false
            }
        }
        return true
    }

    fun addEdge(edges: Array<Array<Array<Edge?>>>, position: Int, edge: Edge) {
        val vertexIndex = position + edge.characterLength
        val modeEdges = edges[vertexIndex][edge.charsetEncoderIndex]
        val modeOrdinal = getCompactedOrdinal(edge.mode)
        if (modeEdges[modeOrdinal] == null || modeEdges[modeOrdinal]!!.cachedTotalSize > edge.cachedTotalSize) {
            modeEdges[modeOrdinal] = edge
        }
    }

    fun addEdges(version: Version, edges: Array<Array<Array<Edge?>>>, from: Int, previous: Edge?) {
        // A surrogate pair is one character: its halves cannot be encoded on their own
        val characterLength = ECIEncoderSet.characterLengthAt(stringToEncode, from)
        val character = stringToEncode.substring(from, from + characterLength)
        var start = 0
        var end = charsetCount
        val priorityEncoderIndex = encoders.getPriorityEncoderIndex()
        if (priorityEncoderIndex >= 0 && encoders.canEncode(character, priorityEncoderIndex)) {
            start = priorityEncoderIndex
            end = priorityEncoderIndex + 1
        }

        for (charset in start until end) {
            // ISO-8859-1 without ECI is for ASCII only
            val i = if (charset == 0 && character[0].code > 0x7F) explicitLatin1 else charset
            if (encoders.canEncode(character, encoderIndex(i))) {
                addEdge(edges, from, Edge(Mode.BYTE, from, i, characterLength, previous, version))
            }
        }
        if (characterLength == 2) {
            return // only BYTE mode has characters outside the Basic Multilingual Plane
        }

        if (canEncode(Mode.KANJI, stringToEncode[from])) {
            addEdge(edges, from, Edge(Mode.KANJI, from, 0, 1, previous, version))
        }

        val inputLength = stringToEncode.length
        if (isAlphanumericAt(from)) {
            addEdge(
                edges, from,
                Edge(
                    Mode.ALPHANUMERIC, from, 0,
                    if (from + 1 >= inputLength || !isAlphanumericAt(from + 1)) 1 else 2,
                    previous, version
                )
            )
        }

        if (canEncode(Mode.NUMERIC, stringToEncode[from])) {
            addEdge(
                edges, from,
                Edge(
                    Mode.NUMERIC, from, 0,
                    if (from + 1 >= inputLength || !canEncode(Mode.NUMERIC, stringToEncode[from + 1])) 1
                    else if (from + 2 >= inputLength || !canEncode(Mode.NUMERIC, stringToEncode[from + 2])) 2
                    else 3,
                    previous, version
                )
            )
        }
    }

    /** "%" is left to the other modes in GS1 codes, because it stands for FNC1 in alphanumeric mode. */
    private fun isAlphanumericAt(index: Int): Boolean {
        val c = stringToEncode[index]
        return canEncode(Mode.ALPHANUMERIC, c) && !(isGS1 && c == '%')
    }

    fun encodeSpecificVersion(version: Version): ResultList {

        /* A vertex represents a tuple of a position in the input, a mode and a character encoding where position 0
         * denotes the position left of the first character, 1 the position left of the second character and so on.
         * Likewise the end vertices are located after the last character at position stringToEncode.length().
         *
         * An edge leading to such a vertex encodes one or more of the characters left of the position that the vertex
         * represents and encodes it in the same encoding and mode as the vertex on which the edge ends. In other words,
         * all edges leading to a particular vertex encode the same characters in the same mode with the same character
         * encoding. They differ only by their source vertices who are all located at i+1 minus the number of encoded
         * characters.
         *
         * The edges leading to a vertex are stored in such a way that there is a fast way to enumerate the edges ending
         * on a particular vertex.
         *
         * The algorithm processes the vertices in order of their position thereby performing the following:
         *
         * For every vertex at position i the algorithm enumerates the edges ending on the vertex and removes all but the
         * shortest from that list.
         * Then it processes the vertices for the position i+1. If i+1 == stringToEncode.length() then the algorithm ends
         * and chooses the the edge with the smallest size from any of the edges leading to vertices at this position.
         * Otherwise the algorithm computes all possible outgoing edges for the vertices at the position i+1
         *
         * See the Java source for the worked examples.
         */

        val inputLength = stringToEncode.length

        // Array that represents vertices. There is a vertex for every character, encoding and mode. The vertex contains
        // a list of all edges that lead to it that have the same encoding and mode.
        // The lists are created lazily

        // The last dimension in the array below encodes the 4 modes KANJI, ALPHANUMERIC, NUMERIC and BYTE via the
        // function getCompactedOrdinal(Mode)
        val edges: Array<Array<Array<Edge?>>> =
            Array(inputLength + 1) { Array(charsetCount) { arrayOfNulls<Edge>(4) } }
        addEdges(version, edges, 0, null)

        for (i in 1..inputLength) {
            for (j in 0 until charsetCount) {
                for (k in 0 until 4) {
                    if (edges[i][j][k] != null && i < inputLength) {
                        addEdges(version, edges, i, edges[i][j][k])
                    }
                }
            }
        }
        var minimalJ = -1
        var minimalK = -1
        var minimalSize = Int.MAX_VALUE
        for (j in 0 until charsetCount) {
            for (k in 0 until 4) {
                if (edges[inputLength][j][k] != null) {
                    val edge = edges[inputLength][j][k]!!
                    if (edge.cachedTotalSize < minimalSize) {
                        minimalSize = edge.cachedTotalSize
                        minimalJ = j
                        minimalK = k
                    }
                }
            }
        }
        if (minimalJ < 0) {
            throw WriterException("Internal error: failed to encode \"$stringToEncode\"")
        }
        return ResultList(version, edges[inputLength][minimalJ][minimalK]!!)
    }

    inner class Edge(
        val mode: Mode,
        val fromPosition: Int,
        charsetEncoderIndex: Int,
        val characterLength: Int,
        val previous: Edge?,
        version: Version
    ) {
        val charsetEncoderIndex: Int
        val cachedTotalSize: Int

        init {
            this.charsetEncoderIndex = if (mode == Mode.BYTE || previous == null) charsetEncoderIndex
            else previous.charsetEncoderIndex // inherit the encoding if not of type BYTE

            var size = if (previous != null) previous.cachedTotalSize else 0

            val needECI = mode == Mode.BYTE &&
                (previous == null && this.charsetEncoderIndex != 0) || // at the beginning and charset is not ISO-8859-1
                (previous != null && this.charsetEncoderIndex != previous.charsetEncoderIndex)

            if (previous == null || mode != previous.mode || needECI) {
                size += 4 + mode.getCharacterCountBits(version)
            }
            when (mode) {
                Mode.KANJI -> size += 13
                Mode.ALPHANUMERIC -> size += if (characterLength == 1) 6 else 11
                Mode.NUMERIC -> size += if (characterLength == 1) 4 else if (characterLength == 2) 7 else 10
                Mode.BYTE -> {
                    size += 8 * encoders.encode(
                        stringToEncode.substring(fromPosition, fromPosition + characterLength),
                        encoderIndex(this.charsetEncoderIndex)
                    ).size
                    if (needECI) {
                        size += 4 + 8 // the ECI assignment numbers for ISO-8859-x, UTF-8 and UTF-16 are all 8 bit long
                    }
                }
                else -> {}
            }
            cachedTotalSize = size
        }
    }

    inner class ResultList(version: Version, solution: Edge) {

        private val list: MutableList<ResultNode> = ArrayList()
        private val version: Version

        init {
            var length = 0
            var current: Edge? = solution
            var containsECI = false

            while (current != null) {
                length += current.characterLength
                val previous = current.previous

                val needECI = current.mode == Mode.BYTE &&
                    (previous == null && current.charsetEncoderIndex != 0) || // at the beginning and charset is not ISO-8859-1
                    (previous != null && current.charsetEncoderIndex != previous.charsetEncoderIndex)

                if (needECI) {
                    containsECI = true
                }

                if (previous == null || previous.mode != current.mode || needECI) {
                    list.add(0, ResultNode(current.mode, current.fromPosition, current.charsetEncoderIndex, length))
                    length = 0
                }

                if (needECI) {
                    list.add(0, ResultNode(Mode.ECI, current.fromPosition, current.charsetEncoderIndex, 0))
                }
                current = previous
            }

            // prepend FNC1 if needed. If the bits contain an ECI then the FNC1 must be preceeded by an ECI.
            // If there is no ECI at the beginning then we put an ECI to the default charset (ISO-8859-1)
            if (isGS1) {
                var first = list[0]
                if (first.mode != Mode.ECI && containsECI) {
                    // prepend a default character set ECI
                    list.add(0, ResultNode(Mode.ECI, 0, 0, 0))
                }
                first = list[0]
                // prepend or insert a FNC1_FIRST_POSITION after the ECI (if any)
                list.add(
                    if (first.mode != Mode.ECI) 0 else 1,
                    ResultNode(Mode.FNC1_FIRST_POSITION, 0, 0, 0)
                )
            }

            // set version to smallest version into which the bits fit.
            var versionNumber = version.getVersionNumber()
            val lowerLimit: Int
            val upperLimit: Int
            when (getVersionSize(version)) {
                VersionSize.SMALL -> {
                    lowerLimit = 1
                    upperLimit = 9
                }
                VersionSize.MEDIUM -> {
                    lowerLimit = 10
                    upperLimit = 26
                }
                VersionSize.LARGE -> {
                    lowerLimit = 27
                    upperLimit = 40
                }
            }
            val size = getSize(version)
            // increase version if needed
            while (versionNumber < upperLimit &&
                !Encoder.willFit(size, Version.getVersionForNumber(versionNumber), ecLevel)
            ) {
                versionNumber++
            }
            // shrink version if possible
            while (versionNumber > lowerLimit &&
                Encoder.willFit(size, Version.getVersionForNumber(versionNumber - 1), ecLevel)
            ) {
                versionNumber--
            }
            this.version = Version.getVersionForNumber(versionNumber)
        }

        /**
         * returns the size in bits
         */
        fun getSize(): Int {
            return getSize(version)
        }

        private fun getSize(version: Version): Int {
            var result = 0
            for (resultNode in list) {
                result += resultNode.getSize(version)
            }
            return result
        }

        /**
         * appends the bits
         */
        fun getBits(bits: BitArray) {
            for (resultNode in list) {
                resultNode.getBits(bits)
            }
        }

        fun getVersion(): Version {
            return version
        }

        override fun toString(): String {
            val result = StringBuilder()
            var previous: ResultNode? = null
            for (current in list) {
                if (previous != null) {
                    result.append(",")
                }
                result.append(current.toString())
                previous = current
            }
            return result.toString()
        }

        inner class ResultNode(
            val mode: Mode,
            private val fromPosition: Int,
            private val charsetEncoderIndex: Int,
            private val characterLength: Int
        ) {

            /**
             * returns the size in bits
             */
            fun getSize(version: Version): Int {
                var size = 4 + mode.getCharacterCountBits(version)
                when (mode) {
                    Mode.KANJI -> size += 13 * characterLength
                    Mode.ALPHANUMERIC -> {
                        size += (characterLength / 2) * 11
                        size += if ((characterLength % 2) == 1) 6 else 0
                    }
                    Mode.NUMERIC -> {
                        size += (characterLength / 3) * 10
                        val rest = characterLength % 3
                        size += if (rest == 1) 4 else if (rest == 2) 7 else 0
                    }
                    Mode.BYTE -> size += 8 * getCharacterCountIndicator()
                    Mode.ECI -> size += 8 // the ECI assignment numbers for ISO-8859-x, UTF-8 and UTF-16 are all 8 bit long
                    else -> {}
                }
                return size
            }

            /**
             * returns the length in characters according to the specification (differs from getCharacterLength() in BYTE mode
             * for multi byte encoded characters)
             */
            private fun getCharacterCountIndicator(): Int {
                return if (mode == Mode.BYTE)
                    encoders.encode(
                        stringToEncode.substring(fromPosition, fromPosition + characterLength),
                        encoderIndex(charsetEncoderIndex)
                    ).size
                else characterLength
            }

            /**
             * appends the bits
             */
            fun getBits(bits: BitArray) {
                bits.appendBits(mode.getBits(), 4)
                if (characterLength > 0) {
                    val length = getCharacterCountIndicator()
                    bits.appendBits(length, mode.getCharacterCountBits(version))
                }
                if (mode == Mode.ECI) {
                    bits.appendBits(encoders.getECIValue(encoderIndex(charsetEncoderIndex)), 8)
                } else if (characterLength > 0) {
                    // append data
                    Encoder.appendBytes(
                        stringToEncode.substring(fromPosition, fromPosition + characterLength), mode, bits,
                        encoders.getCharset(encoderIndex(charsetEncoderIndex))
                    )
                }
            }

            override fun toString(): String {
                val result = StringBuilder()
                result.append(mode).append('(')
                if (mode == Mode.ECI) {
                    result.append(encoders.getCharset(encoderIndex(charsetEncoderIndex)).name)
                } else {
                    result.append(makePrintable(stringToEncode.substring(fromPosition, fromPosition + characterLength)))
                }
                result.append(')')
                return result.toString()
            }

            private fun makePrintable(s: String): String {
                val result = StringBuilder()
                for (i in s.indices) {
                    if (s[i].code < 32 || s[i].code > 126) {
                        result.append('.')
                    } else {
                        result.append(s[i])
                    }
                }
                return result.toString()
            }
        }
    }

    companion object {

        /**
         * Encodes the string minimally
         *
         * @param stringToEncode The string to encode
         * @param version The preferred [Version]. A minimal version is computed (see
         *   [ResultList.getVersion] method) when the value of the argument is null
         * @param priorityCharset The preferred [KiteCharset]. When the value of the argument is null, the algorithm
         *   chooses charsets that leads to a minimal representation. Otherwise the algorithm will use the priority
         *   charset to encode any character in the input that can be encoded by it if the charset is among the
         *   supported charsets.
         * @param isGS1 `true` if a FNC1 is to be prepended; `false` otherwise
         * @param ecLevel The error correction level.
         * @return An instance of `ResultList` representing the minimal solution.
         * @see ResultList.getBits
         * @see ResultList.getVersion
         * @see ResultList.getSize
         */
        fun encode(
            stringToEncode: String,
            version: Version?,
            priorityCharset: KiteCharset?,
            isGS1: Boolean,
            ecLevel: ErrorCorrectionLevel
        ): ResultList {
            return MinimalEncoder(stringToEncode, priorityCharset, isGS1, ecLevel).encode(version)
        }

        fun getVersionSize(version: Version): VersionSize {
            return if (version.getVersionNumber() <= 9) VersionSize.SMALL
            else if (version.getVersionNumber() <= 26) VersionSize.MEDIUM
            else VersionSize.LARGE
        }

        fun getVersion(versionSize: VersionSize): Version {
            return when (versionSize) {
                VersionSize.SMALL -> Version.getVersionForNumber(9)
                VersionSize.MEDIUM -> Version.getVersionForNumber(26)
                VersionSize.LARGE -> Version.getVersionForNumber(40)
            }
        }

        fun isNumeric(c: Char): Boolean {
            return c in '0'..'9'
        }

        fun isDoubleByteKanji(c: Char): Boolean {
            return Encoder.isOnlyDoubleByteKanji(c.toString())
        }

        fun isAlphanumeric(c: Char): Boolean {
            return Encoder.getAlphanumericCode(c.code) != -1
        }

        fun getCompactedOrdinal(mode: Mode?): Int {
            if (mode == null) {
                return 0
            }
            return when (mode) {
                Mode.KANJI -> 0
                Mode.ALPHANUMERIC -> 1
                Mode.NUMERIC -> 2
                Mode.BYTE -> 3
                else -> throw IllegalStateException("Illegal mode $mode")
            }
        }
    }

    fun canEncode(mode: Mode, c: Char): Boolean {
        return when (mode) {
            Mode.KANJI -> isDoubleByteKanji(c)
            Mode.ALPHANUMERIC -> isAlphanumeric(c)
            Mode.NUMERIC -> isNumeric(c)
            Mode.BYTE -> true // any character can be encoded as byte(s). Up to the caller to manage splitting into
                              // multiple bytes when String.getBytes(Charset) return more than one byte.
            else -> false
        }
    }
}
