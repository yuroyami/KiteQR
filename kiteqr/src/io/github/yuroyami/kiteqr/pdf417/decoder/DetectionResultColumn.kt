/*
 * Copyright 2013 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../DetectionResultColumn.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.decoder

internal open class DetectionResultColumn(boundingBox: BoundingBox) {

  private val boundingBox: BoundingBox = BoundingBox(boundingBox)
  private val codewords: Array<Codeword?> = arrayOfNulls(boundingBox.getMaxY() - boundingBox.getMinY() + 1)

  fun getCodewordNearby(imageRow: Int): Codeword? {
    var codeword = getCodeword(imageRow)
    if (codeword != null) {
      return codeword
    }
    for (i in 1 until MAX_NEARBY_DISTANCE) {
      var nearImageRow = imageRowToCodewordIndex(imageRow) - i
      if (nearImageRow >= 0) {
        codeword = codewords[nearImageRow]
        if (codeword != null) {
          return codeword
        }
      }
      nearImageRow = imageRowToCodewordIndex(imageRow) + i
      if (nearImageRow < codewords.size) {
        codeword = codewords[nearImageRow]
        if (codeword != null) {
          return codeword
        }
      }
    }
    return null
  }

  fun imageRowToCodewordIndex(imageRow: Int): Int {
    return imageRow - boundingBox.getMinY()
  }

  fun setCodeword(imageRow: Int, codeword: Codeword?) {
    codewords[imageRowToCodewordIndex(imageRow)] = codeword
  }

  fun getCodeword(imageRow: Int): Codeword? {
    return codewords[imageRowToCodewordIndex(imageRow)]
  }

  fun getBoundingBox(): BoundingBox {
    return boundingBox
  }

  fun getCodewords(): Array<Codeword?> {
    return codewords
  }

  override fun toString(): String {
    val builder = StringBuilder()
    var row = 0
    for (codeword in codewords) {
      if (codeword == null) {
        builder.append(format3(row++)).append(":    |   \n")
        continue
      }
      builder.append(format3(row++)).append(": ")
        .append(format3(codeword.getRowNumber())).append('|')
        .append(format3(codeword.getValue())).append('\n')
    }
    return builder.toString()
  }

  companion object {
    private const val MAX_NEARBY_DISTANCE = 5

    private fun format3(value: Int): String {
      val s = value.toString()
      return if (s.length >= 3) s else " ".repeat(3 - s.length) + s
    }
  }

}
