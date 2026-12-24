/*
 * KiteCharset: pure-common-Kotlin replacement for java.nio.charset.Charset,
 * scoped to exactly the character sets QR code (ISO 18004) needs.
 *
 * No java.* at runtime. The four "core" charsets (UTF-8, ISO-8859-1, US-ASCII,
 * UTF-16BE) are hand-coded here with no lookup tables. Every other charset is
 * driven by a generated table (see ./tables/) through SingleByteCharset /
 * DoubleByteCharset, and registered in KiteCharsets below.
 *
 * The API mirrors how ZXing uses Charset:
 *   - Charset.forName(name)            -> KiteCharsets.forName(name)
 *   - StandardCharsets.UTF_8 etc.      -> KiteCharsets.UTF_8 etc.
 *   - s.getBytes(charset)              -> charset.encode(s)
 *   - new String(bytes, off, len, cs)  -> charset.decode(bytes, off, len)
 *   - cs.name()                        -> charset.name
 *   - encoder.canEncode(s)             -> charset.canEncode(s)
 */
package io.github.yuroyami.kiteqr.common.charset

import io.github.yuroyami.kiteqr.common.charset.tables.allDoubleByteCharsets
import io.github.yuroyami.kiteqr.common.charset.tables.allSingleByteCharsets

/**
 * A character set capable of encoding a Kotlin [String] to bytes and back.
 *
 * Semantics match the host JVM:
 *  - [encode] replaces unmappable characters with the charset's substitution
 *    byte (`?`, 0x3F) for the table-driven charsets, exactly like
 *    `String.getBytes(charset)` does.
 *  - [decode] replaces undecodable byte sequences with U+FFFD, like
 *    `new String(bytes, charset)`.
 */
interface KiteCharset {
    /** Canonical name, matching the `Charset.name()` ZXing compares against. */
    val name: String

    /** Encodes [text] to bytes. Unmappable chars become `?` (0x3F). */
    fun encode(text: String): ByteArray

    /** Decodes [length] bytes of [bytes] starting at [offset]. */
    fun decode(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset): String

    /** True iff every character in [text] can be represented in this charset. */
    fun canEncode(text: String): Boolean
}

/** Registry of the charsets KiteQR supports, keyed by every alias ZXing uses. */
object KiteCharsets {

    // ---- Core, hand-coded charsets (no generated tables) --------------------

    val UTF_8: KiteCharset = Utf8Charset
    val ISO_8859_1: KiteCharset = Iso8859_1Charset
    val US_ASCII: KiteCharset = UsAsciiCharset
    val UTF_16BE: KiteCharset = Utf16BeCharset

    /**
     * UTF-16 with a byte order mark: read and dropped by `decode`, big endian when there is none.
     * For readers only. [forName] does not know it, because no ECI stands for it, so a barcode
     * could not say that its text is UTF-16.
     */
    val UTF_16: KiteCharset = Utf16Charset

    /** Every charset KiteQR knows about, core first then table-driven. */
    val all: List<KiteCharset> by lazy {
        buildList {
            add(UTF_8)
            add(ISO_8859_1)
            add(US_ASCII)
            add(UTF_16BE)
            addAll(allSingleByteCharsets)
            addAll(allDoubleByteCharsets)
        }
    }

    // Alias -> charset. Keys are matched case-insensitively in forName().
    private val byName: Map<String, KiteCharset> by lazy {
        val m = HashMap<String, KiteCharset>()
        fun reg(cs: KiteCharset, vararg aliases: String) {
            m[cs.name.lowercase()] = cs
            for (a in aliases) m[a.lowercase()] = cs
        }

        // Core charsets and their ZXing/Java aliases.
        reg(UTF_8, "UTF8", "UTF-8", "unicode-1-1-utf-8")
        reg(
            ISO_8859_1,
            "ISO8859_1", "ISO-8859-1", "ISO_8859-1", "latin1", "l1",
            "cp819", "csISOLatin1", "iso-ir-100", "8859_1", "ISO8859-1"
        )
        reg(US_ASCII, "ASCII", "US-ASCII", "ANSI_X3.4-1968", "ISO646-US", "646", "iso-ir-6")
        reg(
            UTF_16BE,
            "UTF-16BE", "UTF_16BE", "UnicodeBigUnmarked", "UnicodeBig", "X-UTF-16BE"
        )

        // Table-driven charsets register their own aliases.
        for (cs in allSingleByteCharsets) {
            m[cs.name.lowercase()] = cs
            for (a in cs.aliases) m[a.lowercase()] = cs
        }
        for (cs in allDoubleByteCharsets) {
            m[cs.name.lowercase()] = cs
            for (a in cs.aliases) m[a.lowercase()] = cs
        }
        m
    }

