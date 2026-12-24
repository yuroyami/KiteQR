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
// Ported to Kotlin for KiteQR from ZXing core/.../Base256Encoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.encoder

internal class Base256Encoder : Encoder {

    override fun getEncodingMode(): Int {
        return HighLevelEncoder.BASE256_ENCODATION
    }

    override fun encode(context: EncoderContext) {
        val buffer = StringBuilder()
        buffer.append('\u0000') //Initialize length field
        while (context.hasMoreCharacters()) {
            val c = context.getCurrentChar()
            if (context.isFnc1(c)) {
                // Base 256 has no FNC1, ASCII does
                context.signalEncoderChange(HighLevelEncoder.ASCII_ENCODATION)
                break
            }
            buffer.append(c)

            context.pos++

            val newMode = HighLevelEncoder.lookAheadTest(context.getMessage(), context.pos, getEncodingMode(), context.gs1)
            if (newMode != getEncodingMode()) {
                // Return to ASCII encodation, which will actually handle latch to new mode
                context.signalEncoderChange(HighLevelEncoder.ASCII_ENCODATION)
                break
            }
        }
        val dataCount = buffer.length - 1
        val lengthFieldSize = 1
        val currentSize = context.getCodewordCount() + dataCount + lengthFieldSize
        context.updateSymbolInfo(currentSize)
        val mustPad = (context.getSymbolInfo()!!.getDataCapacity() - currentSize) > 0
        if (context.hasMoreCharacters() || mustPad) {
            if (dataCount <= 249) {
                buffer.set(0,dataCount.toChar())
            } else if (dataCount <= 1555) {
                buffer.set(0,((dataCount / 250) + 249).toChar())
                buffer.insert(1, (dataCount % 250).toChar())
            } else {
                throw IllegalStateException(
                    "Message length not in valid ranges: $dataCount"
                )
            }
        }
        var i = 0
        val c = buffer.length
        while (i < c) {
            context.writeCodeword(
                randomize255State(
                    buffer[i], context.getCodewordCount() + 1
                )
            )
            i++
        }
    }

    companion object {
        private fun randomize255State(ch: Char, codewordPosition: Int): Char {
            val pseudoRandom = ((149 * codewordPosition) % 255) + 1
            val tempVariable = ch.code + pseudoRandom
            return if (tempVariable <= 255) {
                tempVariable.toChar()
            } else {
                (tempVariable - 256).toChar()
            }
        }
    }

}
