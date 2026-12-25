/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package io.github.yuroyami.kiteqr

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.js

private fun nodeFs(): JsAny? =
    js("(typeof process !== 'undefined' && process.getBuiltinModule) ? process.getBuiltinModule('node:fs') : null")

private fun read(fs: JsAny, path: String): JsAny? = js("fs.existsSync(path) ? fs.readFileSync(path) : null")

private fun size(buffer: JsAny): Int = js("buffer.length")

private fun at(buffer: JsAny, index: Int): Int = js("buffer[index]")

private val fs: JsAny? = nodeFs()

internal actual val testTier: TestTier = if (fs != null) TestTier.SUBSET else TestTier.LOGIC

internal actual fun readFile(path: String): ByteArray? {
    val buffer = read(fs ?: return null, path) ?: return null
    return ByteArray(size(buffer)) { at(buffer, it).toByte() }
}
