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
// Ported to Kotlin for KiteQR from ZXing core/.../BoundingBox.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.decoder

import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ResultPoint
import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.math.max
import kotlin.math.min

/**
 * @author Guenther Grau
 */
internal class BoundingBox {

  private val image: BitMatrix
  private val topLeft: ResultPoint
  private val bottomLeft: ResultPoint
  private val topRight: ResultPoint
  private val bottomRight: ResultPoint
  private val minX: Int
  private val maxX: Int
  private val minY: Int
  private val maxY: Int

  constructor(
    image: BitMatrix,
    topLeft: ResultPoint?,
    bottomLeft: ResultPoint?,
    topRight: ResultPoint?,
    bottomRight: ResultPoint?,
  ) {
    var topLeftLocal = topLeft
    var bottomLeftLocal = bottomLeft
    var topRightLocal = topRight
    var bottomRightLocal = bottomRight
    val leftUnspecified = topLeftLocal == null || bottomLeftLocal == null
    val rightUnspecified = topRightLocal == null || bottomRightLocal == null
    if (leftUnspecified && rightUnspecified) {
      throw NotFoundException.getNotFoundInstance()
    }
    if (leftUnspecified) {
      topLeftLocal = ResultPoint(0f, topRightLocal!!.getY())
      bottomLeftLocal = ResultPoint(0f, bottomRightLocal!!.getY())
    } else if (rightUnspecified) {
      topRightLocal = ResultPoint((image.getWidth() - 1).toFloat(), topLeftLocal!!.getY())
      bottomRightLocal = ResultPoint((image.getWidth() - 1).toFloat(), bottomLeftLocal!!.getY())
    }
    this.image = image
    this.topLeft = topLeftLocal!!
    this.bottomLeft = bottomLeftLocal!!
    this.topRight = topRightLocal!!
    this.bottomRight = bottomRightLocal!!
    this.minX = min(this.topLeft.getX(), this.bottomLeft.getX()).toInt()
    this.maxX = max(this.topRight.getX(), this.bottomRight.getX()).toInt()
    this.minY = min(this.topLeft.getY(), this.topRight.getY()).toInt()
    this.maxY = max(this.bottomLeft.getY(), this.bottomRight.getY()).toInt()
  }

  constructor(boundingBox: BoundingBox) {
    this.image = boundingBox.image
    this.topLeft = boundingBox.topLeft
    this.bottomLeft = boundingBox.bottomLeft
    this.topRight = boundingBox.topRight
    this.bottomRight = boundingBox.bottomRight
    this.minX = boundingBox.minX
    this.maxX = boundingBox.maxX
    this.minY = boundingBox.minY
    this.maxY = boundingBox.maxY
  }

  fun addMissingRows(missingStartRows: Int, missingEndRows: Int, isLeft: Boolean): BoundingBox {
    var newTopLeft = topLeft
    var newBottomLeft = bottomLeft
    var newTopRight = topRight
    var newBottomRight = bottomRight

    if (missingStartRows > 0) {
      val top = if (isLeft) topLeft else topRight
      var newMinY = top.getY().toInt() - missingStartRows
      if (newMinY < 0) {
        newMinY = 0
      }
      val newTop = ResultPoint(top.getX(), newMinY.toFloat())
      if (isLeft) {
        newTopLeft = newTop
      } else {
        newTopRight = newTop
      }
    }

    if (missingEndRows > 0) {
      val bottom = if (isLeft) bottomLeft else bottomRight
      var newMaxY = bottom.getY().toInt() + missingEndRows
      if (newMaxY >= image.getHeight()) {
        newMaxY = image.getHeight() - 1
      }
      val newBottom = ResultPoint(bottom.getX(), newMaxY.toFloat())
      if (isLeft) {
        newBottomLeft = newBottom
      } else {
        newBottomRight = newBottom
      }
    }

    return BoundingBox(image, newTopLeft, newBottomLeft, newTopRight, newBottomRight)
  }

  fun getMinX(): Int {
    return minX
  }

  fun getMaxX(): Int {
    return maxX
  }

  fun getMinY(): Int {
    return minY
  }

  fun getMaxY(): Int {
    return maxY
  }

  fun getTopLeft(): ResultPoint {
    return topLeft
  }

  fun getTopRight(): ResultPoint {
    return topRight
  }

  fun getBottomLeft(): ResultPoint {
    return bottomLeft
  }

  fun getBottomRight(): ResultPoint {
    return bottomRight
  }

  companion object {
    fun merge(leftBox: BoundingBox?, rightBox: BoundingBox?): BoundingBox? {
      if (leftBox == null) {
        return rightBox
      }
      if (rightBox == null) {
        return leftBox
      }
      return BoundingBox(leftBox.image, leftBox.topLeft, leftBox.bottomLeft, rightBox.topRight, rightBox.bottomRight)
    }
  }

}
