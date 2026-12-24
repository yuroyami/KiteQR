/*
 * Copyright 2012 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/pdf417/decoder/ec/ErrorCorrection.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.decoder.ec

import io.github.yuroyami.kiteqr.ChecksumException

/**
 * PDF417 error correction implementation.
 *
 * This <a href="http://en.wikipedia.org/wiki/Reed%E2%80%93Solomon_error_correction#Example">example</a>
 * is quite useful in understanding the algorithm.
 *
 * @see io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonDecoder
 */
internal class ErrorCorrection {

  private val field: ModulusGF = ModulusGF.PDF417_GF

  private companion object {
    /** The error detection codewords of ISO/IEC 15438 */
    const val MISDECODE_PROTECTION = 2

    /** From this number on (level 2), errors at unknown places can use all codewords. */
    const val MIN_UNRESERVED_EC_CODEWORDS = 8
  }

  /**
   * Corrects errors and known erasures in place. With erasures, and at error correction levels 0 and 1, two codewords
   * are kept back to detect errors (ISO/IEC 15438), so that `2 * errors + erasures <= numECCodewords - 2`. Otherwise
   * a badly damaged symbol is easily "corrected" to another text.
   *
   * @param received received codewords
   * @param numECCodewords number of those codewords used for EC
   * @param erasures location of erasures
   * @return number of errors
   * @throws ChecksumException if errors cannot be corrected, maybe because of too many errors
   */
  fun decode(received: IntArray,
             numECCodewords: Int,
             erasures: IntArray?): Int {

    if (received.size > field.getSize() || numECCodewords > received.size) {
      // A codeword cannot be longer than the field; otherwise erasure and error positions
      // index past the exponent table in exp()/log().
      throw ChecksumException.getChecksumInstance()
    }

    val knownErasures = erasures?.toSet() ?: emptySet()
    val capacity = if (knownErasures.isNotEmpty() || numECCodewords < MIN_UNRESERVED_EC_CODEWORDS) {
      numECCodewords - MISDECODE_PROTECTION
    } else {
      numECCodewords
    }
    if (knownErasures.size > capacity || knownErasures.any { it !in received.indices }) {
      throw ChecksumException.getChecksumInstance()
    }

    val poly = ModulusPoly(field, received)
    val S = IntArray(numECCodewords)
    var error = false
    var i = numECCodewords
    while (i > 0) {
      val eval = poly.evaluateAt(field.exp(i))
      S[numECCodewords - i] = eval
      if (eval != 0) {
        error = true
      }
      i--
    }

    if (!error) {
      return 0
    }
    if (capacity <= 0) {
      throw ChecksumException.getChecksumInstance()
    }

    var erasureLocator = field.getOne()
    for (erasure in knownErasures) {
      val b = field.exp(received.size - 1 - erasure)
      // Add (1 - bx) term:
      erasureLocator = erasureLocator.multiply(ModulusPoly(field, intArrayOf(field.subtract(0, b), 1)))
    }

    var syndrome = ModulusPoly(field, S)
    if (knownErasures.isNotEmpty()) {
      syndrome = modXPower(syndrome.multiply(erasureLocator), numECCodewords)
    }

    val lambdaOmega = runEuclideanAlgorithm(
        field.buildMonomial(numECCodewords, 1), syndrome, numECCodewords, knownErasures.size, capacity)
    val sigma = lambdaOmega[0].multiply(erasureLocator)
    val omega = lambdaOmega[1]
    if (omega.isZero() || omega.getDegree() >= sigma.getDegree()) {
      throw ChecksumException.getChecksumInstance()
    }

    val errorLocations = findErrorLocations(sigma)
    val errorPositions = IntArray(errorLocations.size) {
      received.size - 1 - field.log(errorLocations[it])
    }
    if (errorPositions.any { it < 0 }) {
      throw ChecksumException.getChecksumInstance()
    }
    val errorMagnitudes = findErrorMagnitudes(omega, sigma, errorLocations)

    var correctedCount = 0
    for (j in errorPositions.indices) {
      // An erased codeword can have the right value by chance
      if (errorMagnitudes[j] != 0) {
        received[errorPositions[j]] = field.subtract(received[errorPositions[j]], errorMagnitudes[j])
        correctedCount++
      }
    }
    return correctedCount
  }

