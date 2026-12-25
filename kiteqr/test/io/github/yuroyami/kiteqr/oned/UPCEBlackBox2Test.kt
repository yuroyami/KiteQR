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

package io.github.yuroyami.kiteqr.oned

import io.github.yuroyami.kiteqr.BarcodeFormat
import io.github.yuroyami.kiteqr.MultiFormatReader
import io.github.yuroyami.kiteqr.common.AbstractBlackBoxTest

/**
 * @author dswitkin@google.com (Daniel Switkin)
 */
class UPCEBlackBox2Test : AbstractBlackBoxTest(
    "src/test/resources/blackbox/upce-2", MultiFormatReader(), BarcodeFormat.UPC_E) {

  init {
    addTest(31, 35, 0, 1, 0.0f)
    addTest(31, 35, 1, 1, 180.0f)
  }

}
