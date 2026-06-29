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
// Ported to Kotlin for KiteQR from ZXing core/.../PDF417ScanningDecoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.decoder

import io.github.yuroyami.kiteqr.ChecksumException
import io.github.yuroyami.kiteqr.FormatException
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.DecoderResult
import io.github.yuroyami.kiteqr.common.detector.MathUtils
import io.github.yuroyami.kiteqr.pdf417.PDF417Common
import io.github.yuroyami.kiteqr.pdf417.decoder.ec.ErrorCorrection
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * @author Guenther Grau
 */
object PDF417ScanningDecoder {

  private const val CODEWORD_SKEW_SIZE = 2

  private const val MAX_ERRORS = 3
  private const val MAX_EC_CODEWORDS = 512
  private val errorCorrection = ErrorCorrection()

  // TODO don't pass in minCodewordWidth and maxCodewordWidth, pass in barcode columns for start and stop pattern
  // columns. That way width can be deducted from the pattern column.
  // This approach also allows to detect more details about the barcode, e.g. if a bar type (white or black) is wider
  // than it should be. This can happen if the scanner used a bad blackpoint.
  fun decode(
    image: BitMatrix,
    imageTopLeft: ResultPoint?,
    imageBottomLeft: ResultPoint?,
    imageTopRight: ResultPoint?,
    imageBottomRight: ResultPoint?,
    minCodewordWidth: Int,
    maxCodewordWidth: Int,
  ): DecoderResult {
    var boundingBox = BoundingBox(image, imageTopLeft, imageBottomLeft, imageTopRight, imageBottomRight)
    var minCodewordWidthLocal = minCodewordWidth
    var maxCodewordWidthLocal = maxCodewordWidth
    var leftRowIndicatorColumn: DetectionResultRowIndicatorColumn? = null
    var rightRowIndicatorColumn: DetectionResultRowIndicatorColumn? = null
    var detectionResult: DetectionResult?
    var firstPass = true
    while (true) {
      if (imageTopLeft != null) {
        leftRowIndicatorColumn = getRowIndicatorColumn(
          image, boundingBox, imageTopLeft, true, minCodewordWidthLocal,
          maxCodewordWidthLocal
        )
      }
      if (imageTopRight != null) {
        rightRowIndicatorColumn = getRowIndicatorColumn(
          image, boundingBox, imageTopRight, false, minCodewordWidthLocal,
          maxCodewordWidthLocal
        )
      }
      detectionResult = merge(leftRowIndicatorColumn, rightRowIndicatorColumn)
      if (detectionResult == null) {
        throw NotFoundException.getNotFoundInstance()
      }
      val resultBox = detectionResult.getBoundingBox()
      if (firstPass && resultBox != null &&
        (resultBox.getMinY() < boundingBox.getMinY() || resultBox.getMaxY() > boundingBox.getMaxY())
      ) {
        boundingBox = resultBox
      } else {
        break
      }
      firstPass = false
    }
    detectionResult!!.setBoundingBox(boundingBox)
    val maxBarcodeColumn = detectionResult.getBarcodeColumnCount() + 1
    detectionResult.setDetectionResultColumn(0, leftRowIndicatorColumn)
    detectionResult.setDetectionResultColumn(maxBarcodeColumn, rightRowIndicatorColumn)

    val leftToRight = leftRowIndicatorColumn != null
    for (barcodeColumnCount in 1..maxBarcodeColumn) {
      val barcodeColumn = if (leftToRight) barcodeColumnCount else maxBarcodeColumn - barcodeColumnCount
      if (detectionResult.getDetectionResultColumn(barcodeColumn) != null) {
        // This will be the case for the opposite row indicator column, which doesn't need to be decoded again.
        continue
      }
      val detectionResultColumn: DetectionResultColumn
      if (barcodeColumn == 0 || barcodeColumn == maxBarcodeColumn) {
        detectionResultColumn = DetectionResultRowIndicatorColumn(boundingBox, barcodeColumn == 0)
      } else {
        detectionResultColumn = DetectionResultColumn(boundingBox)
      }
      detectionResult.setDetectionResultColumn(barcodeColumn, detectionResultColumn)
      var startColumn = -1
      var previousStartColumn = startColumn
      // TODO start at a row for which we know the start position, then detect upwards and downwards from there.
      for (imageRow in boundingBox.getMinY()..boundingBox.getMaxY()) {
        startColumn = getStartColumn(detectionResult, barcodeColumn, imageRow, leftToRight)
        if (startColumn < 0 || startColumn > boundingBox.getMaxX()) {
          if (previousStartColumn == -1) {
            continue
          }
          startColumn = previousStartColumn
        }
        val codeword = detectCodeword(
          image, boundingBox.getMinX(), boundingBox.getMaxX(), leftToRight,
          startColumn, imageRow, minCodewordWidthLocal, maxCodewordWidthLocal
        )
        if (codeword != null) {
          detectionResultColumn.setCodeword(imageRow, codeword)
          previousStartColumn = startColumn
          minCodewordWidthLocal = min(minCodewordWidthLocal, codeword.getWidth())
          maxCodewordWidthLocal = max(maxCodewordWidthLocal, codeword.getWidth())
        }
      }
    }
    return createDecoderResult(detectionResult)
  }

