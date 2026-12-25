/*
 * DoubleByteCharset: generic DBCS walker (Shift_JIS, Big5, EUC-KR, GBK/GB18030
 * BMP coverage). Driven by three generated structures:
 *
 *   - singleByte: 256-char String. For a byte value that stands alone (i.e. is
 *     not a lead byte and decodes by itself), gives its Char; U+FFFF = the byte
 *     does not decode on its own.
 *   - leadBytes:  IntArray of byte values (0..255) that introduce a 2-byte pair.
 *   - rows:       map lead byte -> 256-char String mapping the trail byte to a
 *     Char; U+FFFF = that lead+trail pair is undefined.
 *
 * Decode walk: at each byte, if it is a lead byte, consume the next byte as the
 * trail and look up rows[lead][trail]; otherwise decode it via singleByte. An
 * undecodable unit (unknown single byte, lead with no trail, or undefined pair)
 * yields U+FFFD.
 *
 * Encode: the char->bytes map is built once at init by inverting both the
 * singleByte table and every row (lower code point wins on a 2-byte collision;
 * single-byte mappings always take precedence for a given char). Unmappable
 * chars encode to '?' (0x3F), exactly like String.getBytes(charset) on the JVM.
 *
 * GB18030 4-byte sequences are supported via `fourByteRanges` (a run-length
 * table over the 4-byte linear index space) plus a closed-form mapping for the
 * supplementary planes. Charsets without 4-byte forms pass an empty array and
 * skip that path entirely.
 */
package io.github.yuroyami.kiteqr.common.charset

/**
 * @param name        canonical charset name
 * @param aliases     additional ECI/Java alias names
 * @param singleByte  256-char String: standalone byte -> Char (U+FFFF = none)
 * @param leadBytes   byte values that start a 2-byte sequence
 * @param rows        lead byte -> 256-char row String (trail -> Char, U+FFFF = undefined)
 * @param encodeOverrides flattened [cp, packedBytes, ...] pairs that force the
 *        encode map for code points the JVM encodes asymmetrically (e.g.
 *        Shift_JIS U+00A5 -> 0x5C, U+203E -> 0x7E, where decode keeps the lower
 *        cp but the JVM encoder still maps these aliases). packedBytes is a
 *        single byte (0x00..0xFF) or (lead shl 8) or trail.
 */
