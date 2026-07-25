# Compatibility with ZXing

KiteQR is a class-for-class port of ZXing's `core` — all 239 classes, with the
upstream algorithm and class layout intact — so in almost every case it returns
exactly what ZXing returns. This page lists the places where it does not, and
why.

The one part that is not a translation is the character-set layer. Common Kotlin
has no `java.nio.charset`, so KiteQR replaces it with generated tables; the
parity checks below are what keeps that replacement honest.

## Verified parity

These are checked mechanically, not by eye:

- **Charsets and ECI.** Every charset table is validated against the JVM's own
  `java.nio.charset` codecs — encode across the whole BMP, and decode for every
  one- and two-byte sequence, for all 21 JDK-backed charsets. GB18030's 4-byte
  sequences (including the supplementary planes) are checked too. See
  `JvmCharsetParityTest`.
- **ECI coverage.** All 27 `CharacterSetECI` entries resolve to a charset, and
  every alias the JVM accepts resolves in KiteQR as well.

## Known deviations

### Calendar events use UTC for local-time values

RFC 2445 lets a `DTSTART` / `DTEND` be written three ways:

| Form | Example | KiteQR |
|---|---|---|
| Date only | `20081021` | Midnight UTC — same as ZXing |
| UTC date-time | `20081021T123000Z` | Exact — same as ZXing |
| **Local** date-time | `20081021T123000` | **Interpreted as UTC** |

On the JVM, ZXing resolves the third form against the host's default
`TimeZone`. Common Kotlin has no access to a host timezone, so KiteQR
interprets it as UTC instead. A local-time event therefore comes back shifted
by the reader's UTC offset.

If you need host-local semantics, read `CalendarParsedResult.getStartTimestamp()`
as a UTC instant and apply the offset yourself — with `kotlinx-datetime`, for
example — or prefer QR payloads that use the trailing-`Z` form.

### Date rendering is fixed, not locale-aware

`CalendarParsedResult.getDisplayResult()` renders timestamps as
`yyyy-MM-dd HH:mm:ss` (or `yyyy-MM-dd` for all-day events). ZXing uses the JVM's
locale-aware `DateFormat.MEDIUM`, which common Kotlin has no equivalent for.
The parsed numeric timestamps are unaffected — only the human-readable string
differs. Format it yourself if you need a localised rendering.

### The API keeps ZXing's Java accessors

Ported classes keep their upstream method names, so it is `result.getText()`
and `matrix.getWidth()`, not `result.text` / `matrix.width`. This keeps the
port a mechanical translation and keeps cross-file references resolving against
the upstream source.