  private fun merge(
    leftRowIndicatorColumn: DetectionResultRowIndicatorColumn?,
    rightRowIndicatorColumn: DetectionResultRowIndicatorColumn?,
  ): DetectionResult? {
    if (leftRowIndicatorColumn == null && rightRowIndicatorColumn == null) {
      return null
    }
    val barcodeMetadata = getBarcodeMetadata(leftRowIndicatorColumn, rightRowIndicatorColumn) ?: return null
    val boundingBox = BoundingBox.merge(
      adjustBoundingBox(leftRowIndicatorColumn),
      adjustBoundingBox(rightRowIndicatorColumn)
    )
    return DetectionResult(barcodeMetadata, boundingBox)
  }

  private fun adjustBoundingBox(rowIndicatorColumn: DetectionResultRowIndicatorColumn?): BoundingBox? {
    if (rowIndicatorColumn == null) {
      return null
    }
    val rowHeights = rowIndicatorColumn.getRowHeights() ?: return null
    val maxRowHeight = getMax(rowHeights)
    var missingStartRows = 0
    for (rowHeight in rowHeights) {
      missingStartRows += maxRowHeight - rowHeight
      if (rowHeight > 0) {
        break
      }
    }
    val codewords = rowIndicatorColumn.getCodewords()
    var row = 0
    while (missingStartRows > 0 && codewords[row] == null) {
      missingStartRows--
      row++
    }
    var missingEndRows = 0
    for (r in rowHeights.size - 1 downTo 0) {
      missingEndRows += maxRowHeight - rowHeights[r]
      if (rowHeights[r] > 0) {
        break
      }
    }
    var endRow = codewords.size - 1
    while (missingEndRows > 0 && codewords[endRow] == null) {
      missingEndRows--
      endRow--
    }
    return rowIndicatorColumn.getBoundingBox().addMissingRows(
      missingStartRows, missingEndRows,
      rowIndicatorColumn.isLeft()
    )
  }

  private fun getMax(values: IntArray): Int {
    var maxValue = -1
    for (value in values) {
      maxValue = max(maxValue, value)
    }
    return maxValue
  }

