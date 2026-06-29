export const meta = {
  name: 'kiteqr-port-rest',
  description: 'Port the remaining ZXing symbologies (oned/pdf417/aztec/maxicode/multi/client) to Kotlin',
  phases: [{ title: 'Port', detail: 'One builder agent per remaining package' }],
}

const ZX  = '/Users/macbook/StudioProjects/zxing-master/core/src/main/java/com/google/zxing'
const OUT = '/Users/macbook/StudioProjects/KiteQR/kiteqr/src/commonMain/kotlin/io/github/yuroyami/kiteqr'

const CONTRACT = `
You are porting Google ZXing's \`core\` Java source to PURE COMMON KOTLIN for the
KiteQR Kotlin-Multiplatform library. kotlin-stdlib ONLY: no java.*, no
expect/actual, no platform APIs. Must compile for JVM, Native, JS and Wasm.

PACKAGE REMAP: \`com.google.zxing\` -> \`io.github.yuroyami.kiteqr\` in the
\`package\` line AND every \`import\`; subpackage path preserved. Kotlin needs
explicit cross-package imports like Java.

One .kt per .java, SAME base name. Read each Java file IN FULL first. Preserve
EVERY class/method/field NAME exactly. Translate line-for-line — algorithm and
control flow unchanged. Keep the Apache-2.0 header, then add:
\`// Ported to Kotlin for KiteQR from ZXing core/.../<Name>.java (Apache-2.0).\`

BIT OPS (the #1 bug source): Java >>> -> .ushr(); >> -> .shr(); << -> .shl();
& -> .and(); | -> .or(); ^ -> .xor(); ~x -> x.inv(). Kotlin infix bitwise is
LOWER precedence than +,-,*,<,== — PARENTHESISE: (a shl 8) or (b and 0xff).
byte is SIGNED; unsigned int from byte = (b.toInt() and 0xff). (char)x ->
x.toChar(); (int)c -> c.code; new char from code -> Char(code).

STDLIB: System.arraycopy(s,sp,d,dp,n) -> s.copyInto(d,dp,sp,sp+n);
Arrays.fill -> .fill; Arrays.copyOf -> .copyOf; Arrays.copyOfRange -> .copyOfRange;
Arrays.sort(a,cmp) -> stable sort preserving behavior; Arrays.equals ->
.contentEquals; Math.* -> kotlin.math.*; Integer.bitCount -> Int.countOneBits();
Integer.numberOfTrailingZeros -> Int.countTrailingZeroBits(); Integer.parseInt(s,r)
 -> s.toInt(r); StringBuilder stays; sb.append((char)c) -> sb.append(c.toChar());
new String(chars) -> chars.concatToString(); String.getBytes(cs)/new String(bytes,
cs) -> use io.github.yuroyami.kiteqr.common.charset.KiteCharset (cs.encode(s) /
cs.decode(bytes,off,len)); Charset.forName -> KiteCharsets.forName; StandardCharsets.X
 -> KiteCharsets.X. java.util List/Map/ArrayList/HashMap -> Kotlin equivalents;
EnumMap -> HashMap. @Override -> override; final field -> val; instanceof -> is;
ternary -> if/else; labeled break supported (label@ / break@label).

EXCEPTIONS already ported in the project (read them if needed): NotFoundException,
FormatException, ChecksumException, ReaderException, WriterException,
ReedSolomonException — in io.github.yuroyami.kiteqr.*. Use their existing factory
methods (e.g. NotFoundException.getNotFoundInstance(),
FormatException.getFormatInstance()). Do NOT redefine them.

The foundation is ALREADY PORTED and on disk — common (BitMatrix, BitArray,
BitSource, GridSampler, DecoderResult, DetectorResult, reedsolomon, the charset
layer), the top-level types (BarcodeFormat, Result, ResultPoint, LuminanceSource,
BinaryBitmap, Reader/Writer, hint enums), and the whole qrcode + (partial)
datamatrix packages. When in doubt about a foundation type's Kotlin signature,
READ the existing .kt under ${OUT} rather than guessing — names match Java.

Notable already-ported signatures: BitMatrix has get(x,y):Boolean, set(x,y),
getWidth():Int, getHeight():Int. DetectorResult(bits, points: Array<ResultPoint>)
— points are NON-NULL (Array<ResultPoint>, not nullable). Result.getText() is
String?. ResultPoint.orderBestPatterns(Array<ResultPoint>).

Return ONLY the structured receipt.
`.trim()

const RECEIPT = {
  type: 'object',
  properties: {
    label: { type: 'string' },
    filesWritten: { type: 'array', items: { type: 'string' } },
    count: { type: 'number' },
    concerns: { type: 'array', items: { type: 'string' } },
  },
  required: ['label', 'count'],
}

const HI = new Set([
  'oned', 'oned/rss/expanded/decoders', 'pdf417/decoder', 'pdf417/decoder/ec',
  'pdf417/encoder', 'datamatrix/encoder', 'aztec/decoder', 'maxicode/decoder',
])

phase('Port')
const groups = typeof args === 'string' ? JSON.parse(args) : args // [{dir, files:[base...]}]
const results = await parallel(groups.map((g) => () => {
  const srcDir = `${ZX}/${g.dir}`
  const outDir = `${OUT}/${g.dir}`
  const list = g.files.map((f) => `${f}.java`).join(', ')
  const prompt = `${CONTRACT}

TASK — package ${g.dir}:
Source Java dir: ${srcDir}
Output Kotlin dir: ${outDir} (create if missing)
Port EXACTLY these ${g.files.length} files (others in this dir, if any, are
already done — do NOT touch them): ${list}
Read each from the source dir, write the .kt to the output dir, verify each
exists, then report.`
  return agent(prompt, {
    label: `port:${g.dir}`, phase: 'Port', schema: RECEIPT,
    ...(HI.has(g.dir) ? { effort: 'high' } : {}),
  })
}))

const ok = results.filter(Boolean)
const total = ok.reduce((n, r) => n + (r.count || 0), 0)
log(`ported ${ok.length}/${groups.length} packages, ${total} files`)
return {
  packages: ok.map((r) => ({ label: r.label, count: r.count })),
  total,
  failed: groups.length - ok.length,
  concerns: ok.flatMap((r) => (r.concerns || []).map((c) => `[${r.label}] ${c}`)),
}
