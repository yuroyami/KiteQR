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

// Ported to Kotlin for KiteQR from ZXing core/.../FieldParser.java (Apache-2.0).

package io.github.yuroyami.kiteqr.oned.rss.expanded.decoders

import io.github.yuroyami.kiteqr.NotFoundException
import kotlin.math.min

/**
 * @author Pablo Orduña, University of Deusto (pablo.orduna@deusto.es)
 * @author Eduardo Castillejo, University of Deusto (eduardo.castillejo@deusto.es)
 */
internal object FieldParser {

  private val TWO_DIGIT_DATA_LENGTH = HashMap<String, DataLength>()
  private val THREE_DIGIT_DATA_LENGTH = HashMap<String, DataLength>()
  private val THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH = HashMap<String, DataLength>()
  private val FOUR_DIGIT_DATA_LENGTH = HashMap<String, DataLength>()

  init {
    TWO_DIGIT_DATA_LENGTH["00"] = DataLength.fixed(18)
    TWO_DIGIT_DATA_LENGTH["01"] = DataLength.fixed(14)
    TWO_DIGIT_DATA_LENGTH["02"] = DataLength.fixed(14)
    TWO_DIGIT_DATA_LENGTH["10"] = DataLength.variable(20)
    TWO_DIGIT_DATA_LENGTH["11"] = DataLength.fixed(6)
    TWO_DIGIT_DATA_LENGTH["12"] = DataLength.fixed(6)
    TWO_DIGIT_DATA_LENGTH["13"] = DataLength.fixed(6)
    TWO_DIGIT_DATA_LENGTH["15"] = DataLength.fixed(6)
    TWO_DIGIT_DATA_LENGTH["16"] = DataLength.fixed(6)
    TWO_DIGIT_DATA_LENGTH["17"] = DataLength.fixed(6)
    TWO_DIGIT_DATA_LENGTH["20"] = DataLength.fixed(2)
    TWO_DIGIT_DATA_LENGTH["21"] = DataLength.variable(20)
    TWO_DIGIT_DATA_LENGTH["22"] = DataLength.variable(29) // limited to 20 in latest versions of spec
    TWO_DIGIT_DATA_LENGTH["30"] = DataLength.variable(8)
    TWO_DIGIT_DATA_LENGTH["37"] = DataLength.variable(8)
    //internal company codes
    for (i in 90..99) {
      TWO_DIGIT_DATA_LENGTH[i.toString()] = DataLength.variable(30)
    }

    THREE_DIGIT_DATA_LENGTH["235"] = DataLength.variable(28)
    THREE_DIGIT_DATA_LENGTH["240"] = DataLength.variable(30)
    THREE_DIGIT_DATA_LENGTH["241"] = DataLength.variable(30)
    THREE_DIGIT_DATA_LENGTH["242"] = DataLength.variable(6)
    THREE_DIGIT_DATA_LENGTH["243"] = DataLength.variable(20)
    THREE_DIGIT_DATA_LENGTH["250"] = DataLength.variable(30)
    THREE_DIGIT_DATA_LENGTH["251"] = DataLength.variable(30)
    THREE_DIGIT_DATA_LENGTH["253"] = DataLength.variable(30)
    THREE_DIGIT_DATA_LENGTH["254"] = DataLength.variable(20)
    THREE_DIGIT_DATA_LENGTH["255"] = DataLength.variable(25)
    THREE_DIGIT_DATA_LENGTH["400"] = DataLength.variable(30)
    THREE_DIGIT_DATA_LENGTH["401"] = DataLength.variable(30)
    THREE_DIGIT_DATA_LENGTH["402"] = DataLength.fixed(17)
    THREE_DIGIT_DATA_LENGTH["403"] = DataLength.variable(30)
    THREE_DIGIT_DATA_LENGTH["410"] = DataLength.fixed(13)
    THREE_DIGIT_DATA_LENGTH["411"] = DataLength.fixed(13)
    THREE_DIGIT_DATA_LENGTH["412"] = DataLength.fixed(13)
    THREE_DIGIT_DATA_LENGTH["413"] = DataLength.fixed(13)
    THREE_DIGIT_DATA_LENGTH["414"] = DataLength.fixed(13)
    THREE_DIGIT_DATA_LENGTH["415"] = DataLength.fixed(13)
    THREE_DIGIT_DATA_LENGTH["416"] = DataLength.fixed(13)
    THREE_DIGIT_DATA_LENGTH["417"] = DataLength.fixed(13)
    THREE_DIGIT_DATA_LENGTH["420"] = DataLength.variable(20)
    THREE_DIGIT_DATA_LENGTH["421"] = DataLength.variable(15) // limited to 12 in latest versions of spec
    THREE_DIGIT_DATA_LENGTH["422"] = DataLength.fixed(3)
    THREE_DIGIT_DATA_LENGTH["423"] = DataLength.variable(15)
    THREE_DIGIT_DATA_LENGTH["424"] = DataLength.fixed(3)
    THREE_DIGIT_DATA_LENGTH["425"] = DataLength.variable(15)
    THREE_DIGIT_DATA_LENGTH["426"] = DataLength.fixed(3)
    THREE_DIGIT_DATA_LENGTH["427"] = DataLength.variable(3)
    THREE_DIGIT_DATA_LENGTH["710"] = DataLength.variable(20)
    THREE_DIGIT_DATA_LENGTH["711"] = DataLength.variable(20)
    THREE_DIGIT_DATA_LENGTH["712"] = DataLength.variable(20)
    THREE_DIGIT_DATA_LENGTH["713"] = DataLength.variable(20)
    THREE_DIGIT_DATA_LENGTH["714"] = DataLength.variable(20)
    THREE_DIGIT_DATA_LENGTH["715"] = DataLength.variable(20)

    for (i in 310..316) {
      THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH[i.toString()] = DataLength.fixed(6)
    }
    for (i in 320..337) {
      THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH[i.toString()] = DataLength.fixed(6)
    }
    for (i in 340..357) {
      THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH[i.toString()] = DataLength.fixed(6)
    }
    for (i in 360..369) {
      THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH[i.toString()] = DataLength.fixed(6)
    }
    THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH["390"] = DataLength.variable(15)
    THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH["391"] = DataLength.variable(18)
    THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH["392"] = DataLength.variable(15)
    THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH["393"] = DataLength.variable(18)
    THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH["394"] = DataLength.fixed(4)
    THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH["395"] = DataLength.fixed(6)
    THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH["703"] = DataLength.variable(30)
    THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH["723"] = DataLength.variable(30)

    FOUR_DIGIT_DATA_LENGTH["4300"] = DataLength.variable(35)
    FOUR_DIGIT_DATA_LENGTH["4301"] = DataLength.variable(35)
    FOUR_DIGIT_DATA_LENGTH["4302"] = DataLength.variable(70)
    FOUR_DIGIT_DATA_LENGTH["4303"] = DataLength.variable(70)
    FOUR_DIGIT_DATA_LENGTH["4304"] = DataLength.variable(70)
    FOUR_DIGIT_DATA_LENGTH["4305"] = DataLength.variable(70)
    FOUR_DIGIT_DATA_LENGTH["4306"] = DataLength.variable(70)
    FOUR_DIGIT_DATA_LENGTH["4307"] = DataLength.fixed(2)
    FOUR_DIGIT_DATA_LENGTH["4308"] = DataLength.variable(30)
    FOUR_DIGIT_DATA_LENGTH["4309"] = DataLength.fixed(20)
    FOUR_DIGIT_DATA_LENGTH["4310"] = DataLength.variable(35)
    FOUR_DIGIT_DATA_LENGTH["4311"] = DataLength.variable(35)
    FOUR_DIGIT_DATA_LENGTH["4312"] = DataLength.variable(70)
    FOUR_DIGIT_DATA_LENGTH["4313"] = DataLength.variable(70)
    FOUR_DIGIT_DATA_LENGTH["4314"] = DataLength.variable(70)
    FOUR_DIGIT_DATA_LENGTH["4315"] = DataLength.variable(70)
    FOUR_DIGIT_DATA_LENGTH["4316"] = DataLength.variable(70)
    FOUR_DIGIT_DATA_LENGTH["4317"] = DataLength.fixed(2)
    FOUR_DIGIT_DATA_LENGTH["4318"] = DataLength.variable(20)
    FOUR_DIGIT_DATA_LENGTH["4319"] = DataLength.variable(30)
    FOUR_DIGIT_DATA_LENGTH["4320"] = DataLength.variable(35)
    FOUR_DIGIT_DATA_LENGTH["4321"] = DataLength.fixed(1)
    FOUR_DIGIT_DATA_LENGTH["4322"] = DataLength.fixed(1)
    FOUR_DIGIT_DATA_LENGTH["4323"] = DataLength.fixed(1)
    FOUR_DIGIT_DATA_LENGTH["4324"] = DataLength.fixed(10)
    FOUR_DIGIT_DATA_LENGTH["4325"] = DataLength.fixed(10)
    FOUR_DIGIT_DATA_LENGTH["4326"] = DataLength.fixed(6)
    FOUR_DIGIT_DATA_LENGTH["7001"] = DataLength.fixed(13)
    FOUR_DIGIT_DATA_LENGTH["7002"] = DataLength.variable(30)
    FOUR_DIGIT_DATA_LENGTH["7003"] = DataLength.fixed(10)
    FOUR_DIGIT_DATA_LENGTH["7004"] = DataLength.variable(4)
    FOUR_DIGIT_DATA_LENGTH["7005"] = DataLength.variable(12)
    FOUR_DIGIT_DATA_LENGTH["7006"] = DataLength.fixed(6)
    FOUR_DIGIT_DATA_LENGTH["7007"] = DataLength.variable(12)
    FOUR_DIGIT_DATA_LENGTH["7008"] = DataLength.variable(3)
    FOUR_DIGIT_DATA_LENGTH["7009"] = DataLength.variable(10)
    FOUR_DIGIT_DATA_LENGTH["7010"] = DataLength.variable(2)
    FOUR_DIGIT_DATA_LENGTH["7011"] = DataLength.variable(10)
    FOUR_DIGIT_DATA_LENGTH["7020"] = DataLength.variable(20)
    FOUR_DIGIT_DATA_LENGTH["7021"] = DataLength.variable(20)
    FOUR_DIGIT_DATA_LENGTH["7022"] = DataLength.variable(20)
    FOUR_DIGIT_DATA_LENGTH["7023"] = DataLength.variable(30)
    FOUR_DIGIT_DATA_LENGTH["7040"] = DataLength.fixed(4)
    FOUR_DIGIT_DATA_LENGTH["7240"] = DataLength.variable(20)
    FOUR_DIGIT_DATA_LENGTH["8001"] = DataLength.fixed(14)
    FOUR_DIGIT_DATA_LENGTH["8002"] = DataLength.variable(20)
    FOUR_DIGIT_DATA_LENGTH["8003"] = DataLength.variable(30)
    FOUR_DIGIT_DATA_LENGTH["8004"] = DataLength.variable(30)
    FOUR_DIGIT_DATA_LENGTH["8005"] = DataLength.fixed(6)
    FOUR_DIGIT_DATA_LENGTH["8006"] = DataLength.fixed(18)
    FOUR_DIGIT_DATA_LENGTH["8007"] = DataLength.variable(34)
    FOUR_DIGIT_DATA_LENGTH["8008"] = DataLength.variable(12)
    FOUR_DIGIT_DATA_LENGTH["8009"] = DataLength.variable(50)
    FOUR_DIGIT_DATA_LENGTH["8010"] = DataLength.variable(30)
    FOUR_DIGIT_DATA_LENGTH["8011"] = DataLength.variable(12)
    FOUR_DIGIT_DATA_LENGTH["8012"] = DataLength.variable(20)
    FOUR_DIGIT_DATA_LENGTH["8013"] = DataLength.variable(25)
    FOUR_DIGIT_DATA_LENGTH["8017"] = DataLength.fixed(18)
    FOUR_DIGIT_DATA_LENGTH["8018"] = DataLength.fixed(18)
    FOUR_DIGIT_DATA_LENGTH["8019"] = DataLength.variable(10)
    FOUR_DIGIT_DATA_LENGTH["8020"] = DataLength.variable(25)
    FOUR_DIGIT_DATA_LENGTH["8026"] = DataLength.fixed(18)
    FOUR_DIGIT_DATA_LENGTH["8100"] = DataLength.fixed(6) // removed from latest versions of spec
    FOUR_DIGIT_DATA_LENGTH["8101"] = DataLength.fixed(10) // removed from latest versions of spec
    FOUR_DIGIT_DATA_LENGTH["8102"] = DataLength.fixed(2) // removed from latest versions of spec
    FOUR_DIGIT_DATA_LENGTH["8110"] = DataLength.variable(70)
    FOUR_DIGIT_DATA_LENGTH["8111"] = DataLength.fixed(4)
    FOUR_DIGIT_DATA_LENGTH["8112"] = DataLength.variable(70)
    FOUR_DIGIT_DATA_LENGTH["8200"] = DataLength.variable(70)
  }