  private fun getBarcodeMetadata(
    leftRowIndicatorColumn: DetectionResultRowIndicatorColumn?,
    rightRowIndicatorColumn: DetectionResultRowIndicatorColumn?,
  ): BarcodeMetadata? {
    val leftBarcodeMetadata: BarcodeMetadata? =
      if (leftRowIndicatorColumn == null) null else leftRowIndicatorColumn.getBarcodeMetadata()
    if (leftBarcodeMetadata == null) {
      return rightRowIndicatorColumn?.getBarcodeMetadata()
    }
    val rightBarcodeMetadata: BarcodeMetadata? =
      if (rightRowIndicatorColumn == null) null else rightRowIndicatorColumn.getBarcodeMetadata()
    if (rightBarcodeMetadata == null) {
      return leftBarcodeMetadata
    }

    if (leftBarcodeMetadata.getColumnCount() != rightBarcodeMetadata.getColumnCount() &&
      leftBarcodeMetadata.getErrorCorrectionLevel() != rightBarcodeMetadata.getErrorCorrectionLevel() &&
      leftBarcodeMetadata.getRowCount() != rightBarcodeMetadata.getRowCount()
    ) {
      return null
    }
    return leftBarcodeMetadata
  }

  private fun getRowIndicatorColumn(
    image: BitMatrix,
    boundingBox: BoundingBox,
    startPoint: ResultPoint,
    leftToRight: Boolean,
    minCodewordWidth: Int,
    maxCodewordWidth: Int,
  ): DetectionResultRowIndicatorColumn {
    val rowIndicatorColumn = DetectionResultRowIndicatorColumn(boundingBox, leftToRight)
    for (i in 0 until 2) {
      val increment = if (i == 0) 1 else -1
      var startColumn = startPoint.getX().toInt()
      var imageRow = startPoint.getY().toInt()
      while (imageRow <= boundingBox.getMaxY() && imageRow >= boundingBox.getMinY()) {
        val codeword = detectCodeword(
          image, 0, image.getWidth(), leftToRight, startColumn, imageRow,
          minCodewordWidth, maxCodewordWidth
        )
        if (codeword != null) {
          rowIndicatorColumn.setCodeword(imageRow, codeword)
          startColumn = if (leftToRight) {
            codeword.getStartX()
          } else {
            codeword.getEndX()
          }
        }
        imageRow += increment
      }
    }
    return rowIndicatorColumn
  }

  private fun adjustCodewordCount(detectionResult: DetectionResult, barcodeMatrix: Array<Array<BarcodeValue>>) {
    val barcodeMatrix01 = barcodeMatrix[0][1]
    val numberOfCodewords = barcodeMatrix01.getValue()
    val calculatedNumberOfCodewords = detectionResult.getBarcodeColumnCount() *
      detectionResult.getBarcodeRowCount() -
      getNumberOfECCodeWords(detectionResult.getBarcodeECLevel())
    if (numberOfCodewords.size == 0) {
      if (calculatedNumberOfCodewords < 1 || calculatedNumberOfCodewords > PDF417Common.MAX_CODEWORDS_IN_BARCODE) {
        throw NotFoundException.getNotFoundInstance()
      }
      barcodeMatrix01.setValue(calculatedNumberOfCodewords)
    } else if (numberOfCodewords[0] != calculatedNumberOfCodewords &&
      calculatedNumberOfCodewords >= 1 &&
      calculatedNumberOfCodewords <= PDF417Common.MAX_CODEWORDS_IN_BARCODE
    ) {
      // The calculated one is more reliable as it is derived from the row indicator columns
      barcodeMatrix01.setValue(calculatedNumberOfCodewords)
    }
  }