    /** Alias key with separators folded away: "ISO8859_2" and "ISO-8859-2" agree. */
    private fun normalizeKey(name: String): String = buildString(name.length) {
        for (c in name) if (c != '-' && c != '_' && c != ' ') append(c.lowercaseChar())
    }

    // Separator-insensitive index, consulted only when the exact alias misses.
    private val byNormalizedName: Map<String, KiteCharset> by lazy {
        val m = HashMap<String, KiteCharset>(byName.size * 2)
        // Iterate the exact index so every registered alias contributes a
        // normalized form too. First writer wins, so an exact canonical name
        // is never displaced by some other charset's alias.
        for ((k, v) in byName) {
            val nk = normalizeKey(k)
            if (!m.containsKey(nk)) m[nk] = v
        }
        m
    }

    /**
     * Looks up a charset by canonical name or any ECI/Java alias ZXing uses.
     * Case-insensitive, and tolerant of `-` vs `_` spelling.
     *
     * The separator-insensitive fallback matters: `CharacterSetECI` resolves
     * charsets by its own enum constant name (`ISO8859_2`, `EUC_KR`), which is
     * spelled differently from the canonical name (`ISO-8859-2`, `EUC-KR`).
     * On the JVM `Charset.isSupported` accepts both because the JDK registers
     * the underscore forms as aliases; this keeps us equally forgiving even if
     * a generated alias list is ever incomplete.
     *
     * Returns null if unsupported (matching `CharacterSetECI.isCharsetSupported`
     * returning false).
     */
    fun forName(name: String): KiteCharset? =
        byName[name.lowercase()] ?: byNormalizedName[normalizeKey(name)]
}

// ---------------------------------------------------------------------------
// Shared codec constants and code-point helpers.
// ---------------------------------------------------------------------------

/** Marks an undefined slot in a generated decode table. */
internal const val UNDEFINED_CHAR: Int = 0xFFFF

/** What an undecodable byte sequence becomes, like `new String(bytes, cs)`. */
internal const val REPLACEMENT_CHAR: Char = '�'

/** What an unmappable character encodes to, like `String.getBytes(cs)`. */
internal const val SUBSTITUTE_BYTE: Int = 0x3F // '?'

/**
 * Number of Unicode code points in this string, counting a surrogate pair once.
 *
 * Encoders size their output from this rather than from `length`, so an
 * unmappable non-BMP character yields a single `?` (as the JVM does) instead
 * of one per UTF-16 unit.
 */
internal fun String.codePointCount(): Int {
    var n = 0
    var i = 0
    while (i < length) {
        val c = this[i]
        i += if (c.isHighSurrogate() && i + 1 < length && this[i + 1].isLowSurrogate()) 2 else 1
        n++
    }
    return n
}

/** Walks this string one Unicode code point at a time. */
internal inline fun String.forEachCodePoint(action: (Int) -> Unit) {
    var i = 0
    while (i < length) {
        val c = this[i]
        if (c.isHighSurrogate() && i + 1 < length && this[i + 1].isLowSurrogate()) {
            action(0x10000 + ((c.code - 0xD800) shl 10) + (this[i + 1].code - 0xDC00))
            i += 2
        } else {
            action(c.code)
            i++
        }
    }
}

// ---------------------------------------------------------------------------
// Core charset implementations (no tables).
// ---------------------------------------------------------------------------

/** UTF-8, delegating to the Kotlin stdlib's intrinsic UTF-8 codecs. */
private object Utf8Charset : KiteCharset {
    override val name: String get() = "UTF-8"

    override fun encode(text: String): ByteArray = text.encodeToByteArray()

    override fun decode(bytes: ByteArray, offset: Int, length: Int): String =
        bytes.decodeToString(offset, offset + length)

    // Every Kotlin String is representable in UTF-8 (lone surrogates are
    // emitted by encodeToByteArray as the replacement, matching JVM behavior).
    override fun canEncode(text: String): Boolean = true
}

