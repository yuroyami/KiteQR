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
// Ported to Kotlin for KiteQR from ZXing core/.../ReaderException.java (Apache-2.0).

package io.github.yuroyami.kiteqr

/**
 * The general exception class throw when something goes wrong during decoding of a barcode.
 * This includes, but is not limited to, failing checksums / error correction algorithms, being
 * unable to locate finder timing patterns, and so on.
 *
 * ZXing's class is a checked exception. This one is not, because Java could not catch it otherwise.
 *
 */
abstract class ReaderException : RuntimeException {

    protected constructor() : super()

    protected constructor(cause: Throwable?) : super(cause)

    companion object {
        // disable stack traces when not running inside test units.
        // In common Kotlin there is no surefire system property to consult, so this defaults
        // to false (matching the non-test JVM default) and may be toggled via setStackTrace().
        var isStackTrace: Boolean = false
            private set

        /**
         * For testing only. Controls whether library exception classes return shared singleton
         * instances (false) or freshly constructed ones (true).
         * Defaults to false.
         *
         * @param enabled if true, factory methods construct new instances
         * @since 3.5.0
         */
        fun setStackTrace(enabled: Boolean) {
            isStackTrace = enabled
        }
    }
}

/**
 * Runs [block] for a public read function. The library throws shared instances, because one read can
 * fail thousands of times inside, and their stack trace is that of the first failure in the process.
 * The exception that leaves the library is a new one, with the stack trace of this call.
 */
internal inline fun <T> withOwnStackTrace(block: () -> T): T {
    try {
        return block()
    } catch (e: ReaderException) {
        throw e.withOwnStackTrace()
    }
}

/** A new exception of the same class if this is a shared instance, else this one. */
internal fun ReaderException.withOwnStackTrace(): ReaderException = when (this) {
    is NotFoundException -> NotFoundException.unshared(this)
    is FormatException -> FormatException.unshared(this)
    is ChecksumException -> ChecksumException.unshared(this)
    else -> this
}
