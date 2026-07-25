/*
 * SingleByteCharset — drives any single-byte charset from a generated 256-char
 * decode table. Table char U+FFFF marks "this byte value is undefined".
 *
 * The decode table is authoritative and comes straight from the JVM decoder
 * (see tools/charset-gen). The encode map (char -> byte) is derived from it on
 * first use by inverting the table; on a collision the LOWER byte value wins.
 * Where that inversion would disagree with the JVM's own encoder, the generator
 * emits an entry in `encodeOverrides` so encode() stays byte-identical to
 * String.getBytes(charset).
 */
package io.github.yuroyami.kiteqr.common.charset

/**
 * @param name     canonical charset name (the one ZXing's Charset.name() returns)
 * @param aliases  additional ECI/Java alias names this charset answers to
 * @param decode   exactly 256 chars; index = byte value, value = char, U+FFFF = undefined
 * @param encodeOverrides flattened [codePoint, byte, ...] pairs forcing the encode
 *        map for code points the JVM encodes asymmetrically
 */
internal class SingleByteCharset(
    override val name: String,
    val aliases: List<String>,
    private val decode: String,
    private val encodeOverrides: IntArray = IntArray(0),
) : KiteCharset {

    init {
        require(decode.length == 256) { "$name decode table must be 256 chars, was ${decode.length}" }
    }

    /**
     * Sorted packed entries: `(codePoint shl 8) or byte`, ascending.
     *
     * At most 256 entries, so this is ~1 KB. A dense `IntArray(0x10000)` lookup
     * would be 256 KB per charset and KiteQR registers 19 of them. Built lazily,
     * so merely resolving a charset by name allocates nothing.
     */
    private val encTable: IntArray by lazy {
        val seen = LinkedHashMap<Int, Int>(384)
        for (b in 0..255) {
            val c = decode[b].code
            if (c != UNDEFINED_CHAR && !seen.containsKey(c)) seen[c] = b
        }
        var k = 0
        while (k + 1 < encodeOverrides.size) {
            seen[encodeOverrides[k]] = encodeOverrides[k + 1]
            k += 2
        }
        val packed = IntArray(seen.size)
        var i = 0
        for ((cp, b) in seen) packed[i++] = (cp shl 8) or b
        packed.sort()
        packed
    }

    /** Byte for [cp], or -1 if this charset cannot represent it. */
    private fun byteFor(cp: Int): Int {
        if (cp > 0xFFFF) return -1
        val t = encTable
        var lo = 0
        var hi = t.size - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val midCp = t[mid] ushr 8
            when {
                midCp < cp -> lo = mid + 1
                midCp > cp -> hi = mid - 1
                else -> return t[mid] and 0xFF
            }
        }
        return -1
    }

    override fun encode(text: String): ByteArray {
        val out = ByteArray(text.codePointCount())
        var oi = 0
        text.forEachCodePoint { cp ->
            val b = byteFor(cp)
            out[oi++] = (if (b >= 0) b else SUBSTITUTE_BYTE).toByte()
        }
        return out
    }

    override fun decode(bytes: ByteArray, offset: Int, length: Int): String {
        val sb = StringBuilder(length)
        for (i in 0 until length) {
            val c = decode[bytes[offset + i].toInt() and 0xFF]
            sb.append(if (c.code == UNDEFINED_CHAR) REPLACEMENT_CHAR else c)
        }
        return sb.toString()
    }

    override fun canEncode(text: String): Boolean {
        var ok = true
        text.forEachCodePoint { cp -> if (ok && byteFor(cp) < 0) ok = false }
        return ok
    }
}
