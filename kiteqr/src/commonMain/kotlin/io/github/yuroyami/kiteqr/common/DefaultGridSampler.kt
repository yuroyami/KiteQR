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
// Ported to Kotlin for KiteQR from ZXing core/.../DefaultGridSampler.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common

import io.github.yuroyami.kiteqr.NotFoundException

/**
 * @author Sean Owen
 */
class DefaultGridSampler : GridSampler() {

  override fun sampleGrid(
    image: BitMatrix,
    dimensionX: Int,
    dimensionY: Int,
    p1ToX: Float, p1ToY: Float,
    p2ToX: Float, p2ToY: Float,
    p3ToX: Float, p3ToY: Float,
    p4ToX: Float, p4ToY: Float,
    p1FromX: Float, p1FromY: Float,
    p2FromX: Float, p2FromY: Float,
    p3FromX: Float, p3FromY: Float,
    p4FromX: Float, p4FromY: Float,
  ): BitMatrix {
    val transform = PerspectiveTransform.quadrilateralToQuadrilateral(
      p1ToX, p1ToY, p2ToX, p2ToY, p3ToX, p3ToY, p4ToX, p4ToY,
      p1FromX, p1FromY, p2FromX, p2FromY, p3FromX, p3FromY, p4FromX, p4FromY,
    )

    return sampleGrid(image, dimensionX, dimensionY, transform)
  }

  override fun sampleGrid(
    image: BitMatrix,
    dimensionX: Int,
    dimensionY: Int,
    transform: PerspectiveTransform,
  ): BitMatrix {
    if (dimensionX <= 0 || dimensionY <= 0) {
      throw NotFoundException.getNotFoundInstance()
    }
    val bits = BitMatrix(dimensionX, dimensionY)
    val points = FloatArray(2 * dimensionX)
    for (y in 0 until dimensionY) {
      val max = points.size
      val iValue = y + 0.5f
      var x = 0
      while (x < max) {
        points[x] = (x / 2).toFloat() + 0.5f
        points[x + 1] = iValue
        x += 2
      }
      transform.transformPoints(points)
      // Quick check to see if points transformed to something inside the image;
      // sufficient to check the endpoints
      checkAndNudgePoints(image, points)
      try {
        var xx = 0
        while (xx < max) {
          if (image.get(points[xx].toInt(), points[xx + 1].toInt())) {
            // Black(-ish) pixel
            bits.set(xx / 2, y)
          }
          xx += 2
        }
      } catch (aioobe: IndexOutOfBoundsException) {
        // This feels wrong, but, sometimes if the finder patterns are misidentified, the resulting
        // transform gets "twisted" such that it maps a straight line of points to a set of points
        // whose endpoints are in bounds, but others are not. There is probably some mathematical
        // way to detect this about the transformation that I don't know yet.
        // This results in an ugly runtime exception despite our clever checks above -- can't have
        // that. We could check each point's coordinates but that feels duplicative. We settle for
        // catching and wrapping ArrayIndexOutOfBoundsException.
        throw NotFoundException.getNotFoundInstance()
      }
    }
    return bits
  }
}