  private fun createDecoderResult(detectionResult: DetectionResult): DecoderResult {
    val barcodeMatrix = createBarcodeMatrix(detectionResult)
    adjustCodewordCount(detectionResult, barcodeMatrix)
    val erasures: MutableCollection<Int> = ArrayList()
    val codewords = IntArray(detectionResult.getBarcodeRowCount() * detectionResult.getBarcodeColumnCount())
    val ambiguousIndexValuesList: MutableList<IntArray> = ArrayList()
    val ambiguousIndexesList: MutableCollection<Int> = ArrayList()
    for (row in 0 until detectionResult.getBarcodeRowCount()) {
      for (column in 0 until detectionResult.getBarcodeColumnCount()) {
        val values = barcodeMatrix[row][column + 1].getValue()
        val codewordIndex = row * detectionResult.getBarcodeColumnCount() + column
        if (values.size == 0) {
          erasures.add(codewordIndex)
        } else if (values.size == 1) {
          codewords[codewordIndex] = values[0]
        } else {
          ambiguousIndexesList.add(codewordIndex)
          ambiguousIndexValuesList.add(values)
        }
      }
    }
    val ambiguousIndexValues = arrayOfNulls<IntArray>(ambiguousIndexValuesList.size)
    for (i in ambiguousIndexValues.indices) {
      ambiguousIndexValues[i] = ambiguousIndexValuesList[i]
    }
    @Suppress("UNCHECKED_CAST")
    return createDecoderResultFromAmbiguousValues(
      detectionResult.getBarcodeECLevel(), codewords,
      PDF417Common.toIntArray(erasures), PDF417Common.toIntArray(ambiguousIndexesList),
      ambiguousIndexValues as Array<IntArray>
    )
  }

  /**
   * This method deals with the fact, that the decoding process doesn't always yield a single most likely value. The
   * current error correction implementation doesn't deal with erasures very well, so it's better to provide a value
   * for these ambiguous codewords instead of treating it as an erasure. The problem is that we don't know which of
   * the ambiguous values to choose. We try decode using the first value, and if that fails, we use another of the
   * ambiguous values and try to decode again. This usually only happens on very hard to read and decode barcodes,
   * so decoding the normal barcodes is not affected by this.
   *
   * @param erasureArray contains the indexes of erasures
   * @param ambiguousIndexes array with the indexes that have more than one most likely value
   * @param ambiguousIndexValues two dimensional array that contains the ambiguous values. The first dimension must
   * be the same length as the ambiguousIndexes array
   */
  private fun createDecoderResultFromAmbiguousValues(
    ecLevel: Int,
    codewords: IntArray,
    erasureArray: IntArray,
    ambiguousIndexes: IntArray,
    ambiguousIndexValues: Array<IntArray>,
  ): DecoderResult {
    val ambiguousIndexCount = IntArray(ambiguousIndexes.size)

    var tries = 100
    while (tries-- > 0) {
      for (i in ambiguousIndexCount.indices) {
        codewords[ambiguousIndexes[i]] = ambiguousIndexValues[i][ambiguousIndexCount[i]]
      }
      try {
        return decodeCodewords(codewords, ecLevel, erasureArray)
      } catch (ignored: ChecksumException) {
        //
      }
      if (ambiguousIndexCount.size == 0) {
        throw ChecksumException.getChecksumInstance()
      }
      for (i in ambiguousIndexCount.indices) {
        if (ambiguousIndexCount[i] < ambiguousIndexValues[i].size - 1) {
          ambiguousIndexCount[i]++
          break
        } else {
          ambiguousIndexCount[i] = 0
          if (i == ambiguousIndexCount.size - 1) {
            throw ChecksumException.getChecksumInstance()
          }
        }
      }
    }
    throw ChecksumException.getChecksumInstance()
  }

  private fun createBarcodeMatrix(detectionResult: DetectionResult): Array<Array<BarcodeValue>> {
    val barcodeMatrix =
      Array(detectionResult.getBarcodeRowCount()) {
        Array(detectionResult.getBarcodeColumnCount() + 2) { BarcodeValue() }
      }

    var column = 0
    for (detectionResultColumn in detectionResult.getDetectionResultColumns()) {
      if (detectionResultColumn != null) {
        for (codeword in detectionResultColumn.getCodewords()) {
          if (codeword != null) {
            val rowNumber = codeword.getRowNumber()
            if (rowNumber >= 0) {
              if (rowNumber >= barcodeMatrix.size) {
                // We have more rows than the barcode metadata allows for, ignore them.
                continue
              }
              barcodeMatrix[rowNumber][column].setValue(codeword.getValue())
            }
          }
        }
      }
      column++
    }
    return barcodeMatrix
  }

