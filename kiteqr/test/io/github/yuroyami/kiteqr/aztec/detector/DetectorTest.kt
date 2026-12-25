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

package io.github.yuroyami.kiteqr.aztec.detector

import io.github.yuroyami.kiteqr.JavaRandom
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.aztec.decoder.Decoder
import io.github.yuroyami.kiteqr.aztec.detector.Detector.Point
import io.github.yuroyami.kiteqr.aztec.encoder.AztecCode
import io.github.yuroyami.kiteqr.aztec.encoder.Encoder
import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.test.*

/**
 * Tests for the Detector
 *
 * @author Frank Yellin
 */
class DetectorTest {

  @Test
  fun testErrorInParameterLocatorZeroZero() {
    // Layers=1, CodeWords=1.  So the parameter info and its Reed-Solomon info
    // will be completely zero!
    testErrorInParameterLocator("X")
  }

  @Test
  fun testErrorInParameterLocatorCompact() {
    testErrorInParameterLocator("This is an example Aztec symbol for Wikipedia.")
  }

  @Test
  fun testErrorInParameterLocatorNotCompact() {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYabcdefghijklmnopqrstuvwxyz"
    testErrorInParameterLocator(alphabet + alphabet + alphabet)
  }

  // Test that we can tolerate errors in the parameter locator bits
  private fun testErrorInParameterLocator(data: String) {
    val aztec = Encoder.encode(data, 25, Encoder.DEFAULT_AZTEC_LAYERS)
    val random = JavaRandom(aztec.getMatrix()!!.hashCode())   // pseudo-random, but deterministic
    val layers = aztec.getLayers()
    val compact = aztec.isCompact()
    val orientationPoints: List<Point> = getOrientationPoints(aztec)
    for (isMirror in booleanArrayOf( false, true )) {
      for (matrix in getRotations(aztec.getMatrix()!!)) {
        // Systematically try every possible 1- and 2-bit error.
        for (error1 in 0 until orientationPoints.size) {
          for (error2 in error1 until orientationPoints.size) {
            val copy = if (isMirror) transpose(matrix) else clone(matrix)
            copy.flip(orientationPoints.get(error1).getX(), orientationPoints.get(error1).getY())
            if (error2 > error1) {
              // if error2 == error1, we only test a single error
              copy.flip(orientationPoints.get(error2).getX(), orientationPoints.get(error2).getY())
            }
            // The detector doesn't seem to work when matrix bits are only 1x1.  So magnify.
            val r = Detector(makeLarger(copy, 3)).detect(isMirror)
            assertNotNull(r)
            assertEquals(r.getNbLayers(), layers)
            assertEquals(r.isCompact(), compact)
            val res = Decoder().decode(r)
            assertEquals(data, res.getText())
          }
        }
        // Try a few random three-bit errors;
        for (i in 0 until 5) {
          val copy = clone(matrix)
          val errors = HashSet<Int>()
          while (errors.size < 3) {
            // Quick and dirty way of getting three distinct integers between 1 and n.
            errors.add(random.nextInt(orientationPoints.size))
          }
          for (error in errors) {
            copy.flip(orientationPoints.get(error).getX(), orientationPoints.get(error).getY())
          }
          try {
            Detector(makeLarger(copy, 3)).detect(false)
            fail("Should not reach here")
          } catch (expected: NotFoundException) {
            // continue
          }
        }
      }
    }
  }

  // Zooms a bit matrix so that each bit is factor x factor
  private fun makeLarger(input: BitMatrix, factor: Int): BitMatrix {
    val width = input.getWidth()
    val output = BitMatrix(width * factor)
    for (inputY in 0 until width) {
      for (inputX in 0 until width) {
        if (input.get(inputX, inputY)) {
          output.setRegion(inputX * factor, inputY * factor, factor, factor)
        }
      }
    }
    return output
  }

  // Returns a list of the four rotations of the BitMatrix.
  private fun getRotations(matrix0: BitMatrix): Iterable<BitMatrix> {
    val matrix90 = rotateRight(matrix0)
    val matrix180 = rotateRight(matrix90)
    val matrix270 = rotateRight(matrix180)
    return listOf(matrix0, matrix90, matrix180, matrix270)
  }

  // Rotates a square BitMatrix to the right by 90 degrees
  private fun rotateRight(input: BitMatrix): BitMatrix {
    val width = input.getWidth()
    val result = BitMatrix(width)
    for (x in 0 until width) {
      for (y in 0 until width) {
        if (input.get(x,y)) {
          result.set(y, width - x - 1)
        }
      }
    }
    return result
  }

  // Returns the transpose of a bit matrix, which is equivalent to rotating the
  // matrix to the right, and then flipping it left-to-right
  private fun transpose(input: BitMatrix): BitMatrix {
    val width = input.getWidth()
    val result = BitMatrix(width)
    for (x in 0 until width) {
      for (y in 0 until width) {
        if (input.get(x, y)) {
          result.set(y, x)
        }
      }
    }
    return result
  }

  private fun clone(input: BitMatrix): BitMatrix {
    val width = input.getWidth()
    val result = BitMatrix(width)
    for (x in 0 until width) {
      for (y in 0 until width) {
        if (input.get(x,y)) {
          result.set(x,y)
        }
      }
    }
    return result
  }

  private fun getOrientationPoints(code: AztecCode): List<Point> {
    val center = code.getMatrix()!!.getWidth() / 2
    val offset = if (code.isCompact()) 5 else 7
    val result = ArrayList<Point>()
    for (xSign in -1..1 step 2) {
      for (ySign in -1..1 step 2) {
        result.add(Point(center + xSign * offset, center + ySign * offset))
        result.add(Point(center + xSign * (offset - 1), center + ySign * offset))
        result.add(Point(center + xSign * offset, center + ySign * (offset - 1)))
      }
    }
    return result
  }

}
