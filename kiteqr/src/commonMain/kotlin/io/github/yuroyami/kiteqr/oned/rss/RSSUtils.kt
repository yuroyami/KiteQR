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
// Ported to Kotlin for KiteQR from ZXing core/oned/rss/RSSUtils.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss

/** Adapted from listings in ISO/IEC 24724 Appendix B and Appendix G. */
object RSSUtils {

    fun getRSSvalue(widths: IntArray, maxWidth: Int, noNarrow: Boolean): Int {
        var n = 0
        for (width in widths) {
            n += width
        }
        var `val` = 0
        var narrowMask = 0
        val elements = widths.size
        var elmWidth: Int
        for (bar in 0 until elements - 1) {
            elmWidth = 1
            narrowMask = narrowMask or (1 shl bar)
            while (elmWidth < widths[bar]) {
                var subVal = combins(n - elmWidth - 1, elements - bar - 2)
                if (noNarrow && (narrowMask == 0) &&
                    (n - elmWidth - (elements - bar - 1) >= elements - bar - 1)) {
                    subVal -= combins(n - elmWidth - (elements - bar),
                        elements - bar - 2)
                }
                if (elements - bar - 1 > 1) {
                    var lessVal = 0
                    var mxwElement = n - elmWidth - (elements - bar - 2)
                    while (mxwElement > maxWidth) {
                        lessVal += combins(n - elmWidth - mxwElement - 1,
                            elements - bar - 3)
                        mxwElement--
                    }
                    subVal -= lessVal * (elements - 1 - bar)
                } else if (n - elmWidth > maxWidth) {
                    subVal--
                }
                `val` += subVal
                elmWidth++
                narrowMask = narrowMask and (1 shl bar).inv()
            }
            n -= elmWidth
        }
        return `val`
    }

    private fun combins(n: Int, r: Int): Int {
        val maxDenom: Int
        val minDenom: Int
        if (n - r > r) {
            minDenom = r
            maxDenom = n - r
        } else {
            minDenom = n - r
            maxDenom = r
        }
        var `val` = 1
        var j = 1
        var i = n
        while (i > maxDenom) {
            `val` *= i
            if (j <= minDenom) {
                `val` /= j
                j++
            }
            i--
        }
        while (j <= minDenom) {
            `val` /= j
            j++
        }
        return `val`
    }

}