/** ISO-8859-1 (Latin-1): byte value == code point for 0..255. */
private object Iso8859_1Charset : KiteCharset {
    override val name: String get() = "ISO-8859-1"

    override fun encode(text: String): ByteArray {
        val out = ByteArray(text.length)
        for (i in text.indices) {
            val c = text[i].code
            out[i] = (if (c <= 0xFF) c else 0x3F).toByte() // unmappable -> '?'
        }
        return out
    }

    override fun decode(bytes: ByteArray, offset: Int, length: Int): String {
        val sb = StringBuilder(length)
        for (i in 0 until length) {
            sb.append((bytes[offset + i].toInt() and 0xFF).toChar())
        }
        return sb.toString()
    }

    override fun canEncode(text: String): Boolean = text.all { it.code <= 0xFF }
}

/** US-ASCII: 7-bit, code points 0..127. */
private object UsAsciiCharset : KiteCharset {
    override val name: String get() = "US-ASCII"

    override fun encode(text: String): ByteArray {
        val out = ByteArray(text.length)
        for (i in text.indices) {
            val c = text[i].code
            out[i] = (if (c <= 0x7F) c else 0x3F).toByte()
        }
        return out
    }

    override fun decode(bytes: ByteArray, offset: Int, length: Int): String {
        val sb = StringBuilder(length)
        for (i in 0 until length) {
            val b = bytes[offset + i].toInt() and 0xFF
            // Bytes >= 0x80 are not valid ASCII -> U+FFFD, like the JVM.
            sb.append(if (b <= 0x7F) b.toChar() else '�')
        }
        return sb.toString()
    }

    override fun canEncode(text: String): Boolean = text.all { it.code <= 0x7F }
}

/**
 * UTF-16 big-endian, no BOM (matches StandardCharsets.UTF_16BE). Each char is
 * emitted as two bytes; surrogate pairs are preserved verbatim as two code
 * units, which is exactly how the JVM encodes them.
 */
private object Utf16BeCharset : KiteCharset {
    override val name: String get() = "UTF-16BE"

    override fun encode(text: String): ByteArray {
        val out = ByteArray(text.length * 2)
        var o = 0
        for (i in text.indices) {
            val c = text[i].code
            out[o++] = ((c ushr 8) and 0xFF).toByte()
            out[o++] = (c and 0xFF).toByte()
        }
        return out
    }

    override fun decode(bytes: ByteArray, offset: Int, length: Int): String {
        val sb = StringBuilder(length / 2)
        var i = 0
        while (i + 1 < length) {
            val hi = bytes[offset + i].toInt() and 0xFF
            val lo = bytes[offset + i + 1].toInt() and 0xFF
            sb.append(((hi shl 8) or lo).toChar())
            i += 2
        }
        // A trailing odd byte is malformed; JVM yields U+FFFD for it.
        if (i < length) sb.append('�')
        return sb.toString()
    }

    // All Kotlin chars (incl. surrogates) round-trip through UTF-16BE.
    override fun canEncode(text: String): Boolean = true
}

/**
 * UTF-16 with a byte order mark (matches StandardCharsets.UTF_16): decoding uses the mark to pick
 * the byte order and drops it, and assumes big endian without one. Encoding writes a big-endian
 * mark and then big-endian data.
 */
private object Utf16Charset : KiteCharset {
    override val name: String get() = "UTF-16"

    override fun encode(text: String): ByteArray =
        if (text.isEmpty()) ByteArray(0) else byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + Utf16BeCharset.encode(text)

    override fun decode(bytes: ByteArray, offset: Int, length: Int): String {
        if (length >= 2) {
            val b0 = bytes[offset].toInt() and 0xFF
            val b1 = bytes[offset + 1].toInt() and 0xFF
            if (b0 == 0xFE && b1 == 0xFF) return Utf16BeCharset.decode(bytes, offset + 2, length - 2)
            if (b0 == 0xFF && b1 == 0xFE) {
                val swapped = bytes.copyOfRange(offset + 2, offset + length)
                for (i in 0 until swapped.size - 1 step 2) {
                    val b = swapped[i]
                    swapped[i] = swapped[i + 1]
                    swapped[i + 1] = b
                }
                return Utf16BeCharset.decode(swapped, 0, swapped.size)
            }
        }
        return Utf16BeCharset.decode(bytes, offset, length)
    }

    override fun canEncode(text: String): Boolean = true
}
