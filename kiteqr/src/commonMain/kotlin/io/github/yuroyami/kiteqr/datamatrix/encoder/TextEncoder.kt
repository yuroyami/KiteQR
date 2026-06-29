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
// Ported to Kotlin for KiteQR from ZXing core/.../TextEncoder.java (Apache-2.0).

package io.github.yuroyami.kiteqr.datamatrix.encoder

internal class TextEncoder : C40Encoder() {

    override fun getEncodingMode(): Int {
        return HighLevelEncoder.TEXT_ENCODATION
    }

    override fun encodeChar(c: Char, sb: StringBuilder): Int {
        if (c == ' ') {
            sb.append(3.toChar())
            return 1
        }
        if (c >= '0' && c <= '9') {
            sb.append((c.code - 48 + 4).toChar())
            return 1
        }
        if (c >= 'a' && c <= 'z') {
            sb.append((c.code - 97 + 14).toChar())
            return 1
        }
        if (c < ' ') {
            sb.append(0.toChar()) //Shift 1 Set
            sb.append(c)
            return 2
        }
        if (c <= '/') {
            sb.append(1.toChar()) //Shift 2 Set
            sb.append((c.code - 33).toChar())
            return 2
        }
        if (c <= '@') {
            sb.append(1.toChar()) //Shift 2 Set
            sb.append((c.code - 58 + 15).toChar())
            return 2
        }
        if (c >= '[' && c <= '_') {
            sb.append(1.toChar()) //Shift 2 Set
            sb.append((c.code - 91 + 22).toChar())
            return 2
        }
        if (c == '`') {
            sb.append(2.toChar()) //Shift 3 Set
            sb.append(0.toChar()) // '`' - 96 == 0
            return 2
        }
        if (c <= 'Z') {
            sb.append(2.toChar()) //Shift 3 Set
            sb.append((c.code - 65 + 1).toChar())
            return 2
        }
        if (c.code <= 127) {
            sb.append(2.toChar()) //Shift 3 Set
            sb.append((c.code - 123 + 27).toChar())
            return 2
        }
        sb.append(1.toChar()) //Shift 2, Upper Shift
        sb.append(0x1e.toChar())
        var len = 2
        len += encodeChar((c.code - 128).toChar(), sb)
        return len
    }

}
