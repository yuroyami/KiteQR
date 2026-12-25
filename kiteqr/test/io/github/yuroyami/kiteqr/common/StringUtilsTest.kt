/*
 * Copyright 2012 ZXing authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.yuroyami.kiteqr.common

import io.github.yuroyami.kiteqr.JavaRandom
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import io.github.yuroyami.kiteqr.toBytes
import kotlin.test.*

/**
 * Tests [StringUtils].
 */
class StringUtilsTest {

  @Test
  fun testRandom() {
    val r = JavaRandom(1234L)
    val bytes = ByteArray(1000)
    r.nextBytes(bytes)
    // Deviation: upstream expects the default charset of the JVM. KiteQR always falls back to ISO-8859-1.
    assertEquals(KiteCharsets.ISO_8859_1, StringUtils.guessCharset(bytes, null))
  }

  @Test
  fun testShortShiftJIS1() {
    // 金魚
    doTest(byteArrayOf( 0x8b.toByte(), 0xe0.toByte(), 0x8b.toByte(), 0x9b.toByte(), ), StringUtils.SHIFT_JIS_CHARSET!!, "SJIS")
  }

  @Test
  fun testShortISO885911() {
    // båd
    doTest(byteArrayOf( 0x62.toByte(), 0xe5.toByte(), 0x64.toByte(), ), KiteCharsets.ISO_8859_1, "ISO8859_1")
  }

  @Test
  fun testShortUTF81() {
    // Español
    doTest(byteArrayOf( 0x45.toByte(), 0x73.toByte(), 0x70.toByte(), 0x61.toByte(), 0xc3.toByte(),
                        0xb1.toByte(), 0x6f.toByte(), 0x6c.toByte() ),
           KiteCharsets.UTF_8, "UTF8")
  }

  @Test
  fun testMixedShiftJIS1() {
    // Hello 金!
    doTest(byteArrayOf( 0x48.toByte(), 0x65.toByte(), 0x6c.toByte(), 0x6c.toByte(), 0x6f.toByte(),
                        0x20.toByte(), 0x8b.toByte(), 0xe0.toByte(), 0x21.toByte(), ),
           StringUtils.SHIFT_JIS_CHARSET!!, "SJIS")
  }

  @Test
  fun testUTF16BE() {
    // 调压柜
    doTest(byteArrayOf( 0xFE.toByte(), 0xFF.toByte(), 0x8c.toByte(), 0x03.toByte(), 0x53.toByte(), 0x8b.toByte(),
                        0x67.toByte(), 0xdc.toByte(), ),
           KiteCharsets.UTF_16,
           KiteCharsets.UTF_16.name)
  }

  @Test
  fun testUTF16LE() {
    // 调压柜
    doTest(byteArrayOf( 0xFF.toByte(), 0xFE.toByte(), 0x03.toByte(), 0x8c.toByte(), 0x8b.toByte(), 0x53.toByte(),
                        0xdc.toByte(), 0x67.toByte(), ),
           KiteCharsets.UTF_16,
           KiteCharsets.UTF_16.name)
  }

  private fun doTest(bytes: ByteArray, charset: KiteCharset, encoding: String) {
    val guessedCharset = StringUtils.guessCharset(bytes, null)
    val guessedEncoding = StringUtils.guessEncoding(bytes, null)
    assertEquals(charset, guessedCharset)
    assertEquals(encoding, guessedEncoding)
  }

}
