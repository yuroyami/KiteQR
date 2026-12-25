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

package io.github.yuroyami.kiteqr.common

import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.MultiFormatReader
import io.github.yuroyami.kiteqr.ReaderException
import io.github.yuroyami.kiteqr.TestCorpus
import io.github.yuroyami.kiteqr.TestFiles
import io.github.yuroyami.kiteqr.TestTier
import io.github.yuroyami.kiteqr.render.PngImage
import io.github.yuroyami.kiteqr.testTier
import kotlin.test.*

/**
 * This abstract class looks for negative results, i.e. it only allows a certain number of false
 * positives in images which should not decode. This helps ensure that we are not too lenient.
 *
 * @author dswitkin@google.com (Daniel Switkin)
 */
abstract class AbstractNegativeBlackBoxTest(testBasePathSuffix: String) :
    // Use the multiformat reader to evaluate all decoders in the system.
    AbstractBlackBoxTest(testBasePathSuffix, MultiFormatReader(), null) {

  private class NegativeResult(val falsePositivesAllowed: Int, val rotation: Float)

  private val negativeResults = ArrayList<NegativeResult>()

  protected fun addTest(falsePositivesAllowed: Int, rotation: Float) {
    negativeResults.add(NegativeResult(falsePositivesAllowed, rotation))
  }

  @Test
  override fun testBlackBox() {
    if (!TestFiles.available) {
      return
    }
    assertFalse(negativeResults.isEmpty())

    val imageFiles = getImageFiles()
    for (testResult in negativeResults) {
      val falsePositives = imageFiles.mapNotNull { name ->
        val found = findFalsePositive(TestFiles.readImage("$testBase/$name"), testResult.rotation)
        if (found == null) null else "$name: $found"
      }
      val label = "$testBase, rotation ${testResult.rotation} degrees"
      val inSubset = falsePositives.filter { "$testBase/${it.substringBefore(':')}" in TestCorpus.SUBSET }
      assertEquals(emptyList(), inSubset, "$label: false positives in the subset")
      if (testTier == TestTier.FULL) {
        assertTrue(falsePositives.size <= testResult.falsePositivesAllowed,
            "$label: ${testResult.falsePositivesAllowed} false positives allowed, found $falsePositives")
      }
    }
  }

  /**
   * Make sure ZXing does NOT find a barcode in the image.
   *
   * @return what was found, or null if nothing was
   */
  private fun findFalsePositive(image: PngImage, rotationInDegrees: Float): String? {
    val bitmap = BinaryBitmap(HybridBinarizer(luminanceSource(rotateImage(image, rotationInDegrees))))
    for (hints in listOf(null, mapOf(DecodeHintType.TRY_HARDER to true))) {
      try {
        val result = getReader().decode(bitmap, hints)
        return "${result.getBarcodeFormat()} '${result.getText()}'"
      } catch (re: ReaderException) {
        // continue
      }
    }
    return null
  }

}
