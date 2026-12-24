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
// Ported to Kotlin for KiteQR from ZXing core/.../X12Encoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.encoder

internal class X12Encoder : C40Encoder() {

    override fun getEncodingMode(): Int {
        return HighLevelEncoder.X12_ENCODATION
    }

    override fun encode(context: EncoderContext) {
        //step C
        val buffer = StringBuilder()
        while (context.hasMoreCharacters()) {
            val c = context.getCurrentChar()
            context.pos++

            encodeChar(c, buffer)

            val count = buffer.length
            if ((count % 3) == 0) {
                writeNextTriplet(context, buffer)

                val newMode = HighLevelEncoder.lookAheadTest(context.getMessage(), context.pos, getEncodingMode(), context.gs1)
                if (newMode != getEncodingMode()) {
                    // Return to ASCII encodation, which will actually handle latch to new mode
                    context.signalEncoderChange(HighLevelEncoder.ASCII_ENCODATION)
                    break
                }
            }
        }
        handleEOD(context, buffer)
    }

    override fun encodeChar(c: Char, sb: StringBuilder): Int {
        when (c) {
            '\r' -> sb.append(0.toChar())
            '*' -> sb.append(1.toChar())
            '>' -> sb.append(2.toChar())
            ' ' -> sb.append(3.toChar())
            else -> {
                if (c >= '0' && c <= '9') {
                    sb.append((c.code - 48 + 4).toChar())
                } else if (c >= 'A' && c <= 'Z') {
                    sb.append((c.code - 65 + 14).toChar())
                } else {
                    HighLevelEncoder.illegalCharacter(c)
                }
            }
        }
        return 1
    }

    override fun handleEOD(context: EncoderContext, buffer: StringBuilder) {
        context.updateSymbolInfo()
        val available = context.getSymbolInfo()!!.getDataCapacity() - context.getCodewordCount()
        val count = buffer.length
        context.pos -= count
        if (context.getRemainingCharacters() > 1 || available > 1 ||
            context.getRemainingCharacters() != available
        ) {
            context.writeCodeword(HighLevelEncoder.X12_UNLATCH)
        }
        if (context.getNewEncoding() < 0) {
            context.signalEncoderChange(HighLevelEncoder.ASCII_ENCODATION)
        }
    }
}