  @Throws(NotFoundException::class)
  fun parseFieldsInGeneralPurpose(rawInformation: String): String? {
    if (rawInformation.isEmpty()) {
      return null
    }

    // Processing 2-digit AIs

    if (rawInformation.length < 2) {
      throw NotFoundException.getNotFoundInstance()
    }

    val twoDigitDataLength = TWO_DIGIT_DATA_LENGTH[rawInformation.substring(0, 2)]
    if (twoDigitDataLength != null) {
      if (twoDigitDataLength.variable) {
        return processVariableAI(2, twoDigitDataLength.length, rawInformation)
      }
      return processFixedAI(2, twoDigitDataLength.length, rawInformation)
    }

    if (rawInformation.length < 3) {
      throw NotFoundException.getNotFoundInstance()
    }

    val firstThreeDigits = rawInformation.substring(0, 3)
    val threeDigitDataLength = THREE_DIGIT_DATA_LENGTH[firstThreeDigits]
    if (threeDigitDataLength != null) {
      if (threeDigitDataLength.variable) {
        return processVariableAI(3, threeDigitDataLength.length, rawInformation)
      }
      return processFixedAI(3, threeDigitDataLength.length, rawInformation)
    }

    if (rawInformation.length < 4) {
      throw NotFoundException.getNotFoundInstance()
    }

    val threeDigitPlusDigitDataLength = THREE_DIGIT_PLUS_DIGIT_DATA_LENGTH[firstThreeDigits]
    if (threeDigitPlusDigitDataLength != null) {
      if (threeDigitPlusDigitDataLength.variable) {
        return processVariableAI(4, threeDigitPlusDigitDataLength.length, rawInformation)
      }
      return processFixedAI(4, threeDigitPlusDigitDataLength.length, rawInformation)
    }

    val firstFourDigitLength = FOUR_DIGIT_DATA_LENGTH[rawInformation.substring(0, 4)]
    if (firstFourDigitLength != null) {
      if (firstFourDigitLength.variable) {
        return processVariableAI(4, firstFourDigitLength.length, rawInformation)
      }
      return processFixedAI(4, firstFourDigitLength.length, rawInformation)
    }

    throw NotFoundException.getNotFoundInstance()
  }

