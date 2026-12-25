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

package io.github.yuroyami.kiteqr.pdf417.decoder.ec

import io.github.yuroyami.kiteqr.ChecksumException
import kotlin.test.*

/**
 * @author Sean Owen
 */
class ErrorCorrectionTest : AbstractErrorCorrectionTest() {

  private val PDF417_TEST = intArrayOf(
      48, 901, 56, 141, 627, 856, 330, 69, 244, 900, 852, 169, 843, 895, 852, 895, 913, 154, 845, 778, 387, 89, 869,
      901, 219, 474, 543, 650, 169, 201, 9, 160, 35, 70, 900, 900, 900, 900, 900, 900, 900, 900, 900, 900, 900, 900,
      900, 900)
  private val PDF417_TEST_WITH_EC = intArrayOf(
      48, 901, 56, 141, 627, 856, 330, 69, 244, 900, 852, 169, 843, 895, 852, 895, 913, 154, 845, 778, 387, 89, 869,
      901, 219, 474, 543, 650, 169, 201, 9, 160, 35, 70, 900, 900, 900, 900, 900, 900, 900, 900, 900, 900, 900, 900,
      900, 900, 769, 843, 591, 910, 605, 206, 706, 917, 371, 469, 79, 718, 47, 777, 249, 262, 193, 620, 597, 477, 450,
      806, 908, 309, 153, 871, 686, 838, 185, 674, 68, 679, 691, 794, 497, 479, 234, 250, 496, 43, 347, 582, 882, 536,
      322, 317, 273, 194, 917, 237, 420, 859, 340, 115, 222, 808, 866, 836, 417, 121, 833, 459, 64, 159)
  private val ECC_BYTES = PDF417_TEST_WITH_EC.size - PDF417_TEST.size
  private val ERROR_LIMIT = ECC_BYTES
  private val MAX_ERRORS = ERROR_LIMIT / 2
  private val MAX_ERASURES = ERROR_LIMIT

  private val ec = ErrorCorrection()

  @Test
  fun testNoError() {
    val received = PDF417_TEST_WITH_EC.copyOf()
    // no errors
    checkDecode(received)
  }

  @Test
  fun testOneError() {
    val random = getRandom()
    for (i in 0 until PDF417_TEST_WITH_EC.size) {
      val received = PDF417_TEST_WITH_EC.copyOf()
      received[i] = random.nextInt(256)
      checkDecode(received)
    }
  }

  @Test
  fun testMaxErrors() {
    val random = getRandom()
    for (testIterations in 0 until 100) { // # iterations is kind of arbitrary
      val received = PDF417_TEST_WITH_EC.copyOf()
      corrupt(received, MAX_ERRORS, random)
      checkDecode(received)
    }
  }

  @Test
  fun testTooManyErrors() {
    val received = PDF417_TEST_WITH_EC.copyOf()
    val random = getRandom()
    corrupt(received, MAX_ERRORS + 1, random)
    try {
      checkDecode(received)
      fail("Should not have decoded")
    } catch (ce: ChecksumException) {
      // good
    }
  }

  @Test
  fun testOversizedReceived() {
    // A received array longer than the field would index past the exponent table
    // during erasure handling; it must be rejected instead of throwing AIOOBE.
    val received = IntArray(ModulusGF.PDF417_GF.getSize() + 1)
    PDF417_TEST_WITH_EC.copyInto(received, 0, 0, 0 + PDF417_TEST_WITH_EC.size)
    received[10] = (received[10] + 1) % ModulusGF.PDF417_GF.getSize() // force a non-zero syndrome
    try {
      ec.decode(received, ECC_BYTES, intArrayOf(0))
      fail("Should not have decoded")
    } catch (ce: ChecksumException) {
      // good
    }
  }

  private fun checkDecode(received: IntArray) {
    checkDecode(received, IntArray(0))
  }

  private fun checkDecode(received: IntArray, erasures: IntArray) {
    ec.decode(received, ECC_BYTES, erasures)
    for (i in 0 until PDF417_TEST.size) {
      assertEquals(received[i], PDF417_TEST[i])
    }
  }

}
