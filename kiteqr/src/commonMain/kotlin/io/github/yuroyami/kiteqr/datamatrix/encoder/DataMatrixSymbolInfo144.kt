/*
 * Copyright 2006 Jeremias Maerki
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
// Ported to Kotlin for KiteQR from ZXing core/.../DataMatrixSymbolInfo144.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.encoder

internal class DataMatrixSymbolInfo144 :
    SymbolInfo(false, 1558, 620, 22, 22, 36, -1, 62) {

    override fun getInterleavedBlockCount(): Int {
        return 10
    }

    override fun getDataLengthForInterleavedBlock(index: Int): Int {
        return if (index <= 8) 156 else 155
    }

}
