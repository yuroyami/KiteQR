/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.render.PngImage
import io.github.yuroyami.kiteqr.render.decodePng

/** How many of the ZXing test images a target reads. */
internal enum class TestTier {
    /** Every image, checked against the thresholds of ZXing. */
    FULL,

    /** The images of [TestCorpus.SUBSET], which are slow to run in full on this target. */
    SUBSET,

    /** None: the target has no file system. The image tests return at once. */
    LOGIC,
}

internal expect val testTier: TestTier

/** The bytes of a file, or null if there is no such file. */
internal expect fun readFile(path: String): ByteArray?

/** Reads the ZXing test images that the build fetched. Paths are relative to the corpus. */
internal object TestFiles {

    /** False on targets without a file system. */
    val available: Boolean get() = testTier != TestTier.LOGIC

    val corpusRoot: String get() = TestCorpus.ROOT

    /** The build writes the list, so no target needs to read a folder. */
    private val index: Set<String> by lazy { readText("index.txt").lines().filter { it.isNotEmpty() }.toSet() }

    fun exists(path: String): Boolean = path in index

    fun readBytes(path: String): ByteArray =
        readFile("$corpusRoot/$path") ?: throw IllegalStateException("Cannot read $corpusRoot/$path")

    fun readText(path: String): String = readBytes(path).decodeToString()

    /** The names of the files directly in [dir], sorted. */
    fun listFiles(dir: String): List<String> =
        index.filter { it.startsWith("$dir/") }.map { it.substring(dir.length + 1) }.filter { '/' !in it }.sorted()

    fun readImage(path: String): PngImage = decodePng(readBytes(path))
}
