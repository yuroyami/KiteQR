/*
 * Copyright 2009 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../multi/MultipleBarcodeReader.java (Apache-2.0).

package io.github.yuroyami.kiteqr.multi

import io.github.yuroyami.kiteqr.BinaryBitmap
import io.github.yuroyami.kiteqr.DecodeHintType
import io.github.yuroyami.kiteqr.NotFoundException
import io.github.yuroyami.kiteqr.ReaderException
import io.github.yuroyami.kiteqr.Result

/**
 * Implementation of this interface attempt to read several barcodes from one image.
 *
 * @see io.github.yuroyami.kiteqr.Reader
 */
interface MultipleBarcodeReader {

    /**
     * @return the codes that could be read, at least one
     * @throws NotFoundException if no code could be read
     */
    @Throws(ReaderException::class, IllegalArgumentException::class)
    fun decodeMultiple(image: BinaryBitmap): Array<Result>

    /**
     * @return the codes that could be read, at least one
     * @throws NotFoundException if no code could be read
     */
    @Throws(ReaderException::class, IllegalArgumentException::class)
    fun decodeMultiple(image: BinaryBitmap, hints: Map<DecodeHintType, *>?): Array<Result>
}