  private fun isValidBarcodeColumn(detectionResult: DetectionResult, barcodeColumn: Int): Boolean {
    return barcodeColumn >= 0 && barcodeColumn <= detectionResult.getBarcodeColumnCount() + 1
  }

  private fun getStartColumn(
    detectionResult: DetectionResult,
    barcodeColumn: Int,
    imageRow: Int,
    leftToRight: Boolean,
  ): Int {
    var barcodeColumnLocal = barcodeColumn
    val offset = if (leftToRight) 1 else -1
    var codeword: Codeword? = null
    if (isValidBarcodeColumn(detectionResult, barcodeColumnLocal - offset)) {
      codeword = detectionResult.getDetectionResultColumn(barcodeColumnLocal - offset)!!.getCodeword(imageRow)
    }
    if (codeword != null) {
      return if (leftToRight) codeword.getEndX() else codeword.getStartX()
    }
    codeword = detectionResult.getDetectionResultColumn(barcodeColumnLocal)!!.getCodewordNearby(imageRow)
    if (codeword != null) {
      return if (leftToRight) codeword.getStartX() else codeword.getEndX()
    }
    if (isValidBarcodeColumn(detectionResult, barcodeColumnLocal - offset)) {
      codeword = detectionResult.getDetectionResultColumn(barcodeColumnLocal - offset)!!.getCodewordNearby(imageRow)
    }
    if (codeword != null) {
      return if (leftToRight) codeword.getEndX() else codeword.getStartX()
    }
    var skippedColumns = 0

    while (isValidBarcodeColumn(detectionResult, barcodeColumnLocal - offset)) {
      barcodeColumnLocal -= offset
      for (previousRowCodeword in detectionResult.getDetectionResultColumn(barcodeColumnLocal)!!.getCodewords()) {
        if (previousRowCodeword != null) {
          return (if (leftToRight) previousRowCodeword.getEndX() else previousRowCodeword.getStartX()) +
            offset *
            skippedColumns *
            (previousRowCodeword.getEndX() - previousRowCodeword.getStartX())
        }
      }
      skippedColumns++
    }
    return if (leftToRight) detectionResult.getBoundingBox()!!.getMinX() else detectionResult.getBoundingBox()!!.getMaxX()
  }

  private fun detectCodeword(
    image: BitMatrix,
    minColumn: Int,
    maxColumn: Int,
    leftToRight: Boolean,
    startColumn: Int,
    imageRow: Int,
    minCodewordWidth: Int,
    maxCodewordWidth: Int,
  ): Codeword? {
    var startColumnLocal = adjustCodewordStartColumn(image, minColumn, maxColumn, leftToRight, startColumn, imageRow)
    // we usually know fairly exact now how long a codeword is. We should provide minimum and maximum expected length
    // and try to adjust the read pixels, e.g. remove single pixel errors or try to cut off exceeding pixels.
    // min and maxCodewordWidth should not be used as they are calculated for the whole barcode an can be inaccurate
    // for the current position
    val moduleBitCount = getModuleBitCount(image, minColumn, maxColumn, leftToRight, startColumnLocal, imageRow)
      ?: return null
    val endColumn: Int
    val codewordBitCount = MathUtils.sum(moduleBitCount)
    if (leftToRight) {
      endColumn = startColumnLocal + codewordBitCount
    } else {
      for (i in 0 until moduleBitCount.size / 2) {
        val tmpCount = moduleBitCount[i]
        moduleBitCount[i] = moduleBitCount[moduleBitCount.size - 1 - i]
        moduleBitCount[moduleBitCount.size - 1 - i] = tmpCount
      }
      endColumn = startColumnLocal
      startColumnLocal = endColumn - codewordBitCount
    }
    // TODO implement check for width and correction of black and white bars
    // use start (and maybe stop pattern) to determine if black bars are wider than white bars. If so, adjust.
    // should probably done only for codewords with a lot more than 17 bits.
    // The following fixes 10-1.png, which has wide black bars and small white bars
    //    for (int i = 0; i < moduleBitCount.length; i++) {
    //      if (i % 2 == 0) {
    //        moduleBitCount[i]--;
    //      } else {
    //        moduleBitCount[i]++;
    //      }
    //    }

    // We could also use the width of surrounding codewords for more accurate results, but this seems
    // sufficient for now
    if (!checkCodewordSkew(codewordBitCount, minCodewordWidth, maxCodewordWidth)) {
      // We could try to use the startX and endX position of the codeword in the same column in the previous row,
      // create the bit count from it and normalize it to 8. This would help with single pixel errors.
      return null
    }

    val decodedValue = PDF417CodewordDecoder.getDecodedValue(moduleBitCount)
    val codeword = PDF417Common.getCodeword(decodedValue)
    if (codeword == -1) {
      return null
    }
    return Codeword(startColumnLocal, endColumn, getCodewordBucketNumber(decodedValue), codeword)
  }

