/*
 * Copyright 2014 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../VINParsedResult.java (Apache-2.0).

package io.github.yuroyami.kiteqr.client.result

/**
 * Represents a parsed result that encodes a Vehicle Identification Number (VIN).
 */
class VINParsedResult(
    private val vin: String,
    private val worldManufacturerID: String,
    private val vehicleDescriptorSection: String,
    private val vehicleIdentifierSection: String,
    private val countryCode: String?,
    private val vehicleAttributes: String,
    private val modelYear: Int,
    private val plantCode: Char,
    private val sequentialNumber: String
) : ParsedResult(ParsedResultType.VIN) {

    fun getVIN(): String = vin

    fun getWorldManufacturerID(): String = worldManufacturerID

    fun getVehicleDescriptorSection(): String = vehicleDescriptorSection

    fun getVehicleIdentifierSection(): String = vehicleIdentifierSection

    fun getCountryCode(): String? = countryCode

    fun getVehicleAttributes(): String = vehicleAttributes

    fun getModelYear(): Int = modelYear

    fun getPlantCode(): Char = plantCode

    fun getSequentialNumber(): String = sequentialNumber

    override fun getDisplayResult(): String {
        val result = StringBuilder(50)
        result.append(worldManufacturerID).append(' ')
        result.append(vehicleDescriptorSection).append(' ')
        result.append(vehicleIdentifierSection).append('\n')
        if (countryCode != null) {
            result.append(countryCode).append(' ')
        }
        result.append(modelYear).append(' ')
        result.append(plantCode).append(' ')
        result.append(sequentialNumber).append('\n')
        return result.toString()
    }

}
