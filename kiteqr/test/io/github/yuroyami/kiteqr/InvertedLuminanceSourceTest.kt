/*
 * Copyright 2020 ZXing authors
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

package io.github.yuroyami.kiteqr

import kotlin.test.*

/**
 * Tests [InvertedLuminanceSource].
 */
class InvertedLuminanceSourceTest {

  @Test
  fun testInverted() {
    val source: LuminanceSource = RGBLuminanceSource(2, 1, intArrayOf(0xFFFFFF, 0))
    assertContentEquals(byteArrayOf( 0xFF.toByte(), 0 ), source.getRow(0, null))
    val inverted = InvertedLuminanceSource(source)
    assertContentEquals(byteArrayOf( 0, 0xFF.toByte() ), inverted.getRow(0, null))
  }

}
