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

import io.github.yuroyami.kiteqr.JavaRandom
import io.github.yuroyami.kiteqr.common.reedsolomon.ReedSolomonTest

/**
 * @author Sean Owen
 */
abstract class AbstractErrorCorrectionTest {

  fun corrupt(received: IntArray, howMany: Int, random: JavaRandom) {
    ReedSolomonTest.corrupt(received, howMany, random, 929)
  }

  fun erase(received: IntArray, howMany: Int, random: JavaRandom): IntArray {
    val erased = BooleanArray(received.size)
    val erasures = IntArray(howMany)
    var erasureOffset = 0
    while (erasureOffset < howMany) {
      val location = random.nextInt(received.size)
      if (!erased[location]) {
        erased[location] = true
        received[location] = 0
        erasures[erasureOffset++] = location
      }
    }
    return erasures
  }

  fun getRandom(): JavaRandom {
    return JavaRandom(0xDEADBEEF.toInt())
  }

}
