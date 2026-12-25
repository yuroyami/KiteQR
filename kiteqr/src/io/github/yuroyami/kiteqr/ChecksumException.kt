/*
 * Copyright 2007 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../ChecksumException.java (Apache-2.0).

package io.github.yuroyami.kiteqr

/**
 * Thrown when a barcode was successfully detected and decoded, but
 * was not returned because its checksum feature failed.
 *
 */
class ChecksumException : ReaderException {

    private constructor() : super()

    private constructor(cause: Throwable?) : super(cause)

    companion object {
        private val INSTANCE = ChecksumException()
        // Its stack trace is that of the first failure. See withOwnStackTrace().

        fun getChecksumInstance(): ChecksumException =
            if (ReaderException.isStackTrace) ChecksumException() else INSTANCE

        fun getChecksumInstance(cause: Throwable?): ChecksumException =
            if (ReaderException.isStackTrace) ChecksumException(cause) else INSTANCE

        internal fun unshared(e: ChecksumException): ChecksumException =
            if (e === INSTANCE) ChecksumException() else e
    }
}