  /** The remainder of the division by x^power */
  private fun modXPower(poly: ModulusPoly, power: Int): ModulusPoly {
    val coefficients = poly.getCoefficients()
    return if (coefficients.size <= power) {
      poly
    } else {
      ModulusPoly(field, coefficients.copyOfRange(coefficients.size - power, coefficients.size))
    }
  }

  private fun runEuclideanAlgorithm(a: ModulusPoly,
                                    b: ModulusPoly,
                                    R: Int,
                                    numErasures: Int,
                                    capacity: Int): Array<ModulusPoly> {
    // a is x^R, and b is the syndrome polynomial with a lower degree
    var rLast = a
    var r = b
    var tLast = field.getZero()
    var t = field.getOne()

    // Run Euclidean algorithm until r's degree is less than (R + numErasures) / 2
    while (!r.isZero() && 2 * r.getDegree() >= R + numErasures) {
      val rLastLast = rLast
      val tLastLast = tLast
      rLast = r
      tLast = t

      // Divide rLastLast by rLast, with quotient in q and remainder in r
      r = rLastLast
      var q = field.getZero()
      val denominatorLeadingTerm = rLast.getCoefficient(rLast.getDegree())
      val dltInverse = field.inverse(denominatorLeadingTerm)
      while (r.getDegree() >= rLast.getDegree() && !r.isZero()) {
        val degreeDiff = r.getDegree() - rLast.getDegree()
        val scale = field.multiply(r.getCoefficient(r.getDegree()), dltInverse)
        q = q.add(field.buildMonomial(degreeDiff, scale))
        r = r.subtract(rLast.multiplyByMonomial(degreeDiff, scale))
      }

      t = tLastLast.subtract(q.multiply(tLast))
    }

    if (2 * t.getDegree() + numErasures > capacity) {
      throw ChecksumException.getChecksumInstance()
    }

    val sigmaTildeAtZero = t.getCoefficient(0)
    if (sigmaTildeAtZero == 0) {
      throw ChecksumException.getChecksumInstance()
    }

    val inverse = field.inverse(sigmaTildeAtZero)
    return arrayOf(t.multiply(inverse), r.multiply(inverse))
  }

  private fun findErrorLocations(errorLocator: ModulusPoly): IntArray {
    // This is a direct application of Chien's search
    val numErrors = errorLocator.getDegree()
    val result = IntArray(numErrors)
    var e = 0
    var i = 1
    while (i < field.getSize() && e < numErrors) {
      if (errorLocator.evaluateAt(i) == 0) {
        result[e] = field.inverse(i)
        e++
      }
      i++
    }
    if (e != numErrors) {
      throw ChecksumException.getChecksumInstance()
    }
    return result
  }

  private fun findErrorMagnitudes(errorEvaluator: ModulusPoly,
                                  errorLocator: ModulusPoly,
                                  errorLocations: IntArray): IntArray {
    val errorLocatorDegree = errorLocator.getDegree()
    if (errorLocatorDegree < 1) {
      return IntArray(0)
    }
    val formalDerivativeCoefficients = IntArray(errorLocatorDegree)
    for (i in 1..errorLocatorDegree) {
      formalDerivativeCoefficients[errorLocatorDegree - i] =
          field.multiply(i, errorLocator.getCoefficient(i))
    }
    val formalDerivative = ModulusPoly(field, formalDerivativeCoefficients)

    // This is directly applying Forney's Formula
    val s = errorLocations.size
    val result = IntArray(s)
    for (i in 0 until s) {
      val xiInverse = field.inverse(errorLocations[i])
      val numerator = field.subtract(0, errorEvaluator.evaluateAt(xiInverse))
      val denominator = field.inverse(formalDerivative.evaluateAt(xiInverse))
      result[i] = field.multiply(numerator, denominator)
    }
    return result
  }
}
