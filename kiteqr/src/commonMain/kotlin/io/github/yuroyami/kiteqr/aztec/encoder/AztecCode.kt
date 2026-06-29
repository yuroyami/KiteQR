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
// Ported to Kotlin for KiteQR from ZXing core/.../AztecCode.java (Apache-2.0).

package io.github.yuroyami.kiteqr.aztec.encoder

import io.github.yuroyami.kiteqr.common.BitMatrix

/**
 * Aztec 2D code representation
 *
 * @author Rustam Abdullaev
 */
class AztecCode {

  private var compact: Boolean = false
  private var size: Int = 0
  private var layers: Int = 0
  private var codeWords: Int = 0
  private var matrix: BitMatrix? = null

  /**
   * @return `true` if compact instead of full mode
   */
  fun isCompact(): Boolean {
    return compact
  }

  fun setCompact(compact: Boolean) {
    this.compact = compact
  }

  /**
   * @return size in pixels (width and height)
   */
  fun getSize(): Int {
    return size
  }

  fun setSize(size: Int) {
    this.size = size
  }

  /**
   * @return number of levels
   */
  fun getLayers(): Int {
    return layers
  }

  fun setLayers(layers: Int) {
    this.layers = layers
  }

  /**
   * @return number of data codewords
   */
  fun getCodeWords(): Int {
    return codeWords
  }

  fun setCodeWords(codeWords: Int) {
    this.codeWords = codeWords
  }

  /**
   * @return the symbol image
   */
  fun getMatrix(): BitMatrix? {
    return matrix
  }

  fun setMatrix(matrix: BitMatrix) {
    this.matrix = matrix
  }

}
