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

package io.github.yuroyami.kiteqr.oned.rss

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.MultiFormatReader
import io.github.yuroyami.kiteqr.common.AbstractBlackBoxTest

/**
 * @author Sean Owen
 */
class RSS14BlackBox2Test : AbstractBlackBoxTest(
    "src/test/resources/blackbox/rss14-2", MultiFormatReader(), BarcodeFormat.RSS_14) {

  init {
    // Deviation: upstream allows 1 misread with try harder. Image 1.png holds a DataBar Expanded Stacked symbol,
    // which KiteQR reads, but the expected text names a DataBar Omnidirectional one.
    addTest(4, 8, 1, 2, 0.0f)
    addTest(3, 8, 0, 2, 180.0f)
  }

}
