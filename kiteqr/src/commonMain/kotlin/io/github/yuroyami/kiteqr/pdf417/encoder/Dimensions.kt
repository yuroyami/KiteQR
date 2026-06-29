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
// Ported to Kotlin for KiteQR from ZXing core/.../Dimensions.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.encoder

/**
 * Data object to specify the minimum and maximum number of rows and columns for a PDF417 barcode.
 *
 * @author qwandor@google.com (Andrew Walbran)
 */
class Dimensions(
  private val minCols: Int,
  private val maxCols: Int,
  private val minRows: Int,
  private val maxRows: Int
) {

  fun getMinCols(): Int {
    return minCols
  }

  fun getMaxCols(): Int {
    return maxCols
  }

  fun getMinRows(): Int {
    return minRows
  }

  fun getMaxRows(): Int {
    return maxRows
  }

}
