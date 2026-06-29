/*
 * SingleByteCharset — drives any single-byte charset from a generated 256-char
 * decode table. Table char U+FFFF marks "this byte value is undefined".
 *
 * The encode map (char -> byte) is built once at init by inverting the decode
 * table. On a collision the LOWER byte value wins (the table is iterated 0..255
 * ascending and the first mapping for a char is kept), matching the convention
 * used by the generator.
 */
package io.github.yuroyami.kiteqr.common.charset

/**
 * @param name     canonical charset name (the one ZXing's Charset.name() returns)
 * @param aliases  additional ECI/Java alias names this charset answers to
 * @param decode   exactly 256 chars; index = byte value, value = char, U+FFFF = undefined
 */
internal class SingleByteCharset(
    override val name: String,
    val aliases: List<String>,
    private val decode: String,
) : KiteCharset {

    // char.code -> byte value (0..255). -1 means unmappable.
    private val encodeMap: IntArray = IntArray(0x10000) { -1 }

    init {
        require(decode.length == 256) { "$name decode table must be 256 chars, was ${decode.length}" }
        for (b in 0..255) {
            val c = decode[b].code
            if (c != 0xFFFF && encodeMap[c] == -1) {
                encodeMap[c] = b
            }
        }
    }

    override fun encode(text: String): ByteArray {
        val out = ByteArray(text.length)
        for (i in text.indices) {
            val b = encodeMap[text[i].code]
            out[i] = (if (b >= 0) b else 0x3F).toByte() // unmappable -> '?'
        }
        return out
    }

    override fun decode(bytes: ByteArray, offset: Int, length: Int): String {
        val sb = StringBuilder(length)
        for (i in 0 until length) {
            val c = decode[bytes[offset + i].toInt() and 0xFF]
            sb.append(if (c.code == 0xFFFF) '�' else c)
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