  private fun getModuleBitCount(
    image: BitMatrix,
    minColumn: Int,
    maxColumn: Int,
    leftToRight: Boolean,
    startColumn: Int,
    imageRow: Int,
  ): IntArray? {
    var imageColumn = startColumn
    val moduleBitCount = IntArray(8)
    var moduleNumber = 0
    val increment = if (leftToRight) 1 else -1
    var previousPixelValue = leftToRight
    while ((if (leftToRight) imageColumn < maxColumn else imageColumn >= minColumn) &&
      moduleNumber < moduleBitCount.size
    ) {
      if (image.get(imageColumn, imageRow) == previousPixelValue) {
        moduleBitCount[moduleNumber]++
        imageColumn += increment
      } else {
        moduleNumber++
        previousPixelValue = !previousPixelValue
      }
    }
    if (moduleNumber == moduleBitCount.size ||
      ((imageColumn == (if (leftToRight) maxColumn else minColumn)) &&
        moduleNumber == moduleBitCount.size - 1)
    ) {
      return moduleBitCount
    }
    return null
  }

  private fun getNumberOfECCodeWords(barcodeECLevel: Int): Int {
    return 2 shl barcodeECLevel
  }

  private fun adjustCodewordStartColumn(
    image: BitMatrix,
    minColumn: Int,
    maxColumn: Int,
    leftToRight: Boolean,
    codewordStartColumn: Int,
    imageRow: Int,
  ): Int {
    var correctedStartColumn = codewordStartColumn
    var increment = if (leftToRight) -1 else 1
    var leftToRightLocal = leftToRight
    // there should be no black pixels before the start column. If there are, then we need to start earlier.
    for (i in 0 until 2) {
      while ((if (leftToRightLocal) correctedStartColumn >= minColumn else correctedStartColumn < maxColumn) &&
        leftToRightLocal == image.get(correctedStartColumn, imageRow)
      ) {
        if (abs(codewordStartColumn - correctedStartColumn) > CODEWORD_SKEW_SIZE) {
          return codewordStartColumn
        }
        correctedStartColumn += increment
      }
      increment = -increment
      leftToRightLocal = !leftToRightLocal
    }
    return correctedStartColumn
  }

  private fun checkCodewordSkew(codewordSize: Int, minCodewordWidth: Int, maxCodewordWidth: Int): Boolean {
    return minCodewordWidth - CODEWORD_SKEW_SIZE <= codewordSize &&
      codewordSize <= maxCodewordWidth + CODEWORD_SKEW_SIZE
  }

  private fun decodeCodewords(codewords: IntArray, ecLevel: Int, erasures: IntArray): DecoderResult {
    if (codewords.size == 0) {
      throw FormatException.getFormatInstance()
    }

    val numECCodewords = 1 shl (ecLevel + 1)
    val correctedErrorsCount = correctErrors(codewords, erasures, numECCodewords)
    verifyCodewordCount(codewords, numECCodewords)

    // Decode the codewords
    val decoderResult = DecodedBitStreamParser.decode(codewords, ecLevel.toString())
    decoderResult.setErrorsCorrected(correctedErrorsCount)
    decoderResult.setErasures(erasures.size)
    return decoderResult
  }

