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
// Ported to Kotlin for KiteQR from ZXing core/oned/rss/expanded/ExpandedPair.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded

import io.github.yuroyami.kiteqr.oned.rss.DataCharacter
import io.github.yuroyami.kiteqr.oned.rss.FinderPattern

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 */
class ExpandedPair(
    private val leftChar: DataCharacter?,
    private val rightChar: DataCharacter?,
    private val finderPattern: FinderPattern?
) {

    fun getLeftChar(): DataCharacter? {
        return this.leftChar
    }

    fun getRightChar(): DataCharacter? {
        return this.rightChar
    }

    fun getFinderPattern(): FinderPattern? {
        return this.finderPattern
    }

    fun mustBeLast(): Boolean {
        return this.rightChar == null
    }

    override fun toString(): String {
        return "[ $leftChar , $rightChar : " +
            (if (finderPattern == null) "null" else finderPattern.getValue()) + " ]"
    }

    override fun equals(o: Any?): Boolean {
        if (o !is ExpandedPair) {
            return false
        }
        val that = o
        return leftChar == that.leftChar &&
            rightChar == that.rightChar &&
            finderPattern == that.finderPattern
    }

    override fun hashCode(): Int {
        return (leftChar?.hashCode() ?: 0) xor (rightChar?.hashCode() ?: 0) xor (finderPattern?.hashCode() ?: 0)
    }

}
