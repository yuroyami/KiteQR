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
// Ported to Kotlin for KiteQR from ZXing core/.../EncoderContext.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.encoder

import io.github.yuroyami.kiteqr.Dimension
import io.github.yuroyami.kiteqr.common.charset.KiteCharsets

internal class EncoderContext(msg: String) {

    private val msg: String
    private var shape: SymbolShapeHint
    private var minSize: Dimension? = null
    private var maxSize: Dimension? = null
    private val codewords: StringBuilder
    var pos: Int = 0
    private var newEncoding: Int
    private var symbolInfo: SymbolInfo? = null
    private var skipAtEnd: Int = 0

    /** Whether group separators are FNC1 characters */
    var gs1: Boolean = false

    init {
        //From this point on Strings are not Unicode anymore!
        val msgBinary = KiteCharsets.ISO_8859_1.encode(msg)
        val sb = StringBuilder(msgBinary.size)
        var i = 0
        val c = msgBinary.size
        while (i < c) {
            val ch = (msgBinary[i].toInt() and 0xff).toChar()
            if (ch == '?' && msg[i] != '?') {
                throw IllegalArgumentException("Message contains characters outside ISO-8859-1 encoding.")
            }
            sb.append(ch)
            i++
        }
        this.msg = sb.toString() //Not Unicode here!
        shape = SymbolShapeHint.FORCE_NONE
        this.codewords = StringBuilder(msg.length)
        newEncoding = -1
    }

    fun setSymbolShape(shape: SymbolShapeHint) {
        this.shape = shape
    }

    fun setSizeConstraints(minSize: Dimension?, maxSize: Dimension?) {
        this.minSize = minSize
        this.maxSize = maxSize
    }

    fun isFnc1(c: Char): Boolean {
        return gs1 && c == '\u001D'
    }

    fun getMessage(): String {
        return this.msg
    }

    fun setSkipAtEnd(count: Int) {
        this.skipAtEnd = count
    }

    fun getCurrentChar(): Char {
        return msg[pos]
    }

    fun getCurrent(): Char {
        return msg[pos]
    }

    fun getCodewords(): StringBuilder {
        return codewords
    }

    fun writeCodewords(codewords: String) {
        this.codewords.append(codewords)
    }

    fun writeCodeword(codeword: Char) {
        this.codewords.append(codeword)
    }

    fun getCodewordCount(): Int {
        return this.codewords.length
    }

    fun getNewEncoding(): Int {
        return newEncoding
    }

    fun signalEncoderChange(encoding: Int) {
        this.newEncoding = encoding
    }

    fun resetEncoderSignal() {
        this.newEncoding = -1
    }

    fun hasMoreCharacters(): Boolean {
        return pos < getTotalMessageCharCount()
    }

    private fun getTotalMessageCharCount(): Int {
        return msg.length - skipAtEnd
    }

    fun getRemainingCharacters(): Int {
        return getTotalMessageCharCount() - pos
    }

    fun getSymbolInfo(): SymbolInfo? {
        return symbolInfo
    }

    fun updateSymbolInfo() {
        updateSymbolInfo(getCodewordCount())
    }

    fun updateSymbolInfo(len: Int) {
        val si = this.symbolInfo
        if (si == null || len > si.getDataCapacity()) {
            this.symbolInfo = SymbolInfo.lookup(len, shape, minSize, maxSize, true)
        }
    }

    fun resetSymbolInfo() {
        this.symbolInfo = null
    }
}
