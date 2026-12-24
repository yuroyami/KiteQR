/*
 * Copyright 2007 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../BookmarkDoCoMoResultParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

import io.github.yuroyami.kiteqr.Result

internal class BookmarkDoCoMoResultParser : AbstractDoCoMoResultParser() {

    override fun parse(result: Result): URIParsedResult? {
        val rawText = getMassagedText(result)
        if (!rawText.startsWith("MEBKM:")) {
            return null
        }
        val title = matchSingleDoCoMoPrefixedField("TITLE:", rawText, true)
        val rawUri = matchDoCoMoPrefixedField("URL:", rawText) ?: return null
        val uri = rawUri[0]!!.javaTrim()
        return if (URIResultParser.isBasicallyValidURI(uri)) URIResultParser.parsedUnlessMalicious(uri, title) else null
    }

}
