/*
 * Copyright 2009 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/oned/rss/DataCharacter.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss

/**
 * Encapsulates a since character value in an RSS barcode, including its checksum information.
 */
open class DataCharacter(private val value: Int, private val checksumPortion: Int) {

    fun getValue(): Int {
        return value
    }

    fun getChecksumPortion(): Int {
        return checksumPortion
    }

    override fun toString(): String {
        return "$value($checksumPortion)"
    }

    override fun equals(o: Any?): Boolean {
        if (o !is DataCharacter) {
            return false
        }
        val that = o
        return value == that.value && checksumPortion == that.checksumPortion
    }

    override fun hashCode(): Int {
        return value xor checksumPortion
    }

}
