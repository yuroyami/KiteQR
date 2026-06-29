/*
 * Copyright 2007 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../PDF417DetectorResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.detector

import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitMatrix

/**
 * @author Guenther Grau
 */
class PDF417DetectorResult(
  private val bits: BitMatrix,
  private val points: List<Array<ResultPoint?>>,
  private val rotation: Int
) {

  constructor(bits: BitMatrix, points: List<Array<ResultPoint?>>) : this(bits, points, 0)

  fun getBits(): BitMatrix {
    return bits
  }

  fun getPoints(): List<Array<ResultPoint?>> {
    return points
  }

  fun getRotation(): Int {
    return rotation
  }

}
