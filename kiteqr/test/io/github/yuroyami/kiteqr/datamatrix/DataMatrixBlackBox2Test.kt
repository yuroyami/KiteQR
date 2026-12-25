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
import io.github.yuroyami.kiteqr.MultiFormatReader
import io.github.yuroyami.kiteqr.common.AbstractBlackBoxTest

/**
 * @author dswitkin@google.com (Daniel Switkin)
 */
class DataMatrixBlackBox2Test : AbstractBlackBoxTest(
    "src/test/resources/blackbox/datamatrix-2", MultiFormatReader(), BarcodeFormat.DATA_MATRIX) {

  init {
    addTest(13, 13, 0, 1, 0.0f)
    addTest(15, 15, 0, 1, 90.0f)
    addTest(17, 16, 0, 1, 180.0f)
    addTest(15, 15, 0, 1, 270.0f)
  }

}
