/*
 * Copyright 2006 Jeremias Maerki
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

package io.github.yuroyami.kiteqr.datamatrix.encoder

import kotlin.test.*

/**
 * Tests the DataMatrix placement algorithm.
 */
class PlacementTest {

  private val SPACE = Regex(" ")

  @Test
  fun testPlacement() {
    val codewords = unvisualize("66 74 78 66 74 78 129 56 35 102 192 96 226 100 156 1 107 221") //"AIMAIM" encoded
    val placement = DebugPlacement(codewords, 12, 12)
    placement.place()
    val expected = arrayOf(
        "011100001111",
        "001010101000",
        "010001010100",
        "001010100010",
        "000111000100",
        "011000010100",
        "000100001101",
        "011000010000",
        "001100001101",
        "100010010111",
        "011101011010",
        "001011001010")
    val actual = placement.toBitFieldStringArray()
    for (i in 0 until actual.size) {
      assertEquals(expected[i], actual[i], "Row " + i)
    }
  }

  private fun unvisualize(visualized: CharSequence): String {
    val sb = StringBuilder()
    for (token in SPACE.split(visualized)) {
      sb.append(token.toInt().toChar())
    }
    return sb.toString()
  }

}
