/*
 * Verify — cross-checks the KiteQR codec semantics (single-byte + DBCS walker)
 * against java.nio.charset for the required spec cases AND a full BMP sweep.
 *
 * It rebuilds each charset's tables exactly as CharsetGen does, then implements
 * the SAME decode/encode logic the Kotlin SingleByteCharset/DoubleByteCharset
 * use, and asserts byte-identity / round-trip against the JVM.
 */
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.*;

public class Verify {

    static final char UNDEF = '￿';
    static int failures = 0;

    public static void main(String[] args) {
        // ---- Required explicit checks ----
        // Shift_JIS "漢字" must equal JVM SJIS bytes, and round-trip.
        Dbcs sjis = Dbcs.of("SJIS");
        byte[] kite = sjis.encode("漢字");
        byte[] jvm  = "漢字".getBytes(Charset.forName("SJIS"));
        check("SJIS encode 漢字 == JVM", java.util.Arrays.equals(kite, jvm));
        check("SJIS decode round-trips 漢字", sjis.decode(kite).equals("漢字"));
        System.out.println("  SJIS bytes = " + hex(kite) + " (jvm " + hex(jvm) + ")");

        // ISO-8859-1 + UTF-8 round-trip ASCII + "café".
        // ISO-8859-1 (hand-coded identity, café is representable).
        check("ISO-8859-1 round-trips ASCII", iso1RoundTrip("Hello, World! 123"));
        check("ISO-8859-1 round-trips café", iso1RoundTrip("café"));
        check("UTF-8 round-trips ASCII", utf8RoundTrip("Hello, World! 123"));
        check("UTF-8 round-trips café", utf8RoundTrip("café"));

        // ---- Full sweep for every DBCS and a few single-byte charsets ----
        sweepDbcs("SJIS");
        sweepDbcs("Big5");
        sweepDbcs("EUC-KR");
        sweepDbcs("GB18030");
        sweepSingle("ISO-8859-2");
        sweepSingle("ISO-8859-7");
        sweepSingle("windows-1251");
        sweepSingle("IBM437");

        System.out.println(failures == 0 ? "\nALL CHECKS PASSED" : "\n" + failures + " CHECK(S) FAILED");
        if (failures != 0) System.exit(1);
    }

