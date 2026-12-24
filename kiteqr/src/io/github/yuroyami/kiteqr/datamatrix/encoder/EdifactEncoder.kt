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
// Ported to Kotlin for KiteQR from ZXing core/.../EdifactEncoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.encoder

internal class EdifactEncoder : Encoder {

    override fun getEncodingMode(): Int {
        return HighLevelEncoder.EDIFACT_ENCODATION
    }

    override fun encode(context: EncoderContext) {
        //step F
        val buffer = StringBuilder()
        while (context.hasMoreCharacters()) {
            val c = context.getCurrentChar()
            encodeChar(c, buffer)
            context.pos++

            val count = buffer.length
            if (count >= 4) {
                context.writeCodewords(encodeToCodewords(buffer))
                buffer.deleteRange(0, 4)

                val newMode = HighLevelEncoder.lookAheadTest(context.getMessage(), context.pos, getEncodingMode(), context.gs1)
                if (newMode != getEncodingMode()) {
                    // Return to ASCII encodation, which will actually handle latch to new mode
                    context.signalEncoderChange(HighLevelEncoder.ASCII_ENCODATION)
                    break
                }
            }
        }
        buffer.append(31.toChar()) //Unlatch
        handleEOD(context, buffer)
    }

    companion object {
        /**
         * Handle "end of data" situations
         *
         * @param context the encoder context
         * @param buffer  the buffer with the remaining encoded characters
         */
        private fun handleEOD(context: EncoderContext, buffer: CharSequence) {
            try {
                val count = buffer.length
                if (count == 0) {
                    return //Already finished
                }
                if (count == 1) {
                    //Only an unlatch at the end
                    context.updateSymbolInfo()
                    var available = context.getSymbolInfo()!!.getDataCapacity() - context.getCodewordCount()
                    val remainingCodewords = getRemainingAsciiCodewordCount(context)
                    // The following two lines are a hack inspired by the 'fix' from https://sourceforge.net/p/barcode4j/svn/221/
                    if (remainingCodewords <= 2) {
                        if (remainingCodewords > available) {
                            context.updateSymbolInfo(context.getCodewordCount() + remainingCodewords)
                            available = context.getSymbolInfo()!!.getDataCapacity() - context.getCodewordCount()
                        }
                        if (remainingCodewords <= available && available <= 2) {
                            return //No unlatch
                        }
                    }
                }

                if (count > 4) {
                    throw IllegalStateException("Count must not exceed 4")
                }
                val restChars = count - 1
                val encoded = encodeToCodewords(buffer)
                val endOfSymbolReached = !context.hasMoreCharacters()
                var restInAscii = endOfSymbolReached && restChars <= 2

                if (restChars <= 2) {
                    context.updateSymbolInfo(context.getCodewordCount() + restChars)
                    val available = context.getSymbolInfo()!!.getDataCapacity() - context.getCodewordCount()
                    if (available >= 3) {
                        restInAscii = false
                        context.updateSymbolInfo(context.getCodewordCount() + encoded.length)
                        //available = context.symbolInfo.dataCapacity - context.getCodewordCount();
                    }
                }

                if (restInAscii) {
                    context.resetSymbolInfo()
                    context.pos -= restChars
                } else {
                    context.writeCodewords(encoded)
                }
            } finally {
                context.signalEncoderChange(HighLevelEncoder.ASCII_ENCODATION)
            }
        }

        /** @return how many ASCII codewords the remaining characters need; does not count far beyond 2 */
        private fun getRemainingAsciiCodewordCount(context: EncoderContext): Int {
            val msg = context.getMessage()
            val end = context.pos + context.getRemainingCharacters()
            var codewords = 0
            var i = context.pos
            while (i < end && codewords <= 2) {
                if (i + 1 < end && HighLevelEncoder.isDigit(msg[i]) && HighLevelEncoder.isDigit(msg[i + 1])) {
                    codewords++
                    i += 2
                } else {
                    codewords += if (HighLevelEncoder.isExtendedASCII(msg[i])) 2 else 1
                    i++
                }
            }
            return codewords
        }

        private fun encodeChar(c: Char, sb: StringBuilder) {
            if (c >= ' ' && c <= '?') {
                sb.append(c)
            } else if (c >= '@' && c <= '^') {
                sb.append((c.code - 64).toChar())
            } else {
                HighLevelEncoder.illegalCharacter(c)
            }
        }

        private fun encodeToCodewords(sb: CharSequence): String {
            val len = sb.length
            if (len == 0) {
                throw IllegalStateException("StringBuilder must not be empty")
            }
            val c1 = sb[0]
            val c2 = if (len >= 2) sb[1] else 0.toChar()
            val c3 = if (len >= 3) sb[2] else 0.toChar()
            val c4 = if (len >= 4) sb[3] else 0.toChar()

            val v = (c1.code shl 18) + (c2.code shl 12) + (c3.code shl 6) + c4.code
            val cw1 = ((v shr 16) and 255).toChar()
            val cw2 = ((v shr 8) and 255).toChar()
            val cw3 = (v and 255).toChar()
            val res = StringBuilder(3)
            res.append(cw1)
            if (len >= 2) {
                res.append(cw2)
            }
            if (len >= 3) {
                res.append(cw3)
            }
            return res.toString()
        }
    }

}
