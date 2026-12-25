/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.charset.KiteCharset

/** What `String.toBytes(Charset)` does in Java. */
internal fun String.toBytes(charset: KiteCharset): ByteArray = charset.encode(this)
