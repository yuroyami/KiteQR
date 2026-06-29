/*
 * Copyright (C) 2010 ZXing authors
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

/*
 * These authors would like to acknowledge the Spanish Ministry of Industry,
 * Tourism and Trade, for the support in the project TSI020301-2008-2
 * "PIRAmIDE: Personalizable Interactions with Resources on AmI-enabled
 * Mobile Dynamic Environments", led by Treelogic
 * ( http://www.treelogic.com/ ):
 *
 *   http://www.piramidepse.com/
 */

// Ported to Kotlin for KiteQR from ZXing core/.../CurrentParsingState.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded.decoders

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 */
internal class CurrentParsingState {

  private var position: Int
  private var encoding: State

  private enum class State {
    NUMERIC,
    ALPHA,
    ISO_IEC_646
  }

  init {
    this.position = 0
    this.encoding = State.NUMERIC
  }

  fun getPosition(): Int {
    return position
  }

  fun setPosition(position: Int) {
    this.position = position
  }

  fun incrementPosition(delta: Int) {
    position += delta
  }

  fun isAlpha(): Boolean {
    return this.encoding == State.ALPHA
  }

  fun isNumeric(): Boolean {
    return this.encoding == State.NUMERIC
  }

  fun isIsoIec646(): Boolean {
    return this.encoding == State.ISO_IEC_646
  }

  fun setNumeric() {
    this.encoding = State.NUMERIC
  }

  fun setAlpha() {
    this.encoding = State.ALPHA
  }

  fun setIsoIec646() {
    this.encoding = State.ISO_IEC_646
  }
}
