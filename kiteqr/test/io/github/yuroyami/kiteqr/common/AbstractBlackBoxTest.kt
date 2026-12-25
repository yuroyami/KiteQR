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

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.GrayscaleLuminanceSource
import io.github.yuroyami.kiteqr.LuminanceSource
import io.github.yuroyami.kiteqr.Reader
import io.github.yuroyami.kiteqr.ReaderException
import io.github.yuroyami.kiteqr.Result
import io.github.yuroyami.kiteqr.ResultMetadataType
import io.github.yuroyami.kiteqr.TestCorpus
import io.github.yuroyami.kiteqr.TestFiles
import io.github.yuroyami.kiteqr.TestTier
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets
import io.github.yuroyami.kiteqr.render.PngImage
import io.github.yuroyami.kiteqr.testTier
import kotlin.test.*

/**
 * Runs one suite of ZXing: a folder of images, each with the text that it says.
 *
 * On the full tier the counts are checked against the thresholds of ZXing. The subset tier has too few images
 * for counts. There, every image must be read in every rotation, with and without the try harder flag. The full
 * tier checks the same for these images, so a bad pick shows up on the JVM first.
 *
 * @author Sean Owen
 * @author dswitkin@google.com (Daniel Switkin)
 */
abstract class AbstractBlackBoxTest(
    testBasePathSuffix: String,
    private val barcodeReader: Reader?,
    private val expectedFormat: BarcodeFormat?,
) {

  protected val testBase: String = buildTestBase(testBasePathSuffix)
  private val testResults = ArrayList<TestResult>()
  private val hints = HashMap<DecodeHintType, Any>()

  protected fun addTest(mustPassCount: Int, tryHarderCount: Int, rotation: Float) {
    addTest(mustPassCount, tryHarderCount, 0, 0, rotation)
  }

  protected fun addHint(hint: DecodeHintType) {
    hints[hint] = true
  }

  /**
   * Adds a new test for the current directory of images.
   *
   * @param mustPassCount The number of images which must decode for the test to pass.
   * @param tryHarderCount The number of images which must pass using the try harder flag.
   * @param maxMisreads Maximum number of images which can fail due to successfully reading the wrong contents
   * @param maxTryHarderMisreads Maximum number of images which can fail due to successfully
   *                             reading the wrong contents using the try harder flag
   * @param rotation The rotation in degrees clockwise to use for this test.
   */
  protected fun addTest(
      mustPassCount: Int,
      tryHarderCount: Int,
      maxMisreads: Int,
      maxTryHarderMisreads: Int,
      rotation: Float,
  ) {
    testResults.add(TestResult(mustPassCount, tryHarderCount, maxMisreads, maxTryHarderMisreads, rotation))
  }

  /** The names of the images of this suite that the current tier reads. */
  protected fun getImageFiles(): List<String> {
    val images = TestFiles.listFiles(testBase).filter { it.endsWith(".png") }
    assertTrue(images.isNotEmpty(), "No images in $testBase")
    return if (testTier == TestTier.FULL) images else images.filter { "$testBase/$it" in TestCorpus.SUBSET }
  }

  protected fun getReader(): Reader = barcodeReader!!

  protected fun readExpectedText(fileBaseName: String): String {
    val textFile = "$testBase/$fileBaseName.txt"
    return if (TestFiles.exists(textFile)) {
      TestFiles.readText(textFile)
    } else {
      KiteCharsets.ISO_8859_1.decode(TestFiles.readBytes("$testBase/$fileBaseName.bin"))
    }
  }

  @Test
  open fun testBlackBox() {
    if (!TestFiles.available) {
      return
    }
    assertFalse(testResults.isEmpty())

    val imageFiles = getImageFiles()
    val testCount = testResults.size
    val passedCounts = IntArray(testCount)
    val misreadCounts = IntArray(testCount)
    val tryHarderCounts = IntArray(testCount)
    val tryHarderMisreadCounts = IntArray(testCount)
    val failedSubset = ArrayList<String>()

    for (testImage in imageFiles) {
      val image = TestFiles.readImage("$testBase/$testImage")
      val fileBaseName = testImage.substringBefore('.')
      val expectedText = readExpectedText(fileBaseName)
      val metadataFile = "$testBase/$fileBaseName.metadata.txt"
      val expectedMetadata =
          if (TestFiles.exists(metadataFile)) parseMetadata(TestFiles.readText(metadataFile)) else emptyMap()

      for (x in 0 until testCount) {
        val rotation = testResults[x].rotation
        val bitmap = BinaryBitmap(HybridBinarizer(luminanceSource(rotateImage(image, rotation))))
        var read = 0
        try {
          if (decode(bitmap, expectedText, expectedMetadata, false)) {
            passedCounts[x]++
            read++
          } else {
            misreadCounts[x]++
          }
        } catch (ignored: ReaderException) {
          // not read
        }
        try {
          if (decode(bitmap, expectedText, expectedMetadata, true)) {
            tryHarderCounts[x]++
            read++
          } else {
            tryHarderMisreadCounts[x]++
          }
        } catch (ignored: ReaderException) {
          // not read
        }
        // The thresholds of the blurry suites are zero: nothing reads them.
        val readable = testResults[x].mustPassCount > 0
        if (readable && read != 2 && "$testBase/$testImage" in TestCorpus.SUBSET) {
          failedSubset.add("$testImage at $rotation degrees")
        }
      }
    }

    assertEquals(emptyList(), failedSubset, "Images of the subset in $testBase that were not read")
    if (testTier != TestTier.FULL) {
      return
    }

    for (x in 0 until testCount) {
      val testResult = testResults[x]
      val label = "$testBase, rotation ${testResult.rotation} degrees"
      assertTrue(passedCounts[x] >= testResult.mustPassCount,
          "$label: ${passedCounts[x]} of ${imageFiles.size} images passed, ${testResult.mustPassCount} required")
      assertTrue(tryHarderCounts[x] >= testResult.tryHarderCount, "$label, try harder: " +
          "${tryHarderCounts[x]} of ${imageFiles.size} images passed, ${testResult.tryHarderCount} required")
      assertTrue(misreadCounts[x] <= testResult.maxMisreads,
          "$label: ${misreadCounts[x]} images misread, ${testResult.maxMisreads} allowed")
      assertTrue(tryHarderMisreadCounts[x] <= testResult.maxTryHarderMisreads, "$label, try harder: " +
          "${tryHarderMisreadCounts[x]} images misread, ${testResult.maxTryHarderMisreads} allowed")
    }
  }

  private fun decode(
      source: BinaryBitmap,
      expectedText: String,
      expectedMetadata: Map<ResultMetadataType, Any>,
      tryHarder: Boolean,
  ): Boolean {
    val hints = HashMap(this.hints)
    if (tryHarder) {
      hints[DecodeHintType.TRY_HARDER] = true
    }

    // Try in 'pure' mode mostly to exercise PURE_BARCODE code paths for exceptions;
    // not expected to pass, generally
    var result: Result? = null
    try {
      val pureHints = HashMap(hints)
      pureHints[DecodeHintType.PURE_BARCODE] = true
      result = getReader().decode(source, pureHints)
    } catch (re: ReaderException) {
      // continue
    }

    if (result == null) {
      result = getReader().decode(source, hints)
    }

    if (expectedFormat != result.getBarcodeFormat() || expectedText != result.getText()) {
      return false
    }
    val resultMetadata = result.getResultMetadata()
    return expectedMetadata.all { (key, expectedValue) -> expectedValue == resultMetadata?.get(key) }
  }

  companion object {

    /** Turns the path that the original uses into one inside the corpus. */
    fun buildTestBase(testBasePathSuffix: String): String =
        testBasePathSuffix.removePrefix("src/test/resources/").removeSuffix("/")

    /** Lines of a Java properties file. The corpus uses no escapes and no comments. */
    private fun parseMetadata(text: String): Map<ResultMetadataType, Any> =
        text.lines().filter { '=' in it }.associate { line ->
          val key = ResultMetadataType.valueOf(line.substringBefore('=').trim())
          val value = line.substringAfter('=').trim()
          key to when (key) {
            ResultMetadataType.ERRORS_CORRECTED, ResultMetadataType.ERASURES_CORRECTED -> value.toInt()
            ResultMetadataType.READER_INIT -> value.toBoolean()
            else -> value
          }
        }

    /**
     * The luminance of the BufferedImageLuminanceSource of the original, which the thresholds were set with:
     * .299R + .587G + .114B, and white for transparent pixels. RGBLuminanceSource uses (R + 2G + B) / 4.
     */
    internal fun luminanceSource(image: PngImage): LuminanceSource {
      val luminances = ByteArray(image.argb.size) {
        val pixel = image.argb[it]
        if (pixel ushr 24 == 0) {
          0xFF.toByte()
        } else {
          ((306 * ((pixel shr 16) and 0xFF) + 601 * ((pixel shr 8) and 0xFF) + 117 * (pixel and 0xFF) + 0x200) shr 10).toByte()
        }
      }
      return GrayscaleLuminanceSource(image.width, image.height, luminances)
    }

    /** Every suite uses multiples of 90 degrees, so a rotation only moves pixels. */
    internal fun rotateImage(original: PngImage, degrees: Float): PngImage {
      val w = original.width
      val h = original.height
      val argb = original.argb
      return when (degrees) {
        0.0f -> original
        90.0f -> PngImage(h, w, IntArray(w * h) { argb[(h - 1 - it % h) * w + it / h] })
        180.0f -> PngImage(w, h, IntArray(w * h) { argb[w * h - 1 - it] })
        270.0f -> PngImage(h, w, IntArray(w * h) { argb[(it % h) * w + (w - 1 - it / h)] })
        else -> throw IllegalArgumentException("Cannot rotate by $degrees degrees")
      }
    }
  }

}
