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
// Ported to Kotlin for KiteQR from ZXing core/.../EANManufacturerOrgSupport.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned

/**
 * Records EAN prefix to GS1 Member Organization, where the member organization
 * correlates strongly with a country. This is an imperfect means of identifying
 * a country of origin by EAN-13 barcode value. See
 * <a href="http://en.wikipedia.org/wiki/List_of_GS1_country_codes">
 * http://en.wikipedia.org/wiki/List_of_GS1_country_codes</a>.
 *
 * @author Sean Owen
 */
internal class EANManufacturerOrgSupport {

    private val ranges: MutableList<IntArray> = ArrayList()
    private val countryIdentifiers: MutableList<String> = ArrayList()

    fun lookupCountryIdentifier(productCode: String): String? {
        initIfNeeded()
        val prefix = productCode.substring(0, 3).toInt()
        val max = ranges.size
        for (i in 0 until max) {
            val range = ranges[i]
            val start = range[0]
            if (prefix < start) {
                return null
            }
            val end = if (range.size == 1) start else range[1]
            if (prefix <= end) {
                return countryIdentifiers[i]
            }
        }
        return null
    }

    private fun add(range: IntArray, id: String) {
        ranges.add(range)
        countryIdentifiers.add(id)
    }

    private fun initIfNeeded() {
        if (ranges.isNotEmpty()) {
            return
        }
        add(intArrayOf(0, 19), "US/CA")
        add(intArrayOf(30, 39), "US")
        add(intArrayOf(60, 139), "US/CA")
        add(intArrayOf(300, 379), "FR")
        add(intArrayOf(380), "BG")
        add(intArrayOf(383), "SI")
        add(intArrayOf(385), "HR")
        add(intArrayOf(387), "BA")
        add(intArrayOf(400, 440), "DE")
        add(intArrayOf(450, 459), "JP")
        add(intArrayOf(460, 469), "RU")
        add(intArrayOf(471), "TW")
        add(intArrayOf(474), "EE")
        add(intArrayOf(475), "LV")
        add(intArrayOf(476), "AZ")
        add(intArrayOf(477), "LT")
        add(intArrayOf(478), "UZ")
        add(intArrayOf(479), "LK")
        add(intArrayOf(480), "PH")
        add(intArrayOf(481), "BY")
        add(intArrayOf(482), "UA")
        add(intArrayOf(484), "MD")
        add(intArrayOf(485), "AM")
        add(intArrayOf(486), "GE")
        add(intArrayOf(487), "KZ")
        add(intArrayOf(489), "HK")
        add(intArrayOf(490, 499), "JP")
        add(intArrayOf(500, 509), "GB")
        add(intArrayOf(520), "GR")
        add(intArrayOf(528), "LB")
        add(intArrayOf(529), "CY")
        add(intArrayOf(531), "MK")
        add(intArrayOf(535), "MT")
        add(intArrayOf(539), "IE")
        add(intArrayOf(540, 549), "BE/LU")
        add(intArrayOf(560), "PT")
        add(intArrayOf(569), "IS")
        add(intArrayOf(570, 579), "DK")
        add(intArrayOf(590), "PL")
        add(intArrayOf(594), "RO")
        add(intArrayOf(599), "HU")
        add(intArrayOf(600, 601), "ZA")
        add(intArrayOf(603), "GH")
        add(intArrayOf(608), "BH")
        add(intArrayOf(609), "MU")
        add(intArrayOf(611), "MA")
        add(intArrayOf(613), "DZ")
        add(intArrayOf(616), "KE")
        add(intArrayOf(618), "CI")
        add(intArrayOf(619), "TN")
        add(intArrayOf(621), "SY")
        add(intArrayOf(622), "EG")
        add(intArrayOf(624), "LY")
        add(intArrayOf(625), "JO")
        add(intArrayOf(626), "IR")
        add(intArrayOf(627), "KW")
        add(intArrayOf(628), "SA")
        add(intArrayOf(629), "AE")
        add(intArrayOf(640, 649), "FI")
        add(intArrayOf(690, 695), "CN")
        add(intArrayOf(700, 709), "NO")
        add(intArrayOf(729), "IL")
        add(intArrayOf(730, 739), "SE")
        add(intArrayOf(740), "GT")
        add(intArrayOf(741), "SV")
        add(intArrayOf(742), "HN")
        add(intArrayOf(743), "NI")
        add(intArrayOf(744), "CR")
        add(intArrayOf(745), "PA")
        add(intArrayOf(746), "DO")
        add(intArrayOf(750), "MX")
        add(intArrayOf(754, 755), "CA")
        add(intArrayOf(759), "VE")
        add(intArrayOf(760, 769), "CH")
        add(intArrayOf(770), "CO")
        add(intArrayOf(773), "UY")
        add(intArrayOf(775), "PE")
        add(intArrayOf(777), "BO")
        add(intArrayOf(779), "AR")
        add(intArrayOf(780), "CL")
        add(intArrayOf(784), "PY")
        add(intArrayOf(785), "PE")
        add(intArrayOf(786), "EC")
        add(intArrayOf(789, 790), "BR")
        add(intArrayOf(800, 839), "IT")
        add(intArrayOf(840, 849), "ES")
        add(intArrayOf(850), "CU")
        add(intArrayOf(858), "SK")
        add(intArrayOf(859), "CZ")
        add(intArrayOf(860), "YU")
        add(intArrayOf(865), "MN")
        add(intArrayOf(867), "KP")
        add(intArrayOf(868, 869), "TR")
        add(intArrayOf(870, 879), "NL")
        add(intArrayOf(880), "KR")
        add(intArrayOf(885), "TH")
        add(intArrayOf(888), "SG")
        add(intArrayOf(890), "IN")
        add(intArrayOf(893), "VN")
        add(intArrayOf(896), "PK")
        add(intArrayOf(899), "ID")
        add(intArrayOf(900, 919), "AT")
        add(intArrayOf(930, 939), "AU")
        add(intArrayOf(940, 949), "AZ")
        add(intArrayOf(955), "MY")
        add(intArrayOf(958), "MO")
    }
}
