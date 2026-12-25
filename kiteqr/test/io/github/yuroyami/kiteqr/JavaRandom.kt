/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

/**
 * The generator of `java.util.Random`, so that the ZXing tests which seed one see the same numbers here.
 * Its algorithm is part of the specification of the Java class.
 */
class JavaRandom(seed: Long) {

    constructor(seed: Int) : this(seed.toLong())

    private var state = (seed xor MULTIPLIER) and MASK

    private fun next(bits: Int): Int {
        state = (state * MULTIPLIER + 0xB) and MASK
        return (state ushr (48 - bits)).toInt()
    }

    fun nextInt(): Int = next(32)

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        if (bound and -bound == bound) {
            return ((bound * next(31).toLong()) shr 31).toInt()
        }
        while (true) {
            val bits = next(31)
            val value = bits % bound
            if (bits - value + (bound - 1) >= 0) return value
        }
    }

    fun nextLong(): Long = (next(32).toLong() shl 32) + next(32)

    fun nextBoolean(): Boolean = next(1) != 0

    fun nextFloat(): Float = next(24) / (1 shl 24).toFloat()

    fun nextBytes(bytes: ByteArray) {
        for (i in bytes.indices step 4) {
            var word = nextInt()
            for (j in i until minOf(i + 4, bytes.size)) {
                bytes[j] = word.toByte()
                word = word shr 8
            }
        }
    }

    private companion object {
        const val MULTIPLIER = 0x5DEECE66DL
        const val MASK = (1L shl 48) - 1
    }
}
