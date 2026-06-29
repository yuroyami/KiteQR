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
 * <p>PDF417 error correction implementation.</p>
 *
 * <p>This <a href="http://en.wikipedia.org/wiki/Reed%E2%80%93Solomon_error_correction#Example">example</a>
 * is quite useful in understanding the algorithm.</p>
 *
 * @author Sean Owen
 * @see io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonDecoder
 */
internal class ErrorCorrection {

  private val field: ModulusGF = ModulusGF.PDF417_GF

  /**
   * @param received received codewords
   * @param numECCodewords number of those codewords used for EC
   * @param erasures location of erasures
   * @return number of errors
   * @throws ChecksumException if errors cannot be corrected, maybe because of too many errors
   */
  fun decode(received: IntArray,
             numECCodewords: Int,
             erasures: IntArray?): Int {

    if (received.size > field.getSize()) {
      // A codeword cannot be longer than the field; otherwise erasure and error positions
      // index past the exponent table in exp()/log().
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

    var knownErrors = field.getOne()
    if (erasures != null) {
      for (erasure in erasures) {
        val b = field.exp(received.size - 1 - erasure)
        // Add (1 - bx) term:
        val term = ModulusPoly(field, intArrayOf(field.subtract(0, b), 1))
        knownErrors = knownErrors.multiply(term)
      }
    }

    val syndrome = ModulusPoly(field, S)
    //syndrome = syndrome.multiply(knownErrors);

    val sigmaOmega =
        runEuclideanAlgorithm(field.buildMonomial(numECCodewords, 1), syndrome, numECCodewords)
    val sigma = sigmaOmega[0]
    val omega = sigmaOmega[1]

    //sigma = sigma.multiply(knownErrors);

    val errorLocations = findErrorLocations(sigma)
    val errorMagnitudes = findErrorMagnitudes(omega, sigma, errorLocations)

    for (j in errorLocations.indices) {
      val position = received.size - 1 - field.log(errorLocations[j])
      if (position < 0) {
        throw ChecksumException.getChecksumInstance()
      }
      received[position] = field.subtract(received[position], errorMagnitudes[j])
    }
    return errorLocations.size
  }

  private fun runEuclideanAlgorithm(a: ModulusPoly, b: ModulusPoly, R: Int): Array<ModulusPoly> {
    // Assume a's degree is >= b's
    var a = a
    var b = b
    if (a.getDegree() < b.getDegree()) {
      val temp = a
      a = b
      b = temp
    }

    var rLast = a
    var r = b
    var tLast = field.getZero()
    var t = field.getOne()

    // Run Euclidean algorithm until r's degree is less than R/2
    while (r.getDegree() >= R / 2) {
      val rLastLast = rLast
      val tLastLast = tLast
      rLast = r
      tLast = t

      // Divide rLastLast by rLast, with quotient in q and remainder in r
      if (rLast.isZero()) {
        // Oops, Euclidean algorithm already terminated?
        throw ChecksumException.getChecksumInstance()
      }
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

      t = q.multiply(tLast).subtract(tLastLast).negative()
    }

    val sigmaTildeAtZero = t.getCoefficient(0)
    if (sigmaTildeAtZero == 0) {
      throw ChecksumException.getChecksumInstance()
    }

    val inverse = field.inverse(sigmaTildeAtZero)
    val sigma = t.multiply(inverse)
    val omega = r.multiply(inverse)
    return arrayOf(sigma, omega)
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
