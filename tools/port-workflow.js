export const meta = {
  name: 'kiteqr-port',
  description: 'Port ZXing core (Java) to pure common Kotlin under :kiteqr',
  phases: [
    { title: 'Charset', detail: 'Build KiteCharset abstraction + generate CJK/single-byte tables from the JVM' },
    { title: 'Port', detail: 'Per-package builder agents translate every .java to faithful Kotlin' },
  ],
}

const ZX  = '/Users/macbook/StudioProjects/zxing-master/core/src/main/java/com/google/zxing'
const OUT = '/Users/macbook/StudioProjects/KiteQR/kiteqr/src/commonMain/kotlin/io/github/yuroyami/kiteqr'

// ─── The porting contract every builder agent obeys ──────────────────────────
const CONTRACT = `
You are porting Google ZXing's \`core\` Java source to PURE COMMON KOTLIN for a
Kotlin Multiplatform library named KiteQR. The core depends on kotlin-stdlib ONLY:
no java.*, no expect/actual, no platform APIs. It must compile for JVM, Native,
JS and Wasm from commonMain.

PACKAGE REMAP: every \`com.google.zxing\` becomes \`io.github.yuroyami.kiteqr\`
in the \`package\` line AND in every \`import\`. Subpackage path is preserved
(e.g. com.google.zxing.qrcode.encoder -> io.github.yuroyami.kiteqr.qrcode.encoder).
Kotlin requires explicit imports across packages just like Java — port them.

FILES: one .kt per .java, SAME base name, written to the output directory given.
Read each Java file IN FULL before porting it. Preserve EVERY class, method and
field NAME exactly (this is what keeps cross-file references resolving without
coordination). Preserve algorithm and control flow line-for-line; this is a
translation, not a redesign.

KEEP the Apache-2.0 license header verbatim at the top of each file, then add one
line: \`// Ported to Kotlin for KiteQR from ZXing core/.../<Name>.java (Apache-2.0).\`

BIT OPS (the #1 source of bugs — be meticulous):
  Java  >>>  -> Kotlin .ushr() ;  >>  -> .shr() ;  <<  -> .shl()
  Java  &   -> .and() ;  |  -> .or() ;  ^  -> .xor() ;  ~x -> x.inv()
  Kotlin infix bitwise has LOWER precedence than +,-,*,<,==. PARENTHESISE
  generously: \`(a shl 8) or (b and 0xff)\`, \`((x ushr 4) and 0x0f)\`.
  \`byte\` is SIGNED in both languages. To get an unsigned int from a byte:
  \`(b.toInt() and 0xff)\`. Never rely on implicit byte->int sign behavior.
  char/int: \`(char)x\` -> \`x.toChar()\` ; \`(int)c\` -> \`c.code\` ; build a Char
  from a code with \`Char(code)\` or \`code.toChar()\`.

TYPES & STDLIB:
  System.arraycopy(s,sp,d,dp,n) -> s.copyInto(d, dp, sp, sp+n)
  Arrays.fill(a,v) -> a.fill(v) ; Arrays.copyOf(a,n) -> a.copyOf(n)
  Arrays.sort(a) -> a.sort() ; Arrays.sort(a, cmp) -> use a.sortedWith / a custom
    in-place sort that preserves behavior; ZXing sometimes needs a STABLE sort.
  Arrays.equals -> a.contentEquals(b) ; Arrays.hashCode -> a.contentHashCode()
  Arrays.asList / Collections -> Kotlin listOf/mutableListOf etc.
  java.util.List<T> -> List<T>/MutableList<T> ; ArrayList<T>() -> ArrayList()
  Map/HashMap/EnumMap -> Map/MutableMap/HashMap (EnumMap -> HashMap or mutableMapOf)
  Math.* -> kotlin.math.* (abs, sqrt, min, max, round, floor, ceil, ln, etc.).
    Integer.bitCount -> Int.countOneBits() ; Integer.numberOfTrailingZeros ->
    Int.countTrailingZeroBits() ; Integer.highestOneBit / Long.* analogues.
  Integer.parseInt(s,16) -> s.toInt(16) ; Integer.toBinaryString -> toString(2).
  StringBuilder stays StringBuilder (kotlin.text). sb.append((char)c) ->
    sb.append(c.toChar()). sb.setLength(0) -> sb.setLength(0) (ok). new String(
    charArray) -> charArray.concatToString().
  String.getBytes(charset) / new String(bytes, off, len, charset) -> use the
    KiteCharset abstraction in io.github.yuroyami.kiteqr.common.charset:
      charset.encode(s)               // String -> ByteArray
      charset.decode(bytes, off, len) // ByteArray -> String
    For a charset object passed around as java.nio.charset.Charset, use KiteCharset.
    For Charset.forName(name) use KiteCharsets.forName(name). StandardCharsets.X
    -> KiteCharsets.X (UTF_8, ISO_8859_1, US_ASCII, UTF_16BE).

ENUMS: Java enums with constructor args/fields/static maps -> Kotlin \`enum class\`
  with a primary constructor; \`values()\` -> \`entries\` (or values()); static
  init blocks building lookup maps -> a \`companion object\` with the maps + init.
  Enum used as Map key works in Kotlin.

EXCEPTIONS: ZXing's ReaderException, NotFoundException, FormatException,
  ChecksumException, FormatException, WriterException, ReedSolomonException.
  Several have a static \`getXInstance()\` returning a SHARED singleton with stack
  trace disabled (isStackTrace flag). Port faithfully: a \`companion object\` with
  the cached instance and the same factory method name. Throw with \`throw\`.
  Checked-exception \`throws\` clauses disappear (Kotlin has none) — just remove them.

MISC: @Override -> override. \`final\` field -> \`val\`. \`assert x\` -> remove (or
  \`require\`/\`check\` only if it has no side effects). \`instanceof\` -> \`is\`.
  Ternary a?b:c -> \`if (a) b else c\`. Labeled breaks/continues: Kotlin supports
  \`label@\` / \`break@label\`. for(int i=...;...) -> idiomatic Kotlin loop with the
  SAME bounds. Inner/anonymous classes -> nested class or object/lambda as fits.
  Keep Float vs Double EXACTLY as upstream (QR detector math is Float — \`1.0f\`).
  Do NOT use \`!!\` to paper over nullability; model nullability honestly with \`?\`.

Return ONLY the structured receipt. Do not write prose to the user.
`.trim()

