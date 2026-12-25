/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

private fun nodeFs(): dynamic =
    js("(typeof process !== 'undefined' && process.getBuiltinModule) ? process.getBuiltinModule('node:fs') : null")

private val fs: dynamic = nodeFs()

internal actual val testTier: TestTier = if (fs != null) TestTier.SUBSET else TestTier.LOGIC

internal actual fun readFile(path: String): ByteArray? {
    if (fs == null || !(fs.existsSync(path) as Boolean)) return null
    val buffer = fs.readFileSync(path)
    val length = buffer.length as Int
    return ByteArray(length) { (buffer[it] as Int).toByte() }
}
