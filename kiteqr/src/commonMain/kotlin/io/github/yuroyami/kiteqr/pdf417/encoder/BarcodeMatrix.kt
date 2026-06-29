/*
 * Copyright 2011 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../BarcodeMatrix.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.encoder

/**
 * Holds all of the information for a barcode in a format where it can be easily accessible
 *
 * @author Jacob Haynes
 */
class BarcodeMatrix
/**
 * @param height the height of the matrix (Rows)
 * @param width  the width of the matrix (Cols)
 */
internal constructor(height: Int, width: Int) {

  private val matrix: Array<BarcodeRow>
  private var currentRow: Int
  private val height: Int
  private val width: Int

  init {
    matrix = Array(height) { BarcodeRow((width + 4) * 17 + 1) }
    this.width = width * 17
    this.height = height
    this.currentRow = -1
  }

  internal fun set(x: Int, y: Int, value: Byte) {
    matrix[y].set(x, value)
  }

  internal fun startRow() {
    ++currentRow
  }

  internal fun getCurrentRow(): BarcodeRow {
    return matrix[currentRow]
  }

  fun getMatrix(): Array<ByteArray> {
    return getScaledMatrix(1, 1)
  }

  fun getScaledMatrix(xScale: Int, yScale: Int): Array<ByteArray> {
    val matrixOut = arrayOfNulls<ByteArray>(height * yScale)
    val yMax = height * yScale
    for (i in 0 until yMax) {
      matrixOut[yMax - i - 1] = matrix[i / yScale].getScaledRow(xScale)
    }
    @Suppress("UNCHECKED_CAST")
    return matrixOut as Array<ByteArray>
  }
}
