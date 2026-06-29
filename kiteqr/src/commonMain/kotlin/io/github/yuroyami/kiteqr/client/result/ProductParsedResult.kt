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
// Ported to Kotlin for KiteQR from ZXing core/.../ProductParsedResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * Represents a parsed result that encodes a product by an identifier of some kind.
 *
 * @author dswitkin@google.com (Daniel Switkin)
 */
class ProductParsedResult internal constructor(
    private val productID: String,
    private val normalizedProductID: String
) : ParsedResult(ParsedResultType.PRODUCT) {

    internal constructor(productID: String) : this(productID, productID)

    fun getProductID(): String = productID

    fun getNormalizedProductID(): String = normalizedProductID

    override fun getDisplayResult(): String = productID

}