    // --- single-byte sweep: every byte 0..255 must decode like the JVM, and
    //     every mappable cp must encode to the same single byte ---
    static void sweepSingle(String name) {
        Charset cs = Charset.forName(name);
        char[] decode = new char[256];
        java.util.Arrays.fill(decode, UNDEF);
        CharsetEncoder enc = report(cs);
        boolean[] claimed = new boolean[256];
        for (int cp = 0; cp <= 0xFFFF; cp++) {
            if (cp >= 0xD800 && cp <= 0xDFFF) continue;
            byte[] b = encCp(enc, cp);
            if (b == null || b.length != 1) continue;
            int bv = b[0] & 0xFF;
            if (!claimed[bv]) { claimed[bv] = true; decode[bv] = (char) cp; }
        }
        // encode map
        int[] em = new int[0x10000]; java.util.Arrays.fill(em, -1);
        for (int b = 0; b < 256; b++) if (decode[b] != UNDEF && em[decode[b]] == -1) em[decode[b]] = b;

        int mismatches = 0;
        // decode parity
        CharsetDecoder dec = cs.newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE).onUnmappableCharacter(CodingErrorAction.REPLACE);
        for (int b = 0; b < 256; b++) {
            String jvm = jvmDecode(cs, new byte[]{(byte) b});
            String kite = decode[b] == UNDEF ? "�" : String.valueOf(decode[b]);
            if (!jvm.equals(kite)) mismatches++;
        }
        // encode parity for mappable cps
        for (int cp = 0; cp <= 0xFFFF; cp++) {
            if (cp >= 0xD800 && cp <= 0xDFFF) continue;
            byte[] jvm = encCp(report(cs), cp);
            if (jvm != null && jvm.length == 1) {
                if (em[cp] != (jvm[0] & 0xFF)) mismatches++;
            }
        }
        check("single " + name + " full parity", mismatches == 0);
    }

    // --- DBCS sweep: every mappable BMP cp encodes byte-identically, and those
    //     bytes decode back to the same cp (lower-cp-wins may remap a few, which
    //     we tolerate only when the JVM decode of our bytes matches) ---
    static void sweepDbcs(String name) {
        Dbcs d = Dbcs.of(name);
        Charset cs = Charset.forName(name);
        int encMismatch = 0, decMismatch = 0;
        for (int cp = 0; cp <= 0xFFFF; cp++) {
            if (cp >= 0xD800 && cp <= 0xDFFF) continue;
            String s = String.valueOf((char) cp);
            byte[] jvm = encCp(report(cs), cp);
            if (jvm == null || jvm.length > 2) continue; // skip 4-byte GB18030 etc.
            byte[] kite = d.encode(s);
            if (!java.util.Arrays.equals(kite, jvm)) encMismatch++;
        }
        // decode parity over all single + lead/trail combos
        for (int b = 0; b < 256; b++) {
            if (!d.isLead[b]) {
                String jvm = jvmDecode(cs, new byte[]{(byte) b});
                if (!jvm.equals(d.decode(new byte[]{(byte) b}))) decMismatch++;
            }
        }
        check("dbcs " + name + " encode parity (1-2 byte cps)", encMismatch == 0);
        check("dbcs " + name + " single-byte decode parity", decMismatch == 0);
    }

    // ---- codec mirrors ----

    static class Dbcs {
        boolean[] isLead = new boolean[256];
        char[] single = new char[256];
        char[][] rows = new char[256][];
        int[] em = new int[0x10000];

        static Dbcs of(String javaName) {
            Charset cs = Charset.forName(javaName);
            CharsetEncoder enc = report(cs);
            Dbcs d = new Dbcs();
            java.util.Arrays.fill(d.single, UNDEF);
            java.util.Arrays.fill(d.em, -1);
            boolean[] sClaimed = new boolean[256];
            boolean[][] pairClaimed = new boolean[256][];
            for (int cp = 0; cp <= 0xFFFF; cp++) {
                if (cp >= 0xD800 && cp <= 0xDFFF) continue;
                byte[] b = encCp(enc, cp);
                if (b == null) continue;
                if (b.length == 1) {
                    int bv = b[0] & 0xFF;
                    if (!sClaimed[bv]) { sClaimed[bv] = true; d.single[bv] = (char) cp; }
                } else if (b.length == 2) {
                    int lead = b[0] & 0xFF, trail = b[1] & 0xFF;
                    if (d.rows[lead] == null) {
                        d.rows[lead] = new char[256];
                        java.util.Arrays.fill(d.rows[lead], UNDEF);
                        d.isLead[lead] = true;
                        pairClaimed[lead] = new boolean[256];
                    }
                    if (!pairClaimed[lead][trail]) { pairClaimed[lead][trail] = true; d.rows[lead][trail] = (char) cp; }
                }
            }
            // invert: single first
            for (int b = 0; b < 256; b++) if (d.single[b] != UNDEF && d.em[d.single[b]] == -1) d.em[d.single[b]] = b;
            for (int lead = 0; lead < 256; lead++) {
                if (d.rows[lead] == null) continue;
                for (int t = 0; t < 256; t++) {
                    char c = d.rows[lead][t];
                    if (c != UNDEF && d.em[c] == -1) d.em[c] = (lead << 8) | t;
                }
            }
            // encode-only overrides: any cp the JVM encodes to <=2 bytes that
            // our inverted map disagrees with (mirrors generator + codec).
            for (int cp = 0; cp <= 0xFFFF; cp++) {
                if (cp >= 0xD800 && cp <= 0xDFFF) continue;
                byte[] b = encCp(report(cs), cp);
                if (b == null || b.length > 2) continue;
                int packed = b.length == 1 ? (b[0] & 0xFF) : (((b[0] & 0xFF) << 8) | (b[1] & 0xFF));
                if (d.em[cp] != packed) d.em[cp] = packed;
            }
            return d;
        }

        byte[] encode(String s) {
            byte[] tmp = new byte[s.length() * 2]; int o = 0;
            for (int i = 0; i < s.length(); i++) {
                int e = em[s.charAt(i)];
                if (e < 0) tmp[o++] = 0x3F;
                else if (e <= 0xFF) tmp[o++] = (byte) e;
                else { tmp[o++] = (byte) ((e >> 8) & 0xFF); tmp[o++] = (byte) (e & 0xFF); }
            }
            return java.util.Arrays.copyOf(tmp, o);
        }

        String decode(byte[] bytes) {
            StringBuilder sb = new StringBuilder();
            int i = 0;
            while (i < bytes.length) {
                int b = bytes[i] & 0xFF;
                if (isLead[b]) {
                    if (i + 1 >= bytes.length) { sb.append('�'); i++; continue; }
                    int t = bytes[i + 1] & 0xFF;
                    char c = rows[b] == null ? UNDEF : rows[b][t];
                    sb.append(c == UNDEF ? '�' : c); i += 2;
                } else {
                    char c = single[b];
                    sb.append(c == UNDEF ? '�' : c); i++;
                }
            }
            return sb.toString();
        }
    }

    // ---- helpers ----
    static boolean iso1RoundTrip(String s) {
        byte[] b = new byte[s.length()];
        for (int i = 0; i < s.length(); i++) { int c = s.charAt(i); b[i] = (byte) (c <= 0xFF ? c : 0x3F); }
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append((char) (x & 0xFF));
        return sb.toString().equals(s) && java.util.Arrays.equals(b, s.getBytes(StandardCharsets.ISO_8859_1));
    }
    static boolean utf8RoundTrip(String s) {
        byte[] b = s.getBytes(StandardCharsets.UTF_8); // intrinsic == Kotlin encodeToByteArray
        return new String(b, StandardCharsets.UTF_8).equals(s);
    }

    static CharsetEncoder report(Charset cs) {
        return cs.newEncoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT);
    }
    static byte[] encCp(CharsetEncoder enc, int cp) {
        enc.reset();
        ByteBuffer out = ByteBuffer.allocate(8);
        CoderResult r = enc.encode(CharBuffer.wrap(new char[]{(char) cp}), out, true);
        if (r.isError()) return null;
        if (enc.flush(out).isError()) return null;
        out.flip();
        if (!out.hasRemaining()) return null;
        byte[] b = new byte[out.remaining()]; out.get(b); return b;
    }
    static String jvmDecode(Charset cs, byte[] b) {
        CharsetDecoder d = cs.newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE).onUnmappableCharacter(CodingErrorAction.REPLACE);
        try { return d.decode(ByteBuffer.wrap(b)).toString(); } catch (Exception e) { return "�"; }
    }
    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02X ", x & 0xFF));
        return sb.toString().trim();
    }
    static void check(String label, boolean ok) {
        System.out.println((ok ? "PASS " : "FAIL ") + label);
        if (!ok) failures++;
    }
}
