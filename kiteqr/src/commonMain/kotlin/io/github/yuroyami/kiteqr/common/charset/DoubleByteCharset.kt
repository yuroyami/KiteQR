/*
 * DoubleByteCharset — generic DBCS walker (Shift_JIS, Big5, EUC-KR, GBK/GB18030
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
 * NOTE (GB18030 4-byte gap): this walker only covers the BMP / 1- and 2-byte
 * encodings. GB18030's 4-byte sequences map the Unicode supplementary planes
 * (and a handful of BMP code points); those are intentionally NOT generated
 * here. QR Kanji/byte modes never need them, and the 2-byte table matches
 * ZXing's GB2312/GBK usage. TODO: add the 4-byte ranges if full GB18030
 * round-tripping is ever required.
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
    leadBytes: IntArray,
    private val rows: Map<Int, String>,
    encodeOverrides: IntArray = IntArray(0),
) : KiteCharset {

    private val isLead = BooleanArray(256)

    // char.code -> packed encoding. -1 = unmappable.
    //   single byte b      -> b               (0x00..0xFF)
    //   pair (lead, trail) -> (lead shl 8) or trail   (>= 0x100)
    private val encodeMap: IntArray = IntArray(0x10000) { -1 }

    init {
        require(singleByte.length == 256) { "$name singleByte table must be 256 chars" }
        for (lb in leadBytes) isLead[lb] = true

        // Invert single-byte mappings first; these win for their chars.
        for (b in 0..255) {
            val c = singleByte[b].code
            if (c != 0xFFFF && encodeMap[c] == -1) encodeMap[c] = b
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
                if (c != 0xFFFF && encodeMap[c] == -1) {
                    encodeMap[c] = (lead shl 8) or trail
                }
            }
        }
        // Apply encode-only overrides last (JVM-parity for asymmetric aliases).
        var k = 0
        while (k + 1 < encodeOverrides.size) {
            encodeMap[encodeOverrides[k]] = encodeOverrides[k + 1]
            k += 2
        }
    }

    override fun encode(text: String): ByteArray {
        // Worst case every char is a 2-byte pair.
        val tmp = ByteArray(text.length * 2)
        var o = 0
        for (i in text.indices) {
            val e = encodeMap[text[i].code]
            when {
                e < 0 -> tmp[o++] = 0x3F                       // '?'
                e <= 0xFF -> tmp[o++] = e.toByte()             // single byte
                else -> {                                      // lead + trail
                    tmp[o++] = ((e ushr 8) and 0xFF).toByte()
                    tmp[o++] = (e and 0xFF).toByte()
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
                    sb.append('�')
                    i++
                    continue
                }
                val trail = bytes[offset + i + 1].toInt() and 0xFF
                val c = rows[b]?.get(trail)?.code ?: 0xFFFF
                sb.append(if (c == 0xFFFF) '�' else c.toChar())
                i += 2
            } else {
                val c = singleByte[b].code
                sb.append(if (c == 0xFFFF) '�' else c.toChar())
                i++
            }
        }
        return sb.toString()
    }

    override fun canEncode(text: String): Boolean {
        for (i in text.indices) {
            if (encodeMap[text[i].code] < 0) return false
        }
        return true
    }
}
