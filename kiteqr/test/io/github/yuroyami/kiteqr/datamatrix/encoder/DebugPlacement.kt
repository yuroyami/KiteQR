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

package io.github.yuroyami.kiteqr.datamatrix.encoder


/** The original extends DefaultPlacement, which is final here. */
internal class DebugPlacement(codewords: String, private val numcols: Int, private val numrows: Int) {

  private val placement = DefaultPlacement(codewords, numcols, numrows)

  fun place() {
    placement.place()
  }

  fun toBitFieldStringArray(): Array<String> {
    return Array(numrows) { row ->
      (0 until numcols).joinToString("") { col -> if (placement.getBit(col, row)) "1" else "0" }
    }
  }

}
