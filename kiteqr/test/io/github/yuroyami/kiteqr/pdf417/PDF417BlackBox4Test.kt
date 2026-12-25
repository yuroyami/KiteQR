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

package io.github.yuroyami.kiteqr.pdf417

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.TestFiles
import io.github.yuroyami.kiteqr.common.AbstractBlackBoxTest
import io.github.yuroyami.kiteqr.common.HybridBinarizer
import io.github.yuroyami.kiteqr.multi.MultipleBarcodeReader
import kotlin.test.*

/**
 * This class tests Macro PDF417 barcode specific functionality. It ensures that information, which is split into
 * several barcodes can be properly combined again to yield the original data content.
 *
 * @author Guenther Grau
 */
class PDF417BlackBox4Test : AbstractBlackBoxTest(
    "src/test/resources/blackbox/pdf417-4", null, BarcodeFormat.PDF_417) {

  private val reader: MultipleBarcodeReader = PDF417Reader()

  @Test
  override fun testBlackBox() {
    if (!TestFiles.available) {
      return
    }
    // The parts of one file are called <name>-<number>.png. All of them are needed, so every tier reads all four.
    val groups = TestFiles.listFiles(testBase).filter { it.endsWith(".png") }.groupBy { it.substringBefore('-') }
    assertEquals(3, groups.size)
    for ((fileBaseName, imageFiles) in groups) {
      val results = imageFiles.flatMap { imageFile ->
        val image = TestFiles.readImage("$testBase/$imageFile")
        reader.decodeMultiple(BinaryBitmap(HybridBinarizer(luminanceSource(image))), emptyMap<DecodeHintType, Any>()).toList()
      }.sortedBy { getMeta(it).getSegmentIndex() }
      assertEquals(1, results.map { getMeta(it).getFileId() }.toSet().size, "FileId")
      assertEquals(readExpectedText(fileBaseName), results.joinToString("") { it.getText()!! }, "ExpectedText")
    }
  }

  private fun getMeta(result: Result): PDF417ResultMetadata =
      result.getResultMetadata()!!.getValue(ResultMetadataType.PDF417_EXTRA_METADATA) as PDF417ResultMetadata

}
