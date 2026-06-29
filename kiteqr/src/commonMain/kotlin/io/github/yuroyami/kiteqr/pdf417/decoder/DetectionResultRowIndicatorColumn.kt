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
// Ported to Kotlin for KiteQR from ZXing core/.../DetectionResultRowIndicatorColumn.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.decoder

import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.pdf417.PDF417Common
import kotlin.math.max

/**
 * @author Guenther Grau
 */
internal class DetectionResultRowIndicatorColumn(
  boundingBox: BoundingBox,
  private val isLeft: Boolean,
) : DetectionResultColumn(boundingBox) {

  private fun setRowNumbers() {
    for (codeword in getCodewords()) {
      if (codeword != null) {
        codeword.setRowNumberAsRowIndicatorColumn()
      }
    }
  }

  // TODO implement properly
  // TODO maybe we should add missing codewords to store the correct row number to make
  // finding row numbers for other columns easier
  // use row height count to make detection of invalid row numbers more reliable
  fun adjustCompleteIndicatorColumnRowNumbers(barcodeMetadata: BarcodeMetadata) {
    val codewords = getCodewords()
    setRowNumbers()
    removeIncorrectCodewords(codewords, barcodeMetadata)
    val boundingBox = getBoundingBox()
    val top = if (isLeft) boundingBox.getTopLeft() else boundingBox.getTopRight()
    val bottom = if (isLeft) boundingBox.getBottomLeft() else boundingBox.getBottomRight()
    val firstRow = imageRowToCodewordIndex(top.getY().toInt())
    val lastRow = imageRowToCodewordIndex(bottom.getY().toInt())
    // We need to be careful using the average row height. Barcode could be skewed so that we have smaller and
    // taller rows
    //float averageRowHeight = (lastRow - firstRow) / (float) barcodeMetadata.getRowCount();
    var barcodeRow = -1
    var maxRowHeight = 1
    var currentRowHeight = 0
    for (codewordsRow in firstRow until lastRow) {
      if (codewords[codewordsRow] == null) {
        continue
      }
      val codeword = codewords[codewordsRow]!!

      val rowDifference = codeword.getRowNumber() - barcodeRow

      // TODO improve handling with case where first row indicator doesn't start with 0

      if (rowDifference == 0) {
        currentRowHeight++
      } else if (rowDifference == 1) {
        maxRowHeight = max(maxRowHeight, currentRowHeight)
        currentRowHeight = 1
        barcodeRow = codeword.getRowNumber()
      } else if (rowDifference < 0 ||
        codeword.getRowNumber() >= barcodeMetadata.getRowCount() ||
        rowDifference > codewordsRow
      ) {
        codewords[codewordsRow] = null
      } else {
        val checkedRows: Int
        checkedRows = if (maxRowHeight > 2) {
          (maxRowHeight - 2) * rowDifference
        } else {
          rowDifference
        }
        var closePreviousCodewordFound = checkedRows >= codewordsRow
        var i = 1
        while (i <= checkedRows && !closePreviousCodewordFound) {
          // there must be (height * rowDifference) number of codewords missing. For now we assume height = 1.
          // This should hopefully get rid of most problems already.
          closePreviousCodewordFound = codewords[codewordsRow - i] != null
          i++
        }
        if (closePreviousCodewordFound) {
          codewords[codewordsRow] = null
        } else {
          barcodeRow = codeword.getRowNumber()
          currentRowHeight = 1
        }
      }
    }
    //return (int) (averageRowHeight + 0.5);
  }

  fun getRowHeights(): IntArray? {
    val barcodeMetadata = getBarcodeMetadata() ?: return null
    adjustIncompleteIndicatorColumnRowNumbers(barcodeMetadata)
    val result = IntArray(barcodeMetadata.getRowCount())
    for (codeword in getCodewords()) {
      if (codeword != null) {
        val rowNumber = codeword.getRowNumber()
        if (rowNumber >= result.size) {
          // We have more rows than the barcode metadata allows for, ignore them.
          continue
        }
        result[rowNumber]++
      } // else throw exception?
    }
    return result
  }

  // TODO maybe we should add missing codewords to store the correct row number to make
  // finding row numbers for other columns easier
  // use row height count to make detection of invalid row numbers more reliable
  private fun adjustIncompleteIndicatorColumnRowNumbers(barcodeMetadata: BarcodeMetadata) {
    val boundingBox = getBoundingBox()
    val top = if (isLeft) boundingBox.getTopLeft() else boundingBox.getTopRight()
    val bottom = if (isLeft) boundingBox.getBottomLeft() else boundingBox.getBottomRight()
    val firstRow = imageRowToCodewordIndex(top.getY().toInt())
    val lastRow = imageRowToCodewordIndex(bottom.getY().toInt())
    //float averageRowHeight = (lastRow - firstRow) / (float) barcodeMetadata.getRowCount();
    val codewords = getCodewords()
    var barcodeRow = -1
    var maxRowHeight = 1
    var currentRowHeight = 0
    for (codewordsRow in firstRow until lastRow) {
      if (codewords[codewordsRow] == null) {
        continue
      }
      val codeword = codewords[codewordsRow]!!

      codeword.setRowNumberAsRowIndicatorColumn()

      val rowDifference = codeword.getRowNumber() - barcodeRow

      // TODO improve handling with case where first row indicator doesn't start with 0

      if (rowDifference == 0) {
        currentRowHeight++
      } else if (rowDifference == 1) {
        maxRowHeight = max(maxRowHeight, currentRowHeight)
        currentRowHeight = 1
        barcodeRow = codeword.getRowNumber()
      } else if (codeword.getRowNumber() >= barcodeMetadata.getRowCount()) {
        codewords[codewordsRow] = null
      } else {
        barcodeRow = codeword.getRowNumber()
        currentRowHeight = 1
      }
    }
    //return (int) (averageRowHeight + 0.5);
  }

  fun getBarcodeMetadata(): BarcodeMetadata? {
    val codewords = getCodewords()
    val barcodeColumnCount = BarcodeValue()
    val barcodeRowCountUpperPart = BarcodeValue()
    val barcodeRowCountLowerPart = BarcodeValue()
    val barcodeECLevel = BarcodeValue()
    for (codeword in codewords) {
      if (codeword == null) {
        continue
      }
      codeword.setRowNumberAsRowIndicatorColumn()
      val rowIndicatorValue = codeword.getValue() % 30
      var codewordRowNumber = codeword.getRowNumber()
      if (!isLeft) {
        codewordRowNumber += 2
      }
      when (codewordRowNumber % 3) {
        0 ->
          barcodeRowCountUpperPart.setValue(rowIndicatorValue * 3 + 1)
        1 -> {
          barcodeECLevel.setValue(rowIndicatorValue / 3)
          barcodeRowCountLowerPart.setValue(rowIndicatorValue % 3)
        }
        2 ->
          barcodeColumnCount.setValue(rowIndicatorValue + 1)
      }
    }
    // Maybe we should check if we have ambiguous values?
    if ((barcodeColumnCount.getValue().size == 0) ||
      (barcodeRowCountUpperPart.getValue().size == 0) ||
      (barcodeRowCountLowerPart.getValue().size == 0) ||
      (barcodeECLevel.getValue().size == 0) ||
      barcodeColumnCount.getValue()[0] < 1 ||
      barcodeRowCountUpperPart.getValue()[0] + barcodeRowCountLowerPart.getValue()[0] <
      PDF417Common.MIN_ROWS_IN_BARCODE ||
      barcodeRowCountUpperPart.getValue()[0] + barcodeRowCountLowerPart.getValue()[0] >
      PDF417Common.MAX_ROWS_IN_BARCODE
    ) {
      return null
    }
    val barcodeMetadata = BarcodeMetadata(
      barcodeColumnCount.getValue()[0],
      barcodeRowCountUpperPart.getValue()[0], barcodeRowCountLowerPart.getValue()[0], barcodeECLevel.getValue()[0]
    )
    removeIncorrectCodewords(codewords, barcodeMetadata)
    return barcodeMetadata
  }

  private fun removeIncorrectCodewords(codewords: Array<Codeword?>, barcodeMetadata: BarcodeMetadata) {
    // Remove codewords which do not match the metadata
    // TODO Maybe we should keep the incorrect codewords for the start and end positions?
    for (codewordRow in codewords.indices) {
      val codeword = codewords[codewordRow]
      if (codewords[codewordRow] == null) {
        continue
      }
      val rowIndicatorValue = codeword!!.getValue() % 30
      var codewordRowNumber = codeword.getRowNumber()
      if (codewordRowNumber > barcodeMetadata.getRowCount()) {
        codewords[codewordRow] = null
        continue
      }
      if (!isLeft) {
        codewordRowNumber += 2
      }
      when (codewordRowNumber % 3) {
        0 ->
          if (rowIndicatorValue * 3 + 1 != barcodeMetadata.getRowCountUpperPart()) {
            codewords[codewordRow] = null
          }
        1 ->
          if (rowIndicatorValue / 3 != barcodeMetadata.getErrorCorrectionLevel() ||
            rowIndicatorValue % 3 != barcodeMetadata.getRowCountLowerPart()
          ) {
            codewords[codewordRow] = null
          }
        2 ->
          if (rowIndicatorValue + 1 != barcodeMetadata.getColumnCount()) {
            codewords[codewordRow] = null
          }
      }
    }
  }

  fun isLeft(): Boolean {
    return isLeft
  }

  override fun toString(): String {
    return "IsLeft: " + isLeft + '\n' + super.toString()
  }

}
