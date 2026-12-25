/*
 * Copyright 2008 ZXing authors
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

package io.github.yuroyami.kiteqr.datamatrix

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.EncodeHintType
import io.github.yuroyami.kiteqr.datamatrix.encoder.SymbolShapeHint
import kotlin.test.*

/**
 * @author satorux@google.com (Satoru Takabayashi) - creator
 * @author dswitkin@google.com (Daniel Switkin) - ported and expanded from C++
 */
class DataMatrixWriterTest {

  @Test
  fun testDataMatrixImageWriter() {

    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.DATA_MATRIX_SHAPE, SymbolShapeHint.FORCE_SQUARE)

    val bigEnough = 64
    val writer = DataMatrixWriter()
    val matrix = writer.encode("Hello Google", BarcodeFormat.DATA_MATRIX, bigEnough, bigEnough, hints)
    assertNotNull(matrix)
    assertTrue(bigEnough >= matrix.getWidth())
    assertTrue(bigEnough >= matrix.getHeight())
  }

  @Test
  fun testDataMatrixWriter() {

    val hints = HashMap<EncodeHintType, Any>()
    hints.put(EncodeHintType.DATA_MATRIX_SHAPE, SymbolShapeHint.FORCE_SQUARE)

    val bigEnough = 14
    val writer = DataMatrixWriter()
    val matrix = writer.encode("Hello Me", BarcodeFormat.DATA_MATRIX, bigEnough, bigEnough, hints)
    assertNotNull(matrix)
    assertEquals(bigEnough, matrix.getWidth())
    assertEquals(bigEnough, matrix.getHeight())
  }

  @Test
  fun testDataMatrixTooSmall() {
    // The DataMatrix will not fit in this size, so the matrix should come back bigger
    val tooSmall = 8
    val writer = DataMatrixWriter()
    val matrix = writer.encode("http://www.google.com/", BarcodeFormat.DATA_MATRIX, tooSmall, tooSmall, null)
    assertNotNull(matrix)
    assertTrue(tooSmall < matrix.getWidth())
    assertTrue(tooSmall < matrix.getHeight())
  }

}
