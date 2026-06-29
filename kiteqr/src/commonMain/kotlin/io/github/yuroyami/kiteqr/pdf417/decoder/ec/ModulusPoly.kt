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
// Ported to Kotlin for KiteQR from ZXing core/pdf417/decoder/ec/ModulusPoly.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.decoder.ec

/**
 * @author Sean Owen
 */
internal class ModulusPoly internal constructor(field: ModulusGF, coefficients: IntArray) {

  private val field: ModulusGF
  private val coefficients: IntArray

  init {
    if (coefficients.size == 0) {
      throw IllegalArgumentException()
    }
    this.field = field
    val coefficientsLength = coefficients.size
    if (coefficientsLength > 1 && coefficients[0] == 0) {
      // Leading term must be non-zero for anything except the constant polynomial "0"
      var firstNonZero = 1
      while (firstNonZero < coefficientsLength && coefficients[firstNonZero] == 0) {
        firstNonZero++
      }
      if (firstNonZero == coefficientsLength) {
        this.coefficients = intArrayOf(0)
      } else {
        this.coefficients = IntArray(coefficientsLength - firstNonZero)
        coefficients.copyInto(this.coefficients, 0, firstNonZero, firstNonZero + this.coefficients.size)
      }
    } else {
      this.coefficients = coefficients
    }
  }

  fun getCoefficients(): IntArray {
    return coefficients
  }

  /**
   * @return degree of this polynomial
   */
  fun getDegree(): Int {
    return coefficients.size - 1
  }

  /**
   * @return true iff this polynomial is the monomial "0"
   */
  fun isZero(): Boolean {
    return coefficients[0] == 0
  }

  /**
   * @return coefficient of x^degree term in this polynomial
   */
  fun getCoefficient(degree: Int): Int {
    return coefficients[coefficients.size - 1 - degree]
  }

  /**
   * @return evaluation of this polynomial at a given point
   */
  fun evaluateAt(a: Int): Int {
    if (a == 0) {
      // Just return the x^0 coefficient
      return getCoefficient(0)
    }
    if (a == 1) {
      // Just the sum of the coefficients
      var result = 0
      for (coefficient in coefficients) {
        result = field.add(result, coefficient)
      }
      return result
    }
    var result = coefficients[0]
    val size = coefficients.size
    for (i in 1 until size) {
      result = field.add(field.multiply(a, result), coefficients[i])
    }
    return result
  }

  fun add(other: ModulusPoly): ModulusPoly {
    if (field != other.field) {
      throw IllegalArgumentException("ModulusPolys do not have same ModulusGF field")
    }
    if (isZero()) {
      return other
    }
    if (other.isZero()) {
      return this
    }

    var smallerCoefficients = this.coefficients
    var largerCoefficients = other.coefficients
    if (smallerCoefficients.size > largerCoefficients.size) {
      val temp = smallerCoefficients
      smallerCoefficients = largerCoefficients
      largerCoefficients = temp
    }
    val sumDiff = IntArray(largerCoefficients.size)
    val lengthDiff = largerCoefficients.size - smallerCoefficients.size
    // Copy high-order terms only found in higher-degree polynomial's coefficients
    largerCoefficients.copyInto(sumDiff, 0, 0, lengthDiff)

    for (i in lengthDiff until largerCoefficients.size) {
      sumDiff[i] = field.add(smallerCoefficients[i - lengthDiff], largerCoefficients[i])
    }

    return ModulusPoly(field, sumDiff)
  }

  fun subtract(other: ModulusPoly): ModulusPoly {
    if (field != other.field) {
      throw IllegalArgumentException("ModulusPolys do not have same ModulusGF field")
    }
    if (other.isZero()) {
      return this
    }
    return add(other.negative())
  }

  fun multiply(other: ModulusPoly): ModulusPoly {
    if (field != other.field) {
      throw IllegalArgumentException("ModulusPolys do not have same ModulusGF field")
    }
    if (isZero() || other.isZero()) {
      return field.getZero()
    }
    val aCoefficients = this.coefficients
    val aLength = aCoefficients.size
    val bCoefficients = other.coefficients
    val bLength = bCoefficients.size
    val product = IntArray(aLength + bLength - 1)
    for (i in 0 until aLength) {
      val aCoeff = aCoefficients[i]
      for (j in 0 until bLength) {
        product[i + j] = field.add(product[i + j], field.multiply(aCoeff, bCoefficients[j]))
      }
    }
    return ModulusPoly(field, product)
  }

  fun negative(): ModulusPoly {
    val size = coefficients.size
    val negativeCoefficients = IntArray(size)
    for (i in 0 until size) {
      negativeCoefficients[i] = field.subtract(0, coefficients[i])
    }
    return ModulusPoly(field, negativeCoefficients)
  }

  fun multiply(scalar: Int): ModulusPoly {
    if (scalar == 0) {
      return field.getZero()
    }
    if (scalar == 1) {
      return this
    }
    val size = coefficients.size
    val product = IntArray(size)
    for (i in 0 until size) {
      product[i] = field.multiply(coefficients[i], scalar)
    }
    return ModulusPoly(field, product)
  }

  fun multiplyByMonomial(degree: Int, coefficient: Int): ModulusPoly {
    if (degree < 0) {
      throw IllegalArgumentException()
    }
    if (coefficient == 0) {
      return field.getZero()
    }
    val size = coefficients.size
    val product = IntArray(size + degree)
    for (i in 0 until size) {
      product[i] = field.multiply(coefficients[i], coefficient)
    }
    return ModulusPoly(field, product)
  }

  override fun toString(): String {
    val result = StringBuilder(8 * getDegree())
    for (degree in getDegree() downTo 0) {
      var coefficient = getCoefficient(degree)
      if (coefficient != 0) {
        if (coefficient < 0) {
          result.append(" - ")
          coefficient = -coefficient
        } else {
          if (result.length > 0) {
            result.append(" + ")
          }
        }
        if (degree == 0 || coefficient != 1) {
          result.append(coefficient)
        }
        if (degree != 0) {
          if (degree == 1) {
            result.append('x')
          } else {
            result.append("x^")
            result.append(degree)
          }
        }
      }
    }
    return result.toString()
  }

}