function builderPrompt(srcDir, outDir, recurse, label, extra) {
  return `${CONTRACT}

TASK (${label}):
Source Java dir: ${srcDir}
Output Kotlin dir: ${outDir} (create it; it may not exist yet)
${recurse ? 'Port every .java in this dir AND its subdirectories, preserving subpackage structure under the output dir.' :
            'Port ONLY the .java files DIRECTLY in this dir. Do NOT recurse into subdirectories (other agents own those).'}
${extra || ''}
List the source files first (ls/glob), read each fully, then write each .kt.
Verify every file you wrote actually exists before reporting.`
}

const RECEIPT = {
  type: 'object',
  properties: {
    label: { type: 'string' },
    filesWritten: { type: 'array', items: { type: 'string' } },
    count: { type: 'number' },
    concerns: { type: 'array', items: { type: 'string' },
      description: 'Files/spots a reviewer should double-check (bit ops, charset, tricky control flow).' },
  },
  required: ['label', 'filesWritten', 'count'],
}

// ─── PHASE A: charset keystone ───────────────────────────────────────────────
phase('Charset')
const charset = await agent(
`Build the KiteCharset abstraction + character-set tables for KiteQR, in PURE
COMMON KOTLIN (kotlin-stdlib only, no java.* at runtime).

Read these ZXing sources to learn the EXACT API the rest of the port needs:
  ${ZX}/common/StringUtils.java
  ${ZX}/common/CharacterSetECI.java
  ${ZX}/common/ECIEncoderSet.java
  ${ZX}/common/ECIStringBuilder.java
  ${ZX}/common/MinimalECIInput.java
ZXing uses java.nio.charset.Charset objects: Charset.forName(name),
StandardCharsets.{UTF_8, ISO_8859_1, US_ASCII, UTF_16BE}, s.getBytes(cs),
new String(bytes,off,len,cs), cs.name(), and a notion of "can this charset
encode this string" (used by the minimal encoders). It also auto-detects
Shift_JIS / GB2312 / others from raw bytes.

DELIVERABLE 1 — abstraction, write to:
  ${OUT}/common/charset/KiteCharset.kt
Define:
  interface KiteCharset { val name: String
      fun encode(text: String): ByteArray
      fun decode(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset): String
      fun canEncode(text: String): Boolean }
  object KiteCharsets {
      val UTF_8, ISO_8859_1, US_ASCII, UTF_16BE: KiteCharset   // hand-coded, no tables
      fun forName(name: String): KiteCharset?                  // accepts the aliases ZXing uses
      val all: List<KiteCharset> }
  Implement UTF-8 (use kotlin String.encodeToByteArray / ByteArray.decodeToString),
  ISO-8859-1 (byte<->char 0..255 identity), US-ASCII (0..127), UTF-16BE (big-endian,
  handle surrogate pairs) directly in Kotlin — NO generated table for these four.

DELIVERABLE 2 — generated tables. Write and RUN a Java generator (you have JDK 21:
javac + java; put it under /Users/macbook/StudioProjects/KiteQR/tools/charset-gen,
compile to that dir's build/, run it). For EACH of these charsets, ask the host
JVM's java.nio.charset for the mapping and emit a compact Kotlin table file under
  ${OUT}/common/charset/tables/
Single-byte charsets (emit a 256-char decode String; U+FFFF marks "undefined"):
  ISO-8859-2,3,4,5,6,7,8,9,10,11,13,14,15,16 ; windows-1250,1251,1252,1256 ;
  IBM437 (Cp437).
Double-byte CJK charsets (emit, per charset: a 256-char singleByte String for
  byte values that stand alone, an IntArray of valid lead bytes, and one 256-char
  row String per lead byte mapping the trail byte to a Char; U+FFFF = undefined):
  Shift_JIS (a.k.a SJIS — REQUIRED, QR Kanji mode depends on it), Big5, EUC-KR,
  and GBK/GB18030 (BMP / 2-byte coverage; document the GB18030 4-byte
  supplementary-plane gap as a TODO in a comment — do not block on it).
Generation method that guarantees byte-identical results to ZXing: enumerate
Unicode code points 0..0xFFFF, char.toString().getBytes(theCharset) with a
CharsetEncoder set to REPORT malformed/unmappable; record only mappable cps and
their byte sequence. Build the decode rows by inverting; on a 2-byte collision
prefer the LOWER code point. Derive the singleByte row the same way (length-1
encodings). Keep tables as Kotlin top-level \`internal val ... = "..."\` String /
IntArray constants — they compile fine even at ~15k chars.

DELIVERABLE 3 — codecs:
  ${OUT}/common/charset/SingleByteCharset.kt   (drives any single-byte table)
  ${OUT}/common/charset/DoubleByteCharset.kt   (generic DBCS walker: single-byte
     row first, else read a lead+trail pair; builds the encode map by inverting
     at init; decode unknown -> U+FFFD; encode unknown -> ? (0x3F) like the JVM)
Wire every generated table into KiteCharsets.forName / .all with the ECI alias
names ZXing's CharacterSetECI uses (e.g. "Shift_JIS","SJIS"; "GB2312","GBK",
"GB18030","EUC_CN"; "EUC-KR"; "Big5"; "ISO-8859-2"; "windows-1250"; ...).

VERIFY before reporting: write a tiny throwaway check (or reason it out) that
  KiteCharsets.forName("Shift_JIS")!!.encode("漢字") returns the same bytes the
  JVM gives for "漢字".getBytes("SJIS"), and that decode round-trips. Also that
  ISO-8859-1 and UTF-8 round-trip ASCII + "café".
Report the receipt: list every .kt you wrote.`,
  { label: 'charset', phase: 'Charset', effort: 'high', schema: RECEIPT })

