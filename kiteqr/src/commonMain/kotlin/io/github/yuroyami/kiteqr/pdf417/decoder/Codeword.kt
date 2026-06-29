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
// Ported to Kotlin for KiteQR from ZXing core/.../Codeword.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.decoder

/**
 * @author Guenther Grau
 */
internal class Codeword(
  private val startX: Int,
  private val endX: Int,
  private val bucket: Int,
  private val value: Int,
) {

  private var rowNumber = BARCODE_ROW_UNKNOWN

  fun hasValidRowNumber(): Boolean {
    return isValidRowNumber(rowNumber)
  }

  fun isValidRowNumber(rowNumber: Int): Boolean {
    return rowNumber != BARCODE_ROW_UNKNOWN && bucket == (rowNumber % 3) * 3
  }

  fun setRowNumberAsRowIndicatorColumn() {
    rowNumber = (value / 30) * 3 + bucket / 3
  }

  fun getWidth(): Int {
    return endX - startX
  }

  fun getStartX(): Int {
    return startX
  }

  fun getEndX(): Int {
    return endX
  }

  fun getBucket(): Int {
    return bucket
  }

  fun getValue(): Int {
    return value
  }

  fun getRowNumber(): Int {
    return rowNumber
  }

  fun setRowNumber(rowNumber: Int) {
    this.rowNumber = rowNumber
  }

  override fun toString(): String {
    return "$rowNumber|$value"
  }

  companion object {
    private const val BARCODE_ROW_UNKNOWN = -1
  }

}
