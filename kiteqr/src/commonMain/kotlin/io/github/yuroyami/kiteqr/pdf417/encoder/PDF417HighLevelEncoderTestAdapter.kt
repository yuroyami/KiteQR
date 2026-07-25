/*
 * Copyright 2022 ZXing authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Ported to Kotlin for KiteQR from ZXing core/.../PDF417HighLevelEncoderTestAdapter.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417.encoder

import io.github.yuroyami.kiteqr.WriterException
import io.github.yuroyami.kiteqr.common.charset.KiteCharset

/**
 * Reaches [PDF417HighLevelEncoder.encodeHighLevel] from tests, which cannot call
 * it directly because it is internal to the encoder.
 *
 * Internal on purpose: upstream ZXing ships this as public, but there it is a
 * test fixture inside the project rather than part of a published API surface.
 */
internal object PDF417HighLevelEncoderTestAdapter {

  @Throws(WriterException::class)
  fun encodeHighLevel(msg: String,
                      compaction: Compaction,
                      encoding: KiteCharset?,
                      autoECI: Boolean): String {
    return PDF417HighLevelEncoder.encodeHighLevel(msg, compaction, encoding, autoECI)
  }
}