log(`charset keystone: ${charset?.count ?? 0} files`)

// ─── PHASE B: per-package port (fan out) ─────────────────────────────────────
phase('Port')
// label, src-relative-subdir ('' = top-level root files), recurse, high-effort?
const GROUPS = [
  ['root',                       '',                              false, false],
  ['common',                     'common',                        false, true ],
  ['common.reedsolomon',         'common/reedsolomon',            false, true ],
  ['common.detector',            'common/detector',               false, false],
  ['qrcode',                     'qrcode',                        false, false],
  ['qrcode.encoder',             'qrcode/encoder',                false, true ],
  ['qrcode.decoder',             'qrcode/decoder',                false, true ],
  ['qrcode.detector',            'qrcode/detector',               false, true ],
  ['datamatrix',                 'datamatrix',                    false, false],
  ['datamatrix.encoder',         'datamatrix/encoder',            false, true ],
  ['datamatrix.decoder',         'datamatrix/decoder',            false, true ],
  ['datamatrix.detector',        'datamatrix/detector',           false, false],
  ['aztec',                      'aztec',                         false, false],
  ['aztec.encoder',              'aztec/encoder',                 false, true ],
  ['aztec.decoder',              'aztec/decoder',                 false, true ],
  ['aztec.detector',             'aztec/detector',                false, false],
  ['pdf417',                     'pdf417',                        false, false],
  ['pdf417.encoder',             'pdf417/encoder',                false, true ],
  ['pdf417.decoder',             'pdf417/decoder',                false, true ],
  ['pdf417.decoder.ec',          'pdf417/decoder/ec',             false, true ],
  ['pdf417.detector',            'pdf417/detector',               false, false],
  ['maxicode',                   'maxicode',                      false, false],
  ['maxicode.decoder',           'maxicode/decoder',              false, true ],
  ['oned',                       'oned',                          false, false],
  ['oned.rss',                   'oned/rss',                      false, false],
  ['oned.rss.expanded',          'oned/rss/expanded',             false, false],
  ['oned.rss.expanded.decoders', 'oned/rss/expanded/decoders',    false, false],
  ['multi',                      'multi',                         false, false],
  ['multi.qrcode',               'multi/qrcode',                  false, false],
  ['multi.qrcode.detector',      'multi/qrcode/detector',         false, false],
  ['client.result',              'client/result',                 false, false],
]

