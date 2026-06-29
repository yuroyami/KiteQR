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
// Ported to Kotlin for KiteQR from ZXing core/.../GridSampler.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common

import io.github.yuroyami.kiteqr.NotFoundException

/**
 * Implementations of this class can, given locations of finder patterns for a QR code in an
 * image, sample the right points in the image to reconstruct the QR code, accounting for
 * perspective distortion. It is abstracted since it is relatively expensive and should be allowed
 * to take advantage of platform-specific optimized implementations, like Sun's Java Advanced
 * Imaging library, but which may not be available in other environments such as J2ME, and vice
 * versa.
 *
 * The implementation used can be controlled by calling [setGridSampler]
 * with an instance of a class which implements this interface.
 *
 * @author Sean Owen
 */
abstract class GridSampler {

  /**
   * Samples an image for a rectangular matrix of bits of the given dimension. The sampling
   * transformation is determined by the coordinates of 4 points, in the original and transformed
   * image space.
   *
   * @param image image to sample
   * @param dimensionX width of [BitMatrix] to sample from image
   * @param dimensionY height of [BitMatrix] to sample from image
   * @return [BitMatrix] representing a grid of points sampled from the image within a region
   *   defined by the "from" parameters
   * @throws NotFoundException if image can't be sampled, for example, if the transformation defined
   *   by the given points is invalid or results in sampling outside the image boundaries
   */
  abstract fun sampleGrid(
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
  ): BitMatrix

  abstract fun sampleGrid(
    image: BitMatrix,
    dimensionX: Int,
    dimensionY: Int,
    transform: PerspectiveTransform,
  ): BitMatrix

  companion object {
    private var gridSampler: GridSampler = DefaultGridSampler()

    /**
     * Sets the implementation of GridSampler used by the library. One global
     * instance is stored, which may sound problematic. But, the implementation provided
     * ought to be appropriate for the entire platform, and all uses of this library
     * in the whole lifetime of the JVM. For instance, an Android activity can swap in
     * an implementation that takes advantage of native platform libraries.
     *
     * @param newGridSampler The platform-specific object to install.
     */
    fun setGridSampler(newGridSampler: GridSampler) {
      gridSampler = newGridSampler
    }

    /**
     * @return the current implementation of GridSampler
     */
    fun getInstance(): GridSampler {
      return gridSampler
    }

    /**
     * Checks a set of points that have been transformed to sample points on an image against
     * the image's dimensions to see if the point are even within the image.
     *
     * This method will actually "nudge" the endpoints back onto the image if they are found to be
     * barely (less than 1 pixel) off the image. This accounts for imperfect detection of finder
     * patterns in an image where the QR Code runs all the way to the image border.
     *
     * For efficiency, the method will check points from either end of the line until one is found
     * to be within the image. Because the set of points are assumed to be linear, this is valid.
     *
     * @param image image into which the points should map
     * @param points actual points in x1,y1,...,xn,yn form
     * @throws NotFoundException if an endpoint is lies outside the image boundaries
     */
    internal fun checkAndNudgePoints(image: BitMatrix, points: FloatArray) {
      val width = image.getWidth()
      val height = image.getHeight()
      // Check and nudge points from start until we see some that are OK:
      var nudged = true
      val maxOffset = points.size - 1 // points.length must be even
      var offset = 0
      while (offset < maxOffset && nudged) {
        val x = points[offset].toInt()
        val y = points[offset + 1].toInt()
        if (x < -1 || x > width || y < -1 || y > height) {
          throw NotFoundException.getNotFoundInstance()
        }
        nudged = false
        if (x == -1) {
          points[offset] = 0.0f
          nudged = true
        } else if (x == width) {
          points[offset] = (width - 1).toFloat()
          nudged = true
        }
        if (y == -1) {
          points[offset + 1] = 0.0f
          nudged = true
        } else if (y == height) {
          points[offset + 1] = (height - 1).toFloat()
          nudged = true
        }
        offset += 2
      }
      // Check and nudge points from end:
      nudged = true
      offset = points.size - 2
      while (offset >= 0 && nudged) {
        val x = points[offset].toInt()
        val y = points[offset + 1].toInt()
        if (x < -1 || x > width || y < -1 || y > height) {
          throw NotFoundException.getNotFoundInstance()
        }
        nudged = false
        if (x == -1) {
          points[offset] = 0.0f
          nudged = true
        } else if (x == width) {
          points[offset] = (width - 1).toFloat()
          nudged = true
        }
        if (y == -1) {
          points[offset + 1] = 0.0f
          nudged = true
        } else if (y == height) {
          points[offset + 1] = (height - 1).toFloat()
          nudged = true
        }
        offset -= 2
      }
    }
  }
}
