/*
 * KiteCharset — pure-common-Kotlin replacement for java.nio.charset.Charset,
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

    /**
     * Looks up a charset by canonical name or any ECI/Java alias ZXing uses.
     * Case-insensitive. Returns null if unsupported (matching
     * `CharacterSetECI.isCharsetSupported` returning false).
     */
    fun forName(name: String): KiteCharset? = byName[name.lowercase()]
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
