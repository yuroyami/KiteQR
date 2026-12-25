/*
 * Copyright 2026 ZXing authors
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

import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import kotlin.test.*

/**
 * Tests [CharacterSetECI].
 */
class CharacterSetECITest {

  @Test
  fun testStandardCharsets() {
    assertSame(CharacterSetECI.ISO8859_1, CharacterSetECI.getCharacterSetECI(KiteCharsets.ISO_8859_1))
    assertSame(CharacterSetECI.ISO8859_1, CharacterSetECI.getCharacterSetECIByName("ISO-8859-1"))
    assertSame(CharacterSetECI.ISO8859_1, CharacterSetECI.getCharacterSetECIByValue(1))
    assertSame(KiteCharsets.ISO_8859_1, CharacterSetECI.ISO8859_1.getCharset())

    assertSame(CharacterSetECI.UTF8, CharacterSetECI.getCharacterSetECI(KiteCharsets.UTF_8))
    assertSame(CharacterSetECI.UTF8, CharacterSetECI.getCharacterSetECIByName("UTF-8"))
    assertSame(CharacterSetECI.UTF8, CharacterSetECI.getCharacterSetECIByValue(26))
    assertSame(KiteCharsets.UTF_8, CharacterSetECI.UTF8.getCharset())

    assertSame(CharacterSetECI.ASCII, CharacterSetECI.getCharacterSetECI(KiteCharsets.US_ASCII))
    assertSame(CharacterSetECI.ASCII, CharacterSetECI.getCharacterSetECIByName("US-ASCII"))
    assertSame(CharacterSetECI.ASCII, CharacterSetECI.getCharacterSetECIByValue(27))
    assertSame(KiteCharsets.US_ASCII, CharacterSetECI.ASCII.getCharset())

    assertSame(CharacterSetECI.UnicodeBigUnmarked,
               CharacterSetECI.getCharacterSetECI(KiteCharsets.UTF_16BE))
    assertSame(CharacterSetECI.UnicodeBigUnmarked, CharacterSetECI.getCharacterSetECIByName("UTF-16BE"))
    assertSame(CharacterSetECI.UnicodeBigUnmarked, CharacterSetECI.getCharacterSetECIByValue(25))
    assertSame(KiteCharsets.UTF_16BE, CharacterSetECI.UnicodeBigUnmarked.getCharset())
  }

  @Test
  fun testGB18030UsesPrimaryCharset() {
    assertSame(CharacterSetECI.GB18030, CharacterSetECI.getCharacterSetECIByName("GBK"))
    assertSame(CharacterSetECI.GB18030, CharacterSetECI.getCharacterSetECIByValue(29))
    assertEquals(KiteCharsets.forName("GB18030")!!, CharacterSetECI.GB18030.getCharset())
  }

}
