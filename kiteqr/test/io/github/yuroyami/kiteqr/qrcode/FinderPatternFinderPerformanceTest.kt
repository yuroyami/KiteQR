/*
 * Copyright 2026 ZXing authors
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

package io.github.yuroyami.kiteqr.qrcode

import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.MultiFormatReader
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.TestFiles
import io.github.yuroyami.kiteqr.common.AbstractBlackBoxTest
import io.github.yuroyami.kiteqr.common.HybridBinarizer
import kotlin.test.*
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Regression test for #1567: a noisy image with many spurious finder
 * pattern candidates must not cause the decoder to hang.
 */
public final class FinderPatternFinderPerformanceTest {

  @Test
  fun testNoisyImageDoesNotHang() {
    if (!TestFiles.available) {
      return
    }
    // The build converts the JPEG file of the original.
    val image = TestFiles.readImage("converted/triggeringImage1567.png")
    val bitmap = BinaryBitmap(HybridBinarizer(AbstractBlackBoxTest.luminanceSource(image)))
    val start = TimeSource.Monotonic.markNow()
    try {
      MultiFormatReader().decode(bitmap)
    } catch (e: NotFoundException) {
      // Expected: no QR code in the image
    }
    assertTrue(start.elapsedNow() < 30.seconds)
  }
}