  @Throws(NotFoundException::class)
  private fun processFixedAI(aiSize: Int, fieldSize: Int, rawInformation: String): String {
    if (rawInformation.length < aiSize) {
      throw NotFoundException.getNotFoundInstance()
    }

    val ai = rawInformation.substring(0, aiSize)

    if (rawInformation.length < aiSize + fieldSize) {
      throw NotFoundException.getNotFoundInstance()
    }

    val field = rawInformation.substring(aiSize, aiSize + fieldSize)
    val remaining = rawInformation.substring(aiSize + fieldSize)
    val result = "($ai)$field"
    val parsedAI = parseFieldsInGeneralPurpose(remaining)
    return if (parsedAI == null) result else result + parsedAI
  }

  @Throws(NotFoundException::class)
  private fun processVariableAI(aiSize: Int, variableFieldSize: Int, rawInformation: String): String {
    val ai = rawInformation.substring(0, aiSize)
    val maxSize = min(rawInformation.length, aiSize + variableFieldSize)
    val field = rawInformation.substring(aiSize, maxSize)
    val remaining = rawInformation.substring(maxSize)
    val result = "($ai)$field"
    val parsedAI = parseFieldsInGeneralPurpose(remaining)
    return if (parsedAI == null) result else result + parsedAI
  }

  private class DataLength private constructor(val variable: Boolean, val length: Int) {

    companion object {
      fun fixed(length: Int): DataLength {
        return DataLength(false, length)
      }

      fun variable(length: Int): DataLength {
        return DataLength(true, length)
      }
    }

  }

}
