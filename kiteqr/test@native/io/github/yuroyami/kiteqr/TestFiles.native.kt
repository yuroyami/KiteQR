/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fread
import kotlin.native.OsFamily
import kotlin.native.Platform

internal actual val testTier: TestTier = when (Platform.osFamily) {
    OsFamily.LINUX, OsFamily.MACOSX, OsFamily.WINDOWS -> TestTier.FULL
    // A simulator reads the files of its host.
    OsFamily.IOS, OsFamily.TVOS, OsFamily.WATCHOS -> TestTier.SUBSET
    else -> TestTier.LOGIC
}

@OptIn(ExperimentalForeignApi::class)
internal actual fun readFile(path: String): ByteArray? {
    val file = fopen(path, "rb") ?: return null
    try {
        var bytes = ByteArray(1 shl 16)
        var size = 0
        while (true) {
            if (size == bytes.size) bytes = bytes.copyOf(size * 2)
            val read = bytes.usePinned { fread(it.addressOf(size), 1.convert(), (bytes.size - size).convert(), file) }.toInt()
            if (read <= 0) return bytes.copyOf(size)
            size += read
        }
    } finally {
        fclose(file)
    }
}
