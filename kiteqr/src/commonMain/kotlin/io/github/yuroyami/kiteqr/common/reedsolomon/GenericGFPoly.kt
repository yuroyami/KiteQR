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
// Ported to Kotlin for KiteQR from ZXing core/.../GenericGFPoly.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common.reedsolomon

/**
 * <p>Represents a polynomial whose coefficients are elements of a GF.
 * Instances of this class are immutable.</p>
 *
 * <p>Much credit is due to William Rucklidge since portions of this code are an indirect
 * port of his C++ Reed-Solomon implementation.</p>
 *
 * @author Sean Owen
 */
class GenericGFPoly {

    private val field: GenericGF
    private val coefficients: IntArray

    /**
     * @param field the {@link GenericGF} instance representing the field to use
     * to perform computations
     * @param coefficients coefficients as ints representing elements of GF(size), arranged
     * from most significant (highest-power term) coefficient to least significant
     * @throws IllegalArgumentException if argument is null or empty,
     * or if leading coefficient is 0 and this is not a
     * constant polynomial (that is, it is not the monomial "0")
     */
    constructor(field: GenericGF, coefficients: IntArray) {
        if (coefficients.isEmpty()) {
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
                coefficients.copyInto(
                    this.coefficients,
                    0,
                    firstNonZero,
                    firstNonZero + this.coefficients.size
                )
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
                result = GenericGF.addOrSubtract(result, coefficient)
            }
            return result
        }
        var result = coefficients[0]
        val size = coefficients.size
        for (i in 1 until size) {
            result = GenericGF.addOrSubtract(field.multiply(a, result), coefficients[i])
        }
        return result
    }

    fun addOrSubtract(other: GenericGFPoly): GenericGFPoly {
        if (field != other.field) {
            throw IllegalArgumentException("GenericGFPolys do not have same GenericGF field")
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
            sumDiff[i] = GenericGF.addOrSubtract(smallerCoefficients[i - lengthDiff], largerCoefficients[i])
        }

        return GenericGFPoly(field, sumDiff)
    }

    fun multiply(other: GenericGFPoly): GenericGFPoly {
        if (field != other.field) {
            throw IllegalArgumentException("GenericGFPolys do not have same GenericGF field")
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
                product[i + j] = GenericGF.addOrSubtract(
                    product[i + j],
                    field.multiply(aCoeff, bCoefficients[j])
                )
            }
        }
        return GenericGFPoly(field, product)
    }

    fun multiply(scalar: Int): GenericGFPoly {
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
        return GenericGFPoly(field, product)
    }

    fun multiplyByMonomial(degree: Int, coefficient: Int): GenericGFPoly {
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
        return GenericGFPoly(field, product)
    }

    fun divide(other: GenericGFPoly): Array<GenericGFPoly> {
        if (field != other.field) {
            throw IllegalArgumentException("GenericGFPolys do not have same GenericGF field")
        }
        if (other.isZero()) {
            throw IllegalArgumentException("Divide by 0")
        }

        var quotient = field.getZero()
        var remainder = this

        val denominatorLeadingTerm = other.getCoefficient(other.getDegree())
        val inverseDenominatorLeadingTerm = field.inverse(denominatorLeadingTerm)

        while (remainder.getDegree() >= other.getDegree() && !remainder.isZero()) {
            val degreeDifference = remainder.getDegree() - other.getDegree()
            val scale = field.multiply(remainder.getCoefficient(remainder.getDegree()), inverseDenominatorLeadingTerm)
            val term = other.multiplyByMonomial(degreeDifference, scale)
            val iterationQuotient = field.buildMonomial(degreeDifference, scale)
            quotient = quotient.addOrSubtract(iterationQuotient)
            remainder = remainder.addOrSubtract(term)
        }

        return arrayOf(quotient, remainder)
    }

    override fun toString(): String {
        if (isZero()) {
            return "0"
        }
        val result = StringBuilder(8 * getDegree())
        for (degree in getDegree() downTo 0) {
            var coefficient = getCoefficient(degree)
            if (coefficient != 0) {
                if (coefficient < 0) {
                    if (degree == getDegree()) {
                        result.append("-")
                    } else {
                        result.append(" - ")
                    }
                    coefficient = -coefficient
                } else {
                    if (result.isNotEmpty()) {
                        result.append(" + ")
                    }
                }
                if (degree == 0 || coefficient != 1) {
                    val alphaPower = field.log(coefficient)
                    if (alphaPower == 0) {
                        result.append('1')
                    } else if (alphaPower == 1) {
                        result.append('a')
                    } else {
                        result.append("a^")
                        result.append(alphaPower)
                    }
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
