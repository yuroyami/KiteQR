/*
 * CharsetGen: one-shot JVM generator for KiteQR's charset tables.
 *
 * For each requested charset it asks the host java.nio.charset for the exact
 * Unicode<->byte mapping (REPORT mode, so we only record genuinely mappable
 * code points) and emits a compact Kotlin table file in the tables/ package of the
 * KiteQR core sources (kiteqr/src). It also emits two registry files wiring every table into
 * SingleByteCharset / DoubleByteCharset instances with their ECI alias names.
 *
 * Generation method:
 *   - decode tables come from the CharsetDecoder, asked for every one- and
 *     two-byte sequence, because some byte pairs decode to a character that
 *     encodes to another pair
 *   - the codecs invert these tables to encode; wherever that differs from the
 *     CharsetEncoder, an entry in the EncodeOverrides table corrects it
 *   - 4-byte GB18030 sequences are stored as runs
 *   - ISO-8859-10 and -14, which the JDK does not have, are written down here
 * Aliases are sorted, because their order in Charset.aliases() differs from JDK to JDK.
 *
 * Run from the root of the repository, then look at the changes with git:
 *   java tools/charset-gen/CharsetGen.java kiteqr/src/io/github/yuroyami/kiteqr/common/charset/tables
 * JvmCharsetParityTest compares the committed tables with the JVM.
 */
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CoderResult;
import java.nio.charset.CodingErrorAction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class CharsetGen {

    static final char UNDEF = '￿';

    /**
     * GB18030 4-byte linear index space covering the BMP. U+10000 sits at linear
     * 189000, above which the mapping to the supplementary planes is a plain
     * offset and needs no table.
     */
    static final int LINEAR_MAX = 189000;

    /** Linear index of a 4-byte GB18030 sequence, or -1 if out of shape. */
    static int linearOf(byte[] b) {
        int b1 = b[0] & 0xFF, b2 = b[1] & 0xFF, b3 = b[2] & 0xFF, b4 = b[3] & 0xFF;
        if (b1 < 0x81 || b1 > 0xFE || b2 < 0x30 || b2 > 0x39
            || b3 < 0x81 || b3 > 0xFE || b4 < 0x30 || b4 > 0x39) return -1;
        return ((b1 - 0x81) * 10 + (b2 - 0x30)) * 1260 + (b3 - 0x81) * 10 + (b4 - 0x30);
    }

    // Output package dir.
    static Path OUT;

    public static void main(String[] args) throws Exception {
        OUT = Path.of(args[0]);
        Files.createDirectories(OUT);

        List<String> singleObjs = new ArrayList<>();
        List<String> doubleObjs = new ArrayList<>();

        // ---- Single-byte charsets: javaName, kotlinObjName, kotlinFile, canonicalName, aliases... ----
        gen1("ISO-8859-2",  "Iso8859_2",  singleObjs, "ISO-8859-2");
        gen1("ISO-8859-3",  "Iso8859_3",  singleObjs, "ISO-8859-3");
        gen1("ISO-8859-4",  "Iso8859_4",  singleObjs, "ISO-8859-4");
        gen1("ISO-8859-5",  "Iso8859_5",  singleObjs, "ISO-8859-5");
        gen1("ISO-8859-6",  "Iso8859_6",  singleObjs, "ISO-8859-6");
        gen1("ISO-8859-7",  "Iso8859_7",  singleObjs, "ISO-8859-7");
        gen1("ISO-8859-8",  "Iso8859_8",  singleObjs, "ISO-8859-8");
        gen1("ISO-8859-9",  "Iso8859_9",  singleObjs, "ISO-8859-9");
        // This JDK ships no ISO-8859-10/14 provider, so there is no Charset to
        // ask for aliases — they are listed by hand. "ISO8859_10"/"ISO8859_14"
        // are the forms CharacterSetECI resolves by (its enum constant names).
        gen1explicit(ISO_8859_10_HIGH, "Iso8859_10", singleObjs, "ISO-8859-10",
            "ISO8859_10", "ISO8859-10", "8859_10", "iso-ir-157", "latin6", "l6", "ISO_8859-10", "csISOLatin6");
        gen1("ISO-8859-11", "Iso8859_11", singleObjs, "ISO-8859-11", "x-iso-8859-11", "TIS-620");
        gen1("ISO-8859-13", "Iso8859_13", singleObjs, "ISO-8859-13");
        gen1explicit(ISO_8859_14_HIGH, "Iso8859_14", singleObjs, "ISO-8859-14",
            "ISO8859_14", "ISO8859-14", "8859_14", "iso-ir-199", "latin8", "l8", "ISO_8859-14", "iso-celtic");
        gen1("ISO-8859-15", "Iso8859_15", singleObjs, "ISO-8859-15");
        gen1("ISO-8859-16", "Iso8859_16", singleObjs, "ISO-8859-16");
        gen1("windows-1250", "Windows1250", singleObjs, "windows-1250", "Cp1250");
        gen1("windows-1251", "Windows1251", singleObjs, "windows-1251", "Cp1251");
        gen1("windows-1252", "Windows1252", singleObjs, "windows-1252", "Cp1252");
        gen1("windows-1256", "Windows1256", singleObjs, "windows-1256", "Cp1256");
        gen1("IBM437",       "Ibm437",      singleObjs, "IBM437", "Cp437", "CP437");

        // ---- Double-byte CJK charsets ----
        gen2("SJIS",      "ShiftJis", doubleObjs, "Shift_JIS", "SJIS", "shift-jis", "x-sjis", "ms_kanji");
        gen2("Big5",      "Big5",     doubleObjs, "Big5", "big5", "csBig5");
        gen2("EUC-KR",    "EucKr",    doubleObjs, "EUC-KR", "EUC_KR", "ksc5601", "ks_c_5601-1987", "euckr");
        gen2("GB18030",   "Gb18030",  doubleObjs, "GB18030", "GB2312", "GBK", "EUC_CN", "EUC-CN", "gb2312", "gbk");

        writeRegistry("SingleByteTables.kt", "allSingleByteCharsets", singleObjs);
        writeRegistry("DoubleByteTables.kt", "allDoubleByteCharsets", doubleObjs);

        System.out.println("DONE. Tables written to " + OUT);
    }

    // -----------------------------------------------------------------------

    // ISO-8859-10/14 are not provided by this JDK's default charset providers,
    // so their decode tables (0xA0..0xFF; 0x00..0x9F is ASCII + C1 identity) are
    // taken verbatim from the official Unicode/ICU mapping files. These values
    // are byte-identical to what a JVM with charsets.jar would produce.
    static final int[] ISO_8859_10_HIGH = {
        0x00A0,0x0104,0x0112,0x0122,0x012A,0x0128,0x0136,0x00A7,0x013B,0x0110,0x0160,0x0166,0x017D,0x00AD,0x016A,0x014A,
        0x00B0,0x0105,0x0113,0x0123,0x012B,0x0129,0x0137,0x00B7,0x013C,0x0111,0x0161,0x0167,0x017E,0x2015,0x016B,0x014B,
        0x0100,0x00C1,0x00C2,0x00C3,0x00C4,0x00C5,0x00C6,0x012E,0x010C,0x00C9,0x0118,0x00CB,0x0116,0x00CD,0x00CE,0x00CF,
        0x00D0,0x0145,0x014C,0x00D3,0x00D4,0x00D5,0x00D6,0x0168,0x00D8,0x0172,0x00DA,0x00DB,0x00DC,0x00DD,0x00DE,0x00DF,
        0x0101,0x00E1,0x00E2,0x00E3,0x00E4,0x00E5,0x00E6,0x012F,0x010D,0x00E9,0x0119,0x00EB,0x0117,0x00ED,0x00EE,0x00EF,
        0x00F0,0x0146,0x014D,0x00F3,0x00F4,0x00F5,0x00F6,0x0169,0x00F8,0x0173,0x00FA,0x00FB,0x00FC,0x00FD,0x00FE,0x0138,
    };
    static final int[] ISO_8859_14_HIGH = {
        0x00A0,0x1E02,0x1E03,0x00A3,0x010A,0x010B,0x1E0A,0x00A7,0x1E80,0x00A9,0x1E82,0x1E0B,0x1EF2,0x00AD,0x00AE,0x0178,
        0x1E1E,0x1E1F,0x0120,0x0121,0x1E40,0x1E41,0x00B6,0x1E56,0x1E81,0x1E57,0x1E83,0x1E60,0x1EF3,0x1E84,0x1E85,0x1E61,
        0x00C0,0x00C1,0x00C2,0x00C3,0x00C4,0x00C5,0x00C6,0x00C7,0x00C8,0x00C9,0x00CA,0x00CB,0x00CC,0x00CD,0x00CE,0x00CF,
        0x0174,0x00D1,0x00D2,0x00D3,0x00D4,0x00D5,0x00D6,0x1E6A,0x00D8,0x00D9,0x00DA,0x00DB,0x00DC,0x00DD,0x0176,0x00DF,
        0x00E0,0x00E1,0x00E2,0x00E3,0x00E4,0x00E5,0x00E6,0x00E7,0x00E8,0x00E9,0x00EA,0x00EB,0x00EC,0x00ED,0x00EE,0x00EF,
        0x0175,0x00F1,0x00F2,0x00F3,0x00F4,0x00F5,0x00F6,0x1E6B,0x00F8,0x00F9,0x00FA,0x00FB,0x00FC,0x00FD,0x0177,0x00FF,
    };

    /** Single-byte charset from an explicit 0xA0..0xFF mapping; 0x00..0x9F is identity. */
    static void gen1explicit(int[] high, String objName, List<String> registry, String canonical, String... aliases)
            throws IOException {
        char[] decode = new char[256];
        for (int b = 0; b < 0xA0; b++) decode[b] = (char) b;     // ASCII + C1 controls
        for (int b = 0xA0; b <= 0xFF; b++) decode[b] = (char) high[b - 0xA0];

        StringBuilder sb = new StringBuilder();
        header(sb, canonical);
        sb.append("internal val ").append(decapitalize(objName)).append("Decode: String =\n    \"");
        appendEscaped(sb, decode);
        sb.append("\"\n");
        // These explicit tables are bijective over their defined slots, so the
        // inverted encode map already matches; no overrides needed.
        sb.append("\ninternal val ").append(decapitalize(objName))
          .append("EncodeOverrides: IntArray = intArrayOf()\n");
        Files.writeString(OUT.resolve(objName + "Table.kt"), sb.toString());

        registry.add(
            "    SingleByteCharset(\n" +
            "        name = \"" + canonical + "\",\n" +
            "        aliases = listOf(" + aliasList(aliases) + "),\n" +
            "        decode = " + decapitalize(objName) + "Decode,\n" +
            "        encodeOverrides = " + decapitalize(objName) + "EncodeOverrides,\n" +
            "    ),"
        );
        System.out.println("single (explicit): " + canonical + ", aliases=" + aliases.length);
    }

    static void gen1(String javaName, String objName, List<String> registry, String canonical, String... aliases)
            throws IOException {
        Charset cs = Charset.forName(javaName);
        aliases = withJvmAliases(cs, canonical, aliases);

        // Build decode[256] by ASKING THE DECODER for each byte value. See
        // decodeToChar: inverting the encoder here would drop decode-only
        // duplicate mappings.
        char[] decode = new char[256];
        java.util.Arrays.fill(decode, UNDEF);
        java.nio.charset.CharsetDecoder dec = newReportingDecoder(cs);
        for (int b = 0; b < 256; b++) {
            decode[b] = decodeToChar(dec, new byte[]{(byte) b});
        }

        StringBuilder sb = new StringBuilder();
        header(sb, canonical);
        sb.append("internal val ").append(decapitalize(objName)).append("Decode: String =\n    \"");
        appendEscaped(sb, decode);
        sb.append("\"\n");
        // Encode parity: SingleByteCharset inverts `decode` with lower-byte-wins.
        // A decode-authoritative table may contain duplicates, so replicate that
        // inversion and record an override wherever it disagrees with the JVM.
        int[] em1 = new int[0x10000];
        java.util.Arrays.fill(em1, -1);
        for (int b = 0; b < 256; b++)
            if (decode[b] != UNDEF && em1[decode[b]] == -1) em1[decode[b]] = b;
        List<int[]> ov1 = new ArrayList<>();
        CharsetEncoder enc1 = newReportingEncoder(cs);
        for (int cp = 0; cp <= 0xFFFF; cp++) {
            if (isSurrogate(cp)) continue;
            byte[] b = encodeCp(enc1, cp);
            if (b == null || b.length != 1) continue;
            int packed = b[0] & 0xFF;
            if (em1[cp] != packed) ov1.add(new int[]{cp, packed});
        }
        sb.append("\ninternal val ").append(decapitalize(objName)).append("EncodeOverrides: IntArray = intArrayOf(");
        if (ov1.isEmpty()) {
            sb.append(")\n");
        } else {
            sb.append("\n");
            for (int[] o : ov1) {
                sb.append("    0x").append(Integer.toHexString(o[0]).toUpperCase())
                  .append(", 0x").append(Integer.toHexString(o[1]).toUpperCase()).append(",\n");
            }
            sb.append(")\n");
        }

        Files.writeString(OUT.resolve(objName + "Table.kt"), sb.toString());

        registry.add(
            "    SingleByteCharset(\n" +
            "        name = \"" + canonical + "\",\n" +
            "        aliases = listOf(" + aliasList(aliases) + "),\n" +
            "        decode = " + decapitalize(objName) + "Decode,\n" +
            "        encodeOverrides = " + decapitalize(objName) + "EncodeOverrides,\n" +
            "    ),"
        );
        System.out.println("single: " + canonical + " (" + javaName + "), aliases=" + aliases.length
            + ", overrides=" + ov1.size());
    }

    static void gen2(String javaName, String objName, List<String> registry, String canonical, String... aliases)
            throws IOException {
        Charset cs = Charset.forName(javaName);
        aliases = withJvmAliases(cs, canonical, aliases);
        CharsetEncoder enc = newReportingEncoder(cs);
        java.nio.charset.CharsetDecoder dec = newReportingDecoder(cs);

        // ---- Decode tables come from the DECODER, not from inverting encode ----
        // singleByte[256]: byte that decodes on its own -> char
        char[] singleByte = new char[256];
        java.util.Arrays.fill(singleByte, UNDEF);
        for (int b = 0; b < 256; b++) {
            singleByte[b] = decodeToChar(dec, new byte[]{(byte) b});
        }

        // rows: lead -> char[256] (trail -> char). A byte is a lead iff some
        // (lead, trail) pair decodes to a char.
        TreeMap<Integer, char[]> rows = new TreeMap<>();
        for (int lead = 0; lead < 256; lead++) {
            if (singleByte[lead] != UNDEF) continue;   // decodes standalone, not a lead
            char[] row = new char[256];
            java.util.Arrays.fill(row, UNDEF);
            boolean any = false;
            for (int trail = 0; trail < 256; trail++) {
                char c = decodeToChar(dec, new byte[]{(byte) lead, (byte) trail});
                if (c != UNDEF) { row[trail] = c; any = true; }
            }
            if (any) rows.put(lead, row);
        }

        // Lead bytes sorted ascending.
        List<Integer> leads = new ArrayList<>(rows.keySet());

        // ---- GB18030-style 4-byte sequences ----
        // Structure: b1 0x81..0xFE, b2 0x30..0x39, b3 0x81..0xFE, b4 0x30..0x39.
        // linear = ((b1-0x81)*10 + (b2-0x30))*1260 + (b3-0x81)*10 + (b4-0x30)
        // Emitted as run-length ranges [linearStart, cpStart, count, ...] so the
        // whole BMP 4-byte space costs a few hundred ints instead of a table.
        List<int[]> four = new ArrayList<>();
        {
            int[] cpOfLinear = new int[LINEAR_MAX];
            java.util.Arrays.fill(cpOfLinear, -1);
            boolean anyFour = false;
            for (int cp = 0; cp <= 0xFFFF; cp++) {
                if (isSurrogate(cp)) continue;
                byte[] b = encodeCp(enc, cp);
                if (b == null || b.length != 4) continue;
                int lin = linearOf(b);
                if (lin >= 0 && lin < LINEAR_MAX) { cpOfLinear[lin] = cp; anyFour = true; }
            }
            if (anyFour) {
                int i = 0;
                while (i < LINEAR_MAX) {
                    if (cpOfLinear[i] < 0) { i++; continue; }
                    int startLin = i, startCp = cpOfLinear[i], n = 0;
                    while (i < LINEAR_MAX && cpOfLinear[i] == startCp + n) { i++; n++; }
                    four.add(new int[]{startLin, startCp, n});
                }
            }
        }

        // ---- Compute encode-only overrides for JVM parity ----
        // Replicate the codec's inversion (single first, then rows ascending,
        // lower cp wins) to get the encode map our codec WOULD build, then for
        // every BMP cp the JVM encodes to <=2 bytes, if our map disagrees,
        // record an override so encode() matches the JVM exactly. This captures
        // asymmetric duplicates like Shift_JIS U+00A5->0x5C, U+203E->0x7E.
        int[] em = new int[0x10000];
        java.util.Arrays.fill(em, -1);
        for (int b = 0; b < 256; b++)
            if (singleByte[b] != UNDEF && em[singleByte[b]] == -1) em[singleByte[b]] = b;
        List<Integer> sortedLeads2 = new ArrayList<>(leads);
        java.util.Collections.sort(sortedLeads2);
        for (int lead : sortedLeads2) {
            char[] row = rows.get(lead);
            for (int t = 0; t < 256; t++)
                if (row[t] != UNDEF && em[row[t]] == -1) em[row[t]] = (lead << 8) | t;
        }
        List<int[]> overrides = new ArrayList<>();
        for (int cp = 0; cp <= 0xFFFF; cp++) {
            if (isSurrogate(cp)) continue;
            byte[] b = encodeCp(enc, cp);
            if (b == null || b.length > 2) continue;
            int packed = b.length == 1 ? (b[0] & 0xFF) : (((b[0] & 0xFF) << 8) | (b[1] & 0xFF));
            if (em[cp] != packed) overrides.add(new int[]{cp, packed});
        }

        StringBuilder sb = new StringBuilder();
        header(sb, canonical);
        String base = decapitalize(objName);

        sb.append("internal val ").append(base).append("SingleByte: String =\n    \"");
        appendEscaped(sb, singleByte);
        sb.append("\"\n\n");

        sb.append("internal val ").append(base).append("LeadBytes: IntArray = intArrayOf(\n    ");
        for (int i = 0; i < leads.size(); i++) {
            sb.append("0x").append(Integer.toHexString(leads.get(i)).toUpperCase());
            if (i < leads.size() - 1) sb.append(", ");
            if ((i + 1) % 12 == 0) sb.append("\n    ");
        }
        sb.append("\n)\n\n");

        // One String constant per row, then a map.
        for (int lead : leads) {
            sb.append("private val ").append(base).append("Row")
              .append(Integer.toHexString(lead).toUpperCase()).append(": String =\n    \"");
            appendEscaped(sb, rows.get(lead));
            sb.append("\"\n");
        }
        sb.append("\ninternal val ").append(base).append("Rows: Map<Int, String> = mapOf(\n");
        for (int lead : leads) {
            sb.append("    0x").append(Integer.toHexString(lead).toUpperCase())
              .append(" to ").append(base).append("Row")
              .append(Integer.toHexString(lead).toUpperCase()).append(",\n");
        }
        sb.append(")\n\n");

        // Encode-only override table (cp, packedBytes, ...).
        sb.append("internal val ").append(base).append("EncodeOverrides: IntArray = intArrayOf(");
        if (overrides.isEmpty()) {
            sb.append(")\n");
        } else {
            sb.append("\n");
            for (int[] ov : overrides) {
                sb.append("    0x").append(Integer.toHexString(ov[0]).toUpperCase())
                  .append(", 0x").append(Integer.toHexString(ov[1]).toUpperCase()).append(",\n");
            }
            sb.append(")\n");
        }

        // 4-byte BMP ranges, flattened as [linearStart, cpStart, count, ...].
        sb.append("\ninternal val ").append(base).append("FourByteRanges: IntArray = intArrayOf(");
        if (four.isEmpty()) {
            sb.append(")\n");
        } else {
            sb.append("\n");
            for (int[] r : four) {
                sb.append("    ").append(r[0]).append(", 0x")
                  .append(Integer.toHexString(r[1]).toUpperCase()).append(", ")
                  .append(r[2]).append(",\n");
            }
            sb.append(")\n");
        }

        Files.writeString(OUT.resolve(objName + "Table.kt"), sb.toString());

        registry.add(
            "    DoubleByteCharset(\n" +
            "        name = \"" + canonical + "\",\n" +
            "        aliases = listOf(" + aliasList(aliases) + "),\n" +
            "        singleByte = " + base + "SingleByte,\n" +
            "        leadBytes = " + base + "LeadBytes,\n" +
            "        rows = " + base + "Rows,\n" +
            "        encodeOverrides = " + base + "EncodeOverrides,\n" +
            "        fourByteRanges = " + base + "FourByteRanges,\n" +
            "    ),"
        );
        System.out.println("double: " + canonical + " (" + javaName + "), leads=" + leads.size()
            + ", overrides=" + overrides.size() + ", 4byteRanges=" + four.size());
    }

    static void writeRegistry(String file, String valName, List<String> entries) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("/*\n * GENERATED by tools/charset-gen/CharsetGen.java. DO NOT EDIT.\n");
        sb.append(" * Registry wiring every generated table into a KiteCharset instance.\n */\n");
        sb.append("package io.github.yuroyami.kiteqr.common.charset.tables\n\n");
        sb.append("import io.github.yuroyami.kiteqr.common.charset.")
          .append(valName.contains("Single") ? "SingleByteCharset" : "DoubleByteCharset").append("\n\n");
        sb.append("internal val ").append(valName).append(" = listOf(\n");
        for (String e : entries) sb.append(e).append("\n");
        sb.append(")\n");
        Files.writeString(OUT.resolve(file), sb.toString());
    }

    // --- helpers ---

    static CharsetEncoder newReportingEncoder(Charset cs) {
        CharsetEncoder enc = cs.newEncoder();
        enc.onMalformedInput(CodingErrorAction.REPORT);
        enc.onUnmappableCharacter(CodingErrorAction.REPORT);
        return enc;
    }

    static java.nio.charset.CharsetDecoder newReportingDecoder(Charset cs) {
        java.nio.charset.CharsetDecoder dec = cs.newDecoder();
        dec.onMalformedInput(CodingErrorAction.REPORT);
        dec.onUnmappableCharacter(CodingErrorAction.REPORT);
        return dec;
    }

    /**
     * Decodes a byte sequence to a single BMP char, or returns UNDEF.
     *
     * This is the AUTHORITATIVE source for every decode table. Building decode
     * by inverting the encode direction (the previous approach) structurally
     * loses decode-only duplicate mappings — e.g. Big5 0xA2CC -> U+5341, which
     * the JVM decodes but encodes back as 0xA451. Asking the decoder directly
     * cannot miss those. Encode parity is restored separately via the
     * EncodeOverrides table.
     */
    static char decodeToChar(java.nio.charset.CharsetDecoder dec, byte[] b) {
        dec.reset();
        try {
            CharBuffer cb = dec.decode(ByteBuffer.wrap(b));
            if (cb.length() != 1) return UNDEF;
            return cb.charAt(0);
        } catch (java.nio.charset.CharacterCodingException e) {
            return UNDEF;
        }
    }

    /** Merges hand-supplied aliases with every alias the JVM itself reports. */
    static String[] withJvmAliases(Charset cs, String canonical, String[] aliases) {
        java.util.TreeSet<String> set = new java.util.TreeSet<>();
        java.util.Collections.addAll(set, aliases);
        // The JVM's own alias set is what ZXing's Charset.isSupported(name())
        // resolves against. CharacterSetECI looks charsets up by ENUM NAME
        // (e.g. "ISO8859_2"), which only appears in this list — omitting it is
        // what silently disabled ECI 4..18.
        set.add(cs.name());
        set.addAll(cs.aliases());
        set.remove(canonical);
        return set.toArray(new String[0]);
    }

    /** Encodes a single BMP code point; returns null if unmappable/malformed. */
    static byte[] encodeCp(CharsetEncoder enc, int cp) {
        enc.reset();
        CharBuffer in = CharBuffer.wrap(new char[]{(char) cp});
        ByteBuffer out = ByteBuffer.allocate(8);
        CoderResult r = enc.encode(in, out, true);
        if (r.isError()) return null;
        r = enc.flush(out);
        if (r.isError()) return null;
        out.flip();
        if (!out.hasRemaining()) return null;
        byte[] b = new byte[out.remaining()];
        out.get(b);
        return b;
    }

    static boolean isSurrogate(int cp) {
        return cp >= 0xD800 && cp <= 0xDFFF;
    }

    static void header(StringBuilder sb, String canonical) {
        sb.append("/*\n * GENERATED by tools/charset-gen/CharsetGen.java. DO NOT EDIT.\n");
        sb.append(" * Charset table for ").append(canonical).append(".\n");
        sb.append(" * Each char is a code point; U+FFFF marks an undefined slot.\n */\n");
        sb.append("package io.github.yuroyami.kiteqr.common.charset.tables\n\n");
    }

    static String decapitalize(String s) {
        return Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    static String aliasList(String[] aliases) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < aliases.length; i++) {
            sb.append('"').append(aliases[i]).append('"');
            if (i < aliases.length - 1) sb.append(", ");
        }
        return sb.toString();
    }

    /** Appends a char[] as a Kotlin string literal body, escaping safely as \\uXXXX. */
    static void appendEscaped(StringBuilder sb, char[] chars) {
        for (char c : chars) {
            // Use \\uXXXX for everything non-trivial to keep the literal robust
            // and unambiguous (avoids quoting/backslash/newline/control issues).
            if (c == '\\') { sb.append("\\\\"); }
            else if (c == '"') { sb.append("\\\""); }
            else if (c == '$') { sb.append("\\$"); }
            else if (c >= 0x20 && c < 0x7F) { sb.append(c); }
            else { sb.append(String.format("\\u%04X", (int) c)); }
        }
    }
}
