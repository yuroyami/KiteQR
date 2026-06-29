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
// Ported to Kotlin for KiteQR from ZXing core/pdf417/decoder/ec/ModulusGF.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.decoder.ec

import io.github.yuroyami.kiteqr.pdf417.PDF417Common

/**
 * <p>A field based on powers of a generator integer, modulo some modulus.</p>
 *
 * @author Sean Owen
 * @see io.github.yuroyami.kiteqr.common.reedsolomon.GenericGF
 */
internal class ModulusGF private constructor(modulus: Int, generator: Int) {

  private val expTable: IntArray
  private val logTable: IntArray
  private val zero: ModulusPoly
  private val one: ModulusPoly
  private val modulus: Int

  init {
    this.modulus = modulus
    expTable = IntArray(modulus)
    logTable = IntArray(modulus)
    var x = 1
    for (i in 0 until modulus) {
      expTable[i] = x
      x = (x * generator) % modulus
    }
    for (i in 0 until modulus - 1) {
      logTable[expTable[i]] = i
    }
    // logTable[0] == 0 but this should never be used
    zero = ModulusPoly(this, intArrayOf(0))
    one = ModulusPoly(this, intArrayOf(1))
  }


  fun getZero(): ModulusPoly {
    return zero
  }

  fun getOne(): ModulusPoly {
    return one
  }

  fun buildMonomial(degree: Int, coefficient: Int): ModulusPoly {
    if (degree < 0) {
      throw IllegalArgumentException()
    }
    if (coefficient == 0) {
      return zero
    }
    val coefficients = IntArray(degree + 1)
    coefficients[0] = coefficient
    return ModulusPoly(this, coefficients)
  }

  fun add(a: Int, b: Int): Int {
    return (a + b) % modulus
  }

  fun subtract(a: Int, b: Int): Int {
    return (modulus + a - b) % modulus
  }

  fun exp(a: Int): Int {
    return expTable[a]
  }

  fun log(a: Int): Int {
    if (a == 0) {
      throw IllegalArgumentException()
    }
    return logTable[a]
  }

  fun inverse(a: Int): Int {
    if (a == 0) {
      throw ArithmeticException()
    }
    return expTable[modulus - logTable[a] - 1]
  }

  fun multiply(a: Int, b: Int): Int {
    if (a == 0 || b == 0) {
      return 0
    }
    return expTable[(logTable[a] + logTable[b]) % (modulus - 1)]
  }

  fun getSize(): Int {
    return modulus
  }

  companion object {
    val PDF417_GF: ModulusGF = ModulusGF(PDF417Common.NUMBER_OF_CODEWORDS, 3)
  }

}
