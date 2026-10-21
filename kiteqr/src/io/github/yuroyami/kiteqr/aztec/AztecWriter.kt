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
// Ported to Kotlin for KiteQR from ZXing core/.../AztecWriter.java (Apache-2.0).

package io.github.yuroyami.kiteqr.aztec

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.EncodeHintType
import io.github.yuroyami.kiteqr.Writer
import io.github.yuroyami.kiteqr.aztec.encoder.AztecCode
import io.github.yuroyami.kiteqr.aztec.encoder.Encoder
import io.github.yuroyami.kiteqr.common.BitMatrix
import io.github.yuroyami.kiteqr.common.charset.KiteCharset
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import kotlin.math.max
import kotlin.math.min

/**
 * Renders an Aztec code as a [BitMatrix].
 */
class AztecWriter : Writer {

  override fun encode(contents: String, format: BarcodeFormat, width: Int, height: Int): BitMatrix {
    return encode(contents, format, width, height, null)
  }

  override fun encode(
    contents: String,
    format: BarcodeFormat,
    width: Int,
    height: Int,
    hints: Map<EncodeHintType, *>?
  ): BitMatrix {
    var charset: KiteCharset? = null // Do not add any ECI code by default
    var eccPercent = Encoder.DEFAULT_EC_PERCENT
    var layers = Encoder.DEFAULT_AZTEC_LAYERS
    if (hints != null) {
      if (hints.containsKey(EncodeHintType.CHARACTER_SET)) {
        charset = KiteCharsets.forName(hints[EncodeHintType.CHARACTER_SET].toString())
      }
      if (hints.containsKey(EncodeHintType.ERROR_CORRECTION)) {
        eccPercent = hints[EncodeHintType.ERROR_CORRECTION].toString().toInt()
      }
      if (hints.containsKey(EncodeHintType.AZTEC_LAYERS)) {
        layers = hints[EncodeHintType.AZTEC_LAYERS].toString().toInt()
      }
    }
    return encode(contents, format, width, height, charset, eccPercent, layers)
  }

  companion object {

    private fun encode(
      contents: String,
      format: BarcodeFormat,
      width: Int,
      height: Int,
      charset: KiteCharset?,
      eccPercent: Int,
      layers: Int
    ): BitMatrix {
      require(format == BarcodeFormat.AZTEC) { "Can only encode AZTEC, but got $format" }
      val aztec = Encoder.encode(contents, eccPercent, layers, charset)
      return renderResult(aztec, width, height)
    }

    private fun renderResult(code: AztecCode, width: Int, height: Int): BitMatrix {
      val input = code.getMatrix() ?: throw IllegalStateException()
      val inputWidth = input.getWidth()
      val inputHeight = input.getHeight()
      val outputWidth = max(width, inputWidth)
      val outputHeight = max(height, inputHeight)

      val multiple = min(outputWidth / inputWidth, outputHeight / inputHeight)
      val leftPadding = (outputWidth - (inputWidth * multiple)) / 2
      val topPadding = (outputHeight - (inputHeight * multiple)) / 2

      val output = BitMatrix(outputWidth, outputHeight)

      var inputY = 0
      var outputY = topPadding
      while (inputY < inputHeight) {
        // Write the contents of this row of the barcode
        var inputX = 0
        var outputX = leftPadding
        while (inputX < inputWidth) {
          if (input.get(inputX, inputY)) {
            output.setRegion(outputX, outputY, multiple, multiple)
          }
          inputX++
          outputX += multiple
        }
        inputY++
        outputY += multiple
      }
      return output
    }
  }
}
