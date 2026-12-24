/*
 * Copyright 2006-2007 Jeremias Maerki.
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
// Ported to Kotlin for KiteQR from ZXing core/.../ASCIIEncoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.encoder

internal class ASCIIEncoder : Encoder {

    override fun getEncodingMode(): Int {
        return HighLevelEncoder.ASCII_ENCODATION
    }

    override fun encode(context: EncoderContext) {
        //step B
        val n = HighLevelEncoder.determineConsecutiveDigitCount(context.getMessage(), context.pos)
        if (n >= 2) {
            context.writeCodeword(
                encodeASCIIDigits(
                    context.getMessage()[context.pos],
                    context.getMessage()[context.pos + 1]
                )
            )
            context.pos += 2
        } else {
            val c = context.getCurrentChar()
            val newMode = HighLevelEncoder.lookAheadTest(context.getMessage(), context.pos, getEncodingMode(), context.gs1)
            if (context.isFnc1(c) &&
                newMode != HighLevelEncoder.C40_ENCODATION && newMode != HighLevelEncoder.TEXT_ENCODATION
            ) {
                // The other modes have no FNC1
                context.writeCodeword(HighLevelEncoder.FNC1)
                context.pos++
            } else if (newMode != getEncodingMode()) {
                when (newMode) {
                    HighLevelEncoder.BASE256_ENCODATION -> {
                        context.writeCodeword(HighLevelEncoder.LATCH_TO_BASE256)
                        context.signalEncoderChange(HighLevelEncoder.BASE256_ENCODATION)
                        return
                    }
                    HighLevelEncoder.C40_ENCODATION -> {
                        context.writeCodeword(HighLevelEncoder.LATCH_TO_C40)
                        context.signalEncoderChange(HighLevelEncoder.C40_ENCODATION)
                        return
                    }
                    HighLevelEncoder.X12_ENCODATION -> {
                        context.writeCodeword(HighLevelEncoder.LATCH_TO_ANSIX12)
                        context.signalEncoderChange(HighLevelEncoder.X12_ENCODATION)
                    }
                    HighLevelEncoder.TEXT_ENCODATION -> {
                        context.writeCodeword(HighLevelEncoder.LATCH_TO_TEXT)
                        context.signalEncoderChange(HighLevelEncoder.TEXT_ENCODATION)
                    }
                    HighLevelEncoder.EDIFACT_ENCODATION -> {
                        context.writeCodeword(HighLevelEncoder.LATCH_TO_EDIFACT)
                        context.signalEncoderChange(HighLevelEncoder.EDIFACT_ENCODATION)
                    }
                    else -> throw IllegalStateException("Illegal mode: $newMode")
                }
            } else if (HighLevelEncoder.isExtendedASCII(c)) {
                context.writeCodeword(HighLevelEncoder.UPPER_SHIFT)
                context.writeCodeword((c.code - 128 + 1).toChar())
                context.pos++
            } else {
                context.writeCodeword((c.code + 1).toChar())
                context.pos++
            }
        }
    }

    companion object {
        private fun encodeASCIIDigits(digit1: Char, digit2: Char): Char {
            if (HighLevelEncoder.isDigit(digit1) && HighLevelEncoder.isDigit(digit2)) {
                val num = (digit1.code - 48) * 10 + (digit2.code - 48)
                return (num + 130).toChar()
            }
            throw IllegalArgumentException("not digits: $digit1$digit2")
        }
    }

}