const results = await parallel(GROUPS.map(([label, sub, recurse, hi]) => () => {
  const srcDir = sub ? `${ZX}/${sub}` : ZX
  const outDir = sub ? `${OUT}/${sub}` : OUT
  const extra = label === 'common'
    ? 'NOTE: StringUtils, CharacterSetECI, ECIEncoderSet, ECIStringBuilder, ECIInput, MinimalECIInput and CharacterSetECI use charsets. Port them to consume io.github.yuroyami.kiteqr.common.charset.KiteCharset / KiteCharsets (already written in Phase A — read those files for the exact API). CharacterSetECI.getCharset() should return a KiteCharset.'
    : (label === 'root'
      ? 'These are the top-level com.google.zxing types: BarcodeFormat, Binarizer, BinaryBitmap, the *Exception types, the LuminanceSource hierarchy (LuminanceSource, RGBLuminanceSource, GrayscaleLuminanceSource, InvertedLuminanceSource, PlanarYUVLuminanceSource), Reader/Writer interfaces, Result, ResultPoint, ResultPointCallback, ResultMetadataType, Dimension, DecodeHintType, EncodeHintType, MultiFormatReader, MultiFormatWriter. Port ONLY files directly here.'
      : '')
  return agent(builderPrompt(srcDir, outDir, recurse, label, extra),
    { label: `port:${label}`, phase: 'Port', schema: RECEIPT, ...(hi ? { effort: 'high' } : {}) })
}))

const ok = results.filter(Boolean)
const totalFiles = (charset?.count ?? 0) + ok.reduce((n, r) => n + (r.count || 0), 0)
const allConcerns = ok.flatMap(r => (r.concerns || []).map(c => `[${r.label}] ${c}`))
log(`ported ${ok.length}/${GROUPS.length} packages, ${totalFiles} files total`)

return {
  charsetFiles: charset?.filesWritten ?? [],
  packages: ok.map(r => ({ label: r.label, count: r.count })),
  totalFiles,
  failedGroups: GROUPS.length - ok.length,
  concerns: allConcerns,
}
