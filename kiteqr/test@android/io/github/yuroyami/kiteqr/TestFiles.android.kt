/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import java.io.File

internal actual val testTier: TestTier = TestTier.FULL

internal actual fun readFile(path: String): ByteArray? = File(path).takeIf { it.isFile }?.readBytes()