  /**
   * <p>Given data and error-correction codewords received, possibly corrupted by errors, attempts to
   * correct the errors in-place.</p>
   *
   * @param codewords   data and error correction codewords
   * @param erasures positions of any known erasures
   * @param numECCodewords number of error correction codewords that are available in codewords
   * @throws ChecksumException if error correction fails
   */
  private fun correctErrors(codewords: IntArray, erasures: IntArray?, numECCodewords: Int): Int {
    if (erasures != null &&
      erasures.size > numECCodewords / 2 + MAX_ERRORS ||
      numECCodewords < 0 ||
      numECCodewords > MAX_EC_CODEWORDS
    ) {
      // Too many errors or EC Codewords is corrupted
      throw ChecksumException.getChecksumInstance()
    }
    return errorCorrection.decode(codewords, numECCodewords, erasures)
  }

  /**
   * Verify that all is OK with the codeword array.
   */
  private fun verifyCodewordCount(codewords: IntArray, numECCodewords: Int) {
    if (codewords.size < 4) {
      // Codeword array size should be at least 4 allowing for
      // Count CW, At least one Data CW, Error Correction CW, Error Correction CW
      throw FormatException.getFormatInstance()
    }
    // The first codeword, the Symbol Length Descriptor, shall always encode the total number of data
    // codewords in the symbol, including the Symbol Length Descriptor itself, data codewords and pad
    // codewords, but excluding the number of error correction codewords.
    val numberOfCodewords = codewords[0]
    if (numberOfCodewords > codewords.size) {
      throw FormatException.getFormatInstance()
    }
    if (numberOfCodewords == 0) {
      // Reset to the length of the array - 8 (Allow for at least level 3 Error Correction (8 Error Codewords)
      if (numECCodewords < codewords.size) {
        codewords[0] = codewords.size - numECCodewords
      } else {
        throw FormatException.getFormatInstance()
      }
    }
  }

  private fun getBitCountForCodeword(codeword: Int): IntArray {
    var codewordLocal = codeword
    val result = IntArray(8)
    var previousValue = 0
    var i = result.size - 1
    while (true) {
      if ((codewordLocal and 0x1) != previousValue) {
        previousValue = codewordLocal and 0x1
        i--
        if (i < 0) {
          break
        }
      }
      result[i]++
      codewordLocal = codewordLocal shr 1
    }
    return result
  }

  private fun getCodewordBucketNumber(codeword: Int): Int {
    return getCodewordBucketNumber(getBitCountForCodeword(codeword))
  }

  private fun getCodewordBucketNumber(moduleBitCount: IntArray): Int {
    return (moduleBitCount[0] - moduleBitCount[2] + moduleBitCount[4] - moduleBitCount[6] + 9) % 9
  }

  fun toString(barcodeMatrix: Array<Array<BarcodeValue>>): String {
    val builder = StringBuilder()
    for (row in barcodeMatrix.indices) {
      builder.append("Row ").append(format2(row)).append(": ")
      for (column in barcodeMatrix[row].indices) {
        val barcodeValue = barcodeMatrix[row][column]
        if (barcodeValue.getValue().size == 0) {
          builder.append("        ")
        } else {
          builder.append(format4(barcodeValue.getValue()[0]))
            .append('(').append(format2(barcodeValue.getConfidence(barcodeValue.getValue()[0]) ?: 0)).append(')')
        }
      }
      builder.append('\n')
    }
    return builder.toString()
  }

  private fun format2(value: Int): String {
    val s = value.toString()
    return if (s.length >= 2) s else " ".repeat(2 - s.length) + s
  }

  private fun format4(value: Int): String {
    val s = value.toString()
    return if (s.length >= 4) s else " ".repeat(4 - s.length) + s
  }
}
