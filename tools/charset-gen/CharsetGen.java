/*
 * CharsetGen — one-shot JVM generator for KiteQR's charset tables.
 *
 * For each requested charset it asks the host java.nio.charset for the exact
 * Unicode<->byte mapping (REPORT mode, so we only record genuinely mappable
 * code points) and emits a compact Kotlin table file under the KiteQR commonMain
 * tables/ package. It also emits two registry files wiring every table into
 * SingleByteCharset / DoubleByteCharset instances with their ECI alias names.
 *
 * Generation method (guarantees byte-identical results to ZXing, which also
 * goes through java.nio.charset):
 *   - enumerate code points 0..0xFFFF
 *   - encode each via a CharsetEncoder with REPORT on malformed/unmappable
 *   - record only the cps that encode, and their byte sequence
 *   - invert to build decode rows; on a 2-byte collision keep the LOWER cp
 *
 * Run: see run.sh / the orchestrating commands.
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
        gen1explicit(ISO_8859_10_HIGH, "Iso8859_10", singleObjs, "ISO-8859-10");
        gen1("ISO-8859-11", "Iso8859_11", singleObjs, "ISO-8859-11", "x-iso-8859-11", "TIS-620");
        gen1("ISO-8859-13", "Iso8859_13", singleObjs, "ISO-8859-13");
        gen1explicit(ISO_8859_14_HIGH, "Iso8859_14", singleObjs, "ISO-8859-14");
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
        Files.writeString(OUT.resolve(objName + "Table.kt"), sb.toString());

        registry.add(
            "    SingleByteCharset(\n" +
            "        name = \"" + canonical + "\",\n" +
            "        aliases = listOf(" + aliasList(aliases) + "),\n" +
            "        decode = " + decapitalize(objName) + "Decode,\n" +
            "    ),"
        );
        System.out.println("single (explicit): " + canonical);
    }

    static void gen1(String javaName, String objName, List<String> registry, String canonical, String... aliases)
            throws IOException {
        Charset cs = Charset.forName(javaName);
        // Build decode[256] by inverting length-1 encodings, lower cp wins.
        char[] decode = new char[256];
        java.util.Arrays.fill(decode, UNDEF);
        CharsetEncoder enc = newReportingEncoder(cs);
        // iterate cp ascending so lower cp wins automatically (first to claim a byte)
        boolean[] claimed = new boolean[256];
        for (int cp = 0; cp <= 0xFFFF; cp++) {
            if (isSurrogate(cp)) continue;
            byte[] b = encodeCp(enc, cp);
            if (b == null || b.length != 1) continue;
            int bv = b[0] & 0xFF;
            if (!claimed[bv]) { claimed[bv] = true; decode[bv] = (char) cp; }
        }

        StringBuilder sb = new StringBuilder();
        header(sb, canonical);
        sb.append("internal val ").append(decapitalize(objName)).append("Decode: String =\n    \"");
        appendEscaped(sb, decode);
        sb.append("\"\n");
        Files.writeString(OUT.resolve(objName + "Table.kt"), sb.toString());

        registry.add(
            "    SingleByteCharset(\n" +
            "        name = \"" + canonical + "\",\n" +
            "        aliases = listOf(" + aliasList(aliases) + "),\n" +
            "        decode = " + decapitalize(objName) + "Decode,\n" +
            "    ),"
        );
        System.out.println("single: " + canonical + " (" + javaName + ")");
    }

    static void gen2(String javaName, String objName, List<String> registry, String canonical, String... aliases)
            throws IOException {
        Charset cs = Charset.forName(javaName);
        CharsetEncoder enc = newReportingEncoder(cs);

        // singleByte[256]: standalone byte -> char (lower cp wins)
        char[] singleByte = new char[256];
        java.util.Arrays.fill(singleByte, UNDEF);
        boolean[] singleClaimed = new boolean[256];

        // rows: lead -> char[256] (trail -> char), lower cp wins
        TreeMap<Integer, char[]> rows = new TreeMap<>();
        // track which (lead,trail) already claimed to keep lower cp
        Map<Integer, boolean[]> claimedPair = new LinkedHashMap<>();

        for (int cp = 0; cp <= 0xFFFF; cp++) {
            if (isSurrogate(cp)) continue;
            byte[] b = encodeCp(enc, cp);
            if (b == null) continue;
            if (b.length == 1) {
                int bv = b[0] & 0xFF;
                if (!singleClaimed[bv]) { singleClaimed[bv] = true; singleByte[bv] = (char) cp; }
            } else if (b.length == 2) {
                int lead = b[0] & 0xFF;
                int trail = b[1] & 0xFF;
                char[] row = rows.get(lead);
                if (row == null) {
                    row = new char[256];
                    java.util.Arrays.fill(row, UNDEF);
                    rows.put(lead, row);
                    claimedPair.put(lead, new boolean[256]);
                }
                boolean[] cl = claimedPair.get(lead);
                if (!cl[trail]) { cl[trail] = true; row[trail] = (char) cp; }
            }
            // b.length >= 3 (e.g. GB18030 4-byte) intentionally skipped — see DoubleByteCharset doc.
        }

        // Lead bytes sorted ascending.
        List<Integer> leads = new ArrayList<>(rows.keySet());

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

        Files.writeString(OUT.resolve(objName + "Table.kt"), sb.toString());

        registry.add(
            "    DoubleByteCharset(\n" +
            "        name = \"" + canonical + "\",\n" +
            "        aliases = listOf(" + aliasList(aliases) + "),\n" +
            "        singleByte = " + base + "SingleByte,\n" +
            "        leadBytes = " + base + "LeadBytes,\n" +
            "        rows = " + base + "Rows,\n" +
            "        encodeOverrides = " + base + "EncodeOverrides,\n" +
            "    ),"
        );
        System.out.println("double: " + canonical + " (" + javaName + "), leads=" + leads.size()
            + ", overrides=" + overrides.size());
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
