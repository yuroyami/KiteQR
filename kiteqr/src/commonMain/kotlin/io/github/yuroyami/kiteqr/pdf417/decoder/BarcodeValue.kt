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
// Ported to Kotlin for KiteQR from ZXing core/.../BarcodeValue.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.decoder

import io.github.yuroyami.kiteqr.pdf417.PDF417Common

/**
 * @author Guenther Grau
 */
class BarcodeValue {
  private val values: MutableMap<Int, Int> = HashMap()

  /**
   * Add an occurrence of a value
   */
  fun setValue(value: Int) {
    var confidence = values[value]
    if (confidence == null) {
      confidence = 0
    }
    confidence++
    values[value] = confidence
  }

  /**
   * Determines the maximum occurrence of a set value and returns all values which were set with this occurrence.
   * @return an array of int, containing the values with the highest occurrence, or null, if no value was set
   */
  fun getValue(): IntArray {
    var maxConfidence = -1
    val result: MutableCollection<Int> = ArrayList()
    for (entry in values.entries) {
      if (entry.value > maxConfidence) {
        maxConfidence = entry.value
        result.clear()
        result.add(entry.key)
      } else if (entry.value == maxConfidence) {
        result.add(entry.key)
      }
    }
    return PDF417Common.toIntArray(result)
  }

  fun getConfidence(value: Int): Int? {
    return values[value]
  }

}
