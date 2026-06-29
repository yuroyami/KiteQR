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
// Ported to Kotlin for KiteQR from ZXing core/.../DetectionResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.decoder

import io.github.yuroyami.kiteqr.pdf417.PDF417Common

/**
 * @author Guenther Grau
 */
internal class DetectionResult(
  private val barcodeMetadata: BarcodeMetadata,
  private var boundingBox: BoundingBox?,
) {

  private val barcodeColumnCount: Int = barcodeMetadata.getColumnCount()
  private val detectionResultColumns: Array<DetectionResultColumn?> = arrayOfNulls(barcodeColumnCount + 2)

  fun getDetectionResultColumns(): Array<DetectionResultColumn?> {
    adjustIndicatorColumnRowNumbers(detectionResultColumns[0])
    adjustIndicatorColumnRowNumbers(detectionResultColumns[barcodeColumnCount + 1])
    var unadjustedCodewordCount = PDF417Common.MAX_CODEWORDS_IN_BARCODE
    var previousUnadjustedCount: Int
    do {
      previousUnadjustedCount = unadjustedCodewordCount
      unadjustedCodewordCount = adjustRowNumbers()
    } while (unadjustedCodewordCount > 0 && unadjustedCodewordCount < previousUnadjustedCount)
    return detectionResultColumns
  }

  private fun adjustIndicatorColumnRowNumbers(detectionResultColumn: DetectionResultColumn?) {
    if (detectionResultColumn != null) {
      (detectionResultColumn as DetectionResultRowIndicatorColumn)
        .adjustCompleteIndicatorColumnRowNumbers(barcodeMetadata)
    }
  }

  // TODO ensure that no detected codewords with unknown row number are left
  // we should be able to estimate the row height and use it as a hint for the row number
  // we should also fill the rows top to bottom and bottom to top
  /**
   * @return number of codewords which don't have a valid row number. Note that the count is not accurate as codewords
   * will be counted several times. It just serves as an indicator to see when we can stop adjusting row numbers
   */
  private fun adjustRowNumbers(): Int {
    val unadjustedCount = adjustRowNumbersByRow()
    if (unadjustedCount == 0) {
      return 0
    }
    for (barcodeColumn in 1 until barcodeColumnCount + 1) {
      val codewords = detectionResultColumns[barcodeColumn]!!.getCodewords()
      for (codewordsRow in codewords.indices) {
        if (codewords[codewordsRow] == null) {
          continue
        }
        if (!codewords[codewordsRow]!!.hasValidRowNumber()) {
          adjustRowNumbers(barcodeColumn, codewordsRow, codewords)
        }
      }
    }
    return unadjustedCount
  }

  private fun adjustRowNumbersByRow(): Int {
    adjustRowNumbersFromBothRI()
    // TODO we should only do full row adjustments if row numbers of left and right row indicator column match.
    // Maybe it's even better to calculated the height (in codeword rows) and divide it by the number of barcode
    // rows. This, together with the LRI and RRI row numbers should allow us to get a good estimate where a row
    // number starts and ends.
    val unadjustedCount = adjustRowNumbersFromLRI()
    return unadjustedCount + adjustRowNumbersFromRRI()
  }

  private fun adjustRowNumbersFromBothRI() {
    if (detectionResultColumns[0] == null || detectionResultColumns[barcodeColumnCount + 1] == null) {
      return
    }
    val lriCodewords = detectionResultColumns[0]!!.getCodewords()
    val rriCodewords = detectionResultColumns[barcodeColumnCount + 1]!!.getCodewords()
    for (codewordsRow in lriCodewords.indices) {
      if (lriCodewords[codewordsRow] != null &&
        rriCodewords[codewordsRow] != null &&
        lriCodewords[codewordsRow]!!.getRowNumber() == rriCodewords[codewordsRow]!!.getRowNumber()
      ) {
        for (barcodeColumn in 1..barcodeColumnCount) {
          val codeword = detectionResultColumns[barcodeColumn]!!.getCodewords()[codewordsRow]
          if (codeword == null) {
            continue
          }
          codeword.setRowNumber(lriCodewords[codewordsRow]!!.getRowNumber())
          if (!codeword.hasValidRowNumber()) {
            detectionResultColumns[barcodeColumn]!!.getCodewords()[codewordsRow] = null
          }
        }
      }
    }
  }

  private fun adjustRowNumbersFromRRI(): Int {
    if (detectionResultColumns[barcodeColumnCount + 1] == null) {
      return 0
    }
    var unadjustedCount = 0
    val codewords = detectionResultColumns[barcodeColumnCount + 1]!!.getCodewords()
    for (codewordsRow in codewords.indices) {
      if (codewords[codewordsRow] == null) {
        continue
      }
      val rowIndicatorRowNumber = codewords[codewordsRow]!!.getRowNumber()
      var invalidRowCounts = 0
      var barcodeColumn = barcodeColumnCount + 1
      while (barcodeColumn > 0 && invalidRowCounts < ADJUST_ROW_NUMBER_SKIP) {
        val codeword = detectionResultColumns[barcodeColumn]!!.getCodewords()[codewordsRow]
        if (codeword != null) {
          invalidRowCounts = adjustRowNumberIfValid(rowIndicatorRowNumber, invalidRowCounts, codeword)
          if (!codeword.hasValidRowNumber()) {
            unadjustedCount++
          }
        }
        barcodeColumn--
      }
    }
    return unadjustedCount
  }

  private fun adjustRowNumbersFromLRI(): Int {
    if (detectionResultColumns[0] == null) {
      return 0
    }
    var unadjustedCount = 0
    val codewords = detectionResultColumns[0]!!.getCodewords()
    for (codewordsRow in codewords.indices) {
      if (codewords[codewordsRow] == null) {
        continue
      }
      val rowIndicatorRowNumber = codewords[codewordsRow]!!.getRowNumber()
      var invalidRowCounts = 0
      var barcodeColumn = 1
      while (barcodeColumn < barcodeColumnCount + 1 && invalidRowCounts < ADJUST_ROW_NUMBER_SKIP) {
        val codeword = detectionResultColumns[barcodeColumn]!!.getCodewords()[codewordsRow]
        if (codeword != null) {
          invalidRowCounts = adjustRowNumberIfValid(rowIndicatorRowNumber, invalidRowCounts, codeword)
          if (!codeword.hasValidRowNumber()) {
            unadjustedCount++
          }
        }
        barcodeColumn++
      }
    }
    return unadjustedCount
  }

  private fun adjustRowNumbers(barcodeColumn: Int, codewordsRow: Int, codewords: Array<Codeword?>) {
    val codeword = codewords[codewordsRow]!!
    val previousColumnCodewords = detectionResultColumns[barcodeColumn - 1]!!.getCodewords()
    var nextColumnCodewords = previousColumnCodewords
    if (detectionResultColumns[barcodeColumn + 1] != null) {
      nextColumnCodewords = detectionResultColumns[barcodeColumn + 1]!!.getCodewords()
    }

    val otherCodewords = arrayOfNulls<Codeword>(14)

    otherCodewords[2] = previousColumnCodewords[codewordsRow]
    otherCodewords[3] = nextColumnCodewords[codewordsRow]

    if (codewordsRow > 0) {
      otherCodewords[0] = codewords[codewordsRow - 1]
      otherCodewords[4] = previousColumnCodewords[codewordsRow - 1]
      otherCodewords[5] = nextColumnCodewords[codewordsRow - 1]
    }
    if (codewordsRow > 1) {
      otherCodewords[8] = codewords[codewordsRow - 2]
      otherCodewords[10] = previousColumnCodewords[codewordsRow - 2]
      otherCodewords[11] = nextColumnCodewords[codewordsRow - 2]
    }
    if (codewordsRow < codewords.size - 1) {
      otherCodewords[1] = codewords[codewordsRow + 1]
      otherCodewords[6] = previousColumnCodewords[codewordsRow + 1]
      otherCodewords[7] = nextColumnCodewords[codewordsRow + 1]
    }
    if (codewordsRow < codewords.size - 2) {
      otherCodewords[9] = codewords[codewordsRow + 2]
      otherCodewords[12] = previousColumnCodewords[codewordsRow + 2]
      otherCodewords[13] = nextColumnCodewords[codewordsRow + 2]
    }
    for (otherCodeword in otherCodewords) {
      if (adjustRowNumber(codeword, otherCodeword)) {
        return
      }
    }
  }

  fun getBarcodeColumnCount(): Int {
    return barcodeColumnCount
  }

  fun getBarcodeRowCount(): Int {
    return barcodeMetadata.getRowCount()
  }

  fun getBarcodeECLevel(): Int {
    return barcodeMetadata.getErrorCorrectionLevel()
  }

  fun setBoundingBox(boundingBox: BoundingBox?) {
    this.boundingBox = boundingBox
  }

  fun getBoundingBox(): BoundingBox? {
    return boundingBox
  }

  fun setDetectionResultColumn(barcodeColumn: Int, detectionResultColumn: DetectionResultColumn?) {
    detectionResultColumns[barcodeColumn] = detectionResultColumn
  }

  fun getDetectionResultColumn(barcodeColumn: Int): DetectionResultColumn? {
    return detectionResultColumns[barcodeColumn]
  }

  override fun toString(): String {
    var rowIndicatorColumn = detectionResultColumns[0]
    if (rowIndicatorColumn == null) {
      rowIndicatorColumn = detectionResultColumns[barcodeColumnCount + 1]
    }
    val builder = StringBuilder()
    for (codewordsRow in 0 until rowIndicatorColumn!!.getCodewords().size) {
      builder.append("CW ").append(format3(codewordsRow)).append(':')
      for (barcodeColumn in 0 until barcodeColumnCount + 2) {
        if (detectionResultColumns[barcodeColumn] == null) {
          builder.append("    |   ")
          continue
        }
        val codeword = detectionResultColumns[barcodeColumn]!!.getCodewords()[codewordsRow]
        if (codeword == null) {
          builder.append("    |   ")
          continue
        }
        builder.append(' ').append(format3(codeword.getRowNumber())).append('|')
          .append(format3(codeword.getValue()))
      }
      builder.append('\n')
    }
    return builder.toString()
  }

  companion object {
    private const val ADJUST_ROW_NUMBER_SKIP = 2

    private fun adjustRowNumberIfValid(rowIndicatorRowNumber: Int, invalidRowCounts: Int, codeword: Codeword?): Int {
      var invalidRowCountsLocal = invalidRowCounts
      if (codeword == null) {
        return invalidRowCountsLocal
      }
      if (!codeword.hasValidRowNumber()) {
        if (codeword.isValidRowNumber(rowIndicatorRowNumber)) {
          codeword.setRowNumber(rowIndicatorRowNumber)
          invalidRowCountsLocal = 0
        } else {
          ++invalidRowCountsLocal
        }
      }
      return invalidRowCountsLocal
    }

    /**
     * @return true, if row number was adjusted, false otherwise
     */
    private fun adjustRowNumber(codeword: Codeword, otherCodeword: Codeword?): Boolean {
      if (otherCodeword == null) {
        return false
      }
      if (otherCodeword.hasValidRowNumber() && otherCodeword.getBucket() == codeword.getBucket()) {
        codeword.setRowNumber(otherCodeword.getRowNumber())
        return true
      }
      return false
    }

    private fun format3(value: Int): String {
      val s = value.toString()
      return if (s.length >= 3) s else " ".repeat(3 - s.length) + s
    }
  }

}