internal class DoubleByteCharset(
    override val name: String,
    val aliases: List<String>,
    private val singleByte: String,
    private val leadBytes: IntArray,
    private val rows: Map<Int, String>,
    private val encodeOverrides: IntArray = IntArray(0),
    private val fourByteRanges: IntArray = IntArray(0),
) : KiteCharset {

    private val isLead = BooleanArray(256)

    init {
        require(singleByte.length == 256) { "$name singleByte table must be 256 chars" }
        for (lb in leadBytes) isLead[lb] = true
    }

    // char.code -> packed encoding. -1 = unmappable.
    //   single byte b      -> b               (0x00..0xFF)
    //   pair (lead, trail) -> (lead shl 8) or trail   (>= 0x100)
    //
    // Built on first use: this is 256 KB, and a consumer that only ever decodes
    // (or only resolves the charset by name) should not pay for it.
    private val encodeMap: IntArray by lazy {
        val map = IntArray(0x10000) { -1 }
        // Invert single-byte mappings first; these win for their chars.
        for (b in 0..255) {
            val c = singleByte[b].code
            if (c != UNDEFINED_CHAR && map[c] == -1) map[c] = b
        }
        // Invert 2-byte rows. Iterate lead then trail ascending so the lower
        // code point (lower lead, then lower trail) wins on collision. Do not
        // overwrite an existing (single-byte or earlier-pair) mapping.
        val sortedLeads = leadBytes.sorted()
        for (lead in sortedLeads) {
            val row = rows[lead] ?: continue
            require(row.length == 256) { "$name row for lead $lead must be 256 chars" }
            for (trail in 0..255) {
                val c = row[trail].code
                if (c != UNDEFINED_CHAR && map[c] == -1) {
                    map[c] = (lead shl 8) or trail
                }
            }
        }
        // Apply encode-only overrides last (JVM-parity for asymmetric aliases).
        var k = 0
        while (k + 1 < encodeOverrides.size) {
            map[encodeOverrides[k]] = encodeOverrides[k + 1]
            k += 2
        }
        map
    }

    override fun encode(text: String): ByteArray {
        // Worst case every code point is a 4-byte sequence.
        val tmp = ByteArray(text.codePointCount() * 4)
        var o = 0
        text.forEachCodePoint { cp ->
            val e = if (cp <= 0xFFFF) encodeMap[cp] else -1
            when {
                e > 0xFF -> {                                  // lead + trail
                    tmp[o++] = ((e ushr 8) and 0xFF).toByte()
                    tmp[o++] = (e and 0xFF).toByte()
                }
                e >= 0 -> tmp[o++] = e.toByte()                // single byte
                else -> {
                    val lin = linearForCodePoint(cp)
                    if (lin < 0) {
                        tmp[o++] = SUBSTITUTE_BYTE.toByte()    // '?'
                    } else {
                        // b1 0x81..0xFE, b2 0x30..0x39, b3 0x81..0xFE, b4 0x30..0x39
                        tmp[o++] = (0x81 + lin / 12600).toByte()
                        tmp[o++] = (0x30 + (lin / 1260) % 10).toByte()
                        tmp[o++] = (0x81 + (lin / 10) % 126).toByte()
                        tmp[o++] = (0x30 + lin % 10).toByte()
                    }
                }
            }
        }
        return tmp.copyOf(o)
    }

    override fun decode(bytes: ByteArray, offset: Int, length: Int): String {
        val sb = StringBuilder(length)
        var i = 0
        while (i < length) {
            val b = bytes[offset + i].toInt() and 0xFF
            if (isLead[b]) {
                if (i + 1 >= length) {                         // lead with no trail
                    sb.append(REPLACEMENT_CHAR)
                    i++
                    continue
                }
                val trail = bytes[offset + i + 1].toInt() and 0xFF
                // A trail in 0x30..0x39 under a 4-byte-capable charset marks a
                // 4-byte sequence rather than a 2-byte pair (GB18030).
                if (hasFourByte && trail in 0x30..0x39) {
                    if (i + 3 < length) {
                        val b3 = bytes[offset + i + 2].toInt() and 0xFF
                        val b4 = bytes[offset + i + 3].toInt() and 0xFF
                        val cp = codePointForFourBytes(b, trail, b3, b4)
                        if (cp >= 0) {
                            if (cp > 0xFFFF) {
                                val v = cp - 0x10000
                                sb.append((0xD800 + (v shr 10)).toChar())
                                sb.append((0xDC00 + (v and 0x3FF)).toChar())
                            } else {
                                sb.append(cp.toChar())
                            }
                            i += 4
                            continue
                        }
                    }
                    // One replacement for the whole broken sequence
                    sb.append(REPLACEMENT_CHAR)
                    val third = if (i + 2 < length) bytes[offset + i + 2].toInt() and 0xFF else 0
                    i += minOf(if (third in 0x81..0xFE) 4 else 3, length - i)
                    continue
                }
                val c = rows[b]?.get(trail)?.code ?: UNDEFINED_CHAR
                sb.append(if (c == UNDEFINED_CHAR) REPLACEMENT_CHAR else c.toChar())
                // After an undefined pair, read the second byte again if it can start something itself
                val readAgain = c == UNDEFINED_CHAR &&
                    (if (hasFourByte) trail < 0x30 else isLead[trail] || singleByte[trail].code != UNDEFINED_CHAR)
                i += if (readAgain) 1 else 2
            } else {
                val c = singleByte[b].code
                sb.append(if (c == UNDEFINED_CHAR) REPLACEMENT_CHAR else c.toChar())
                i++
            }
        }
        return sb.toString()
    }

    override fun canEncode(text: String): Boolean {
        var ok = true
        text.forEachCodePoint { cp ->
            if (ok) {
                val mapped = cp <= 0xFFFF && encodeMap[cp] >= 0
                if (!mapped && linearForCodePoint(cp) < 0) ok = false
            }
        }
        return ok
    }

    // ---- GB18030 4-byte support -------------------------------------------
    //
    // Sequences are a linear index space:
    //   linear = ((b1-0x81)*10 + (b2-0x30))*1260 + (b3-0x81)*10 + (b4-0x30)
    // BMP code points map through `fourByteRanges`, a flattened run-length table
    // of [linearStart, cpStart, count]. Everything at or above linear 189000 is
    // the supplementary planes, which map by a plain offset and need no table.

    private val hasFourByte: Boolean get() = fourByteRanges.isNotEmpty()

    /** Linear index for [cp] via the 4-byte form, or -1 if it has none. */
    private fun linearForCodePoint(cp: Int): Int {
        if (!hasFourByte) return -1
        if (cp > 0xFFFF) {
            return if (cp <= 0x10FFFF) SUPPLEMENTARY_LINEAR_BASE + (cp - 0x10000) else -1
        }
        var i = 0
        while (i + 2 < fourByteRanges.size) {
            val cpStart = fourByteRanges[i + 1]
            val count = fourByteRanges[i + 2]
            if (cp >= cpStart && cp < cpStart + count) return fourByteRanges[i] + (cp - cpStart)
            i += 3
        }
        return -1
    }

    /** Code point for a 4-byte sequence, or -1 if the sequence is not valid. */
    private fun codePointForFourBytes(b1: Int, b2: Int, b3: Int, b4: Int): Int {
        if (b1 !in 0x81..0xFE || b2 !in 0x30..0x39 || b3 !in 0x81..0xFE || b4 !in 0x30..0x39) return -1
        val lin = ((b1 - 0x81) * 10 + (b2 - 0x30)) * 1260 + (b3 - 0x81) * 10 + (b4 - 0x30)
        if (lin >= SUPPLEMENTARY_LINEAR_BASE) {
            val cp = 0x10000 + (lin - SUPPLEMENTARY_LINEAR_BASE)
            return if (cp <= 0x10FFFF) cp else -1
        }
        var i = 0
        while (i + 2 < fourByteRanges.size) {
            val linStart = fourByteRanges[i]
            val count = fourByteRanges[i + 2]
            if (lin >= linStart && lin < linStart + count) return fourByteRanges[i + 1] + (lin - linStart)
            i += 3
        }
        return -1
    }

    private companion object {
        /** Linear index of U+10000; above this the mapping is a plain offset. */
        const val SUPPLEMENTARY_LINEAR_BASE = 189000
    }
}
