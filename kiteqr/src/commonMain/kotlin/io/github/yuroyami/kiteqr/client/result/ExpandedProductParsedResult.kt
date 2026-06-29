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
// Ported to Kotlin for KiteQR from ZXing core/.../ExpandedProductParsedResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * Represents a parsed result that encodes extended product information as encoded
 * by the RSS format, like weight, price, dates, etc.
 *
 * @author Antonio Manuel Benjumea Conde, Servinform, S.A.
 * @author Agustín Delgado, Servinform, S.A.
 */
class ExpandedProductParsedResult(
    private val rawText: String?,
    private val productID: String?,
    private val sscc: String?,
    private val lotNumber: String?,
    private val productionDate: String?,
    private val packagingDate: String?,
    private val bestBeforeDate: String?,
    private val expirationDate: String?,
    private val weight: String?,
    private val weightType: String?,
    private val weightIncrement: String?,
    private val price: String?,
    private val priceIncrement: String?,
    private val priceCurrency: String?,
    // For AIS that not exist in this object
    private val uncommonAIs: Map<String, String>?
) : ParsedResult(ParsedResultType.PRODUCT) {

    companion object {
        const val KILOGRAM: String = "KG"
        const val POUND: String = "LB"
    }

    override fun equals(other: Any?): Boolean {
        if (other !is ExpandedProductParsedResult) {
            return false
        }

        return productID == other.productID &&
            sscc == other.sscc &&
            lotNumber == other.lotNumber &&
            productionDate == other.productionDate &&
            bestBeforeDate == other.bestBeforeDate &&
            expirationDate == other.expirationDate &&
            weight == other.weight &&
            weightType == other.weightType &&
            weightIncrement == other.weightIncrement &&
            price == other.price &&
            priceIncrement == other.priceIncrement &&
            priceCurrency == other.priceCurrency &&
            uncommonAIs == other.uncommonAIs
    }

    override fun hashCode(): Int {
        var hash = productID.hashCode()
        hash = hash xor sscc.hashCode()
        hash = hash xor lotNumber.hashCode()
        hash = hash xor productionDate.hashCode()
        hash = hash xor bestBeforeDate.hashCode()
        hash = hash xor expirationDate.hashCode()
        hash = hash xor weight.hashCode()
        hash = hash xor weightType.hashCode()
        hash = hash xor weightIncrement.hashCode()
        hash = hash xor price.hashCode()
        hash = hash xor priceIncrement.hashCode()
        hash = hash xor priceCurrency.hashCode()
        hash = hash xor uncommonAIs.hashCode()
        return hash
    }

    fun getRawText(): String? = rawText

    fun getProductID(): String? = productID

    fun getSscc(): String? = sscc

    fun getLotNumber(): String? = lotNumber

    fun getProductionDate(): String? = productionDate

    fun getPackagingDate(): String? = packagingDate

    fun getBestBeforeDate(): String? = bestBeforeDate

    fun getExpirationDate(): String? = expirationDate

    fun getWeight(): String? = weight

    fun getWeightType(): String? = weightType

    fun getWeightIncrement(): String? = weightIncrement

    fun getPrice(): String? = price

    fun getPriceIncrement(): String? = priceIncrement

    fun getPriceCurrency(): String? = priceCurrency

    fun getUncommonAIs(): Map<String, String>? = uncommonAIs

    override fun getDisplayResult(): String = rawText.toString()

}
