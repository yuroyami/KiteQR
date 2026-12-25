/* Copyright 2026 yuroyami. Apache License, Version 2.0 (see LICENSE). */

package io.github.yuroyami.buildplugins.corpus

import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.absolutePathString
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.moveTo
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.readText
import kotlin.io.path.relativeTo
import kotlin.io.path.walk
import kotlin.io.path.writeText

private const val RESOURCES = "core/src/test/resources"

/**
 * Puts the test resources of ZXing into [corpusDir], next to an `index.txt` that lists them, and writes a
 * test source that says where they are.
 *
 * A folder that already holds the pinned revision is used as it is. The files are counted each time: a corpus
 * with a file missing would let a suite pass with fewer images than its thresholds were set for.
 */
@OptIn(ExperimentalPathApi::class)
@TaskAction
fun fetchCorpus(
    settings: CorpusSettings,
    @Output corpusDir: Path,
    @Output generatedDir: Path,
) {
    val stamp = corpusDir.resolve("revision.txt")
    if (!stamp.exists() || stamp.readText() != settings.revision) {
        corpusDir.deleteRecursively()
        download(settings, corpusDir)
        convertJpegs(corpusDir)
        val files = corpusDir.walk().map { it.relativeTo(corpusDir).invariantSeparatorsPathString }.sorted()
        corpusDir.resolve("index.txt").writeText(files.joinToString("\n", postfix = "\n"))
        stamp.writeText(settings.revision)
    }

    val found = corpusDir.resolve("blackbox").walk().count { it.isRegularFile() }
    check(found == settings.blackboxFiles) {
        "$corpusDir holds $found blackbox files, but revision ${settings.revision} has ${settings.blackboxFiles}. " +
            "Delete that folder to fetch the images again."
    }

    generatedDir.createDirectories()
    val root = corpusDir.absolutePathString().replace('\\', '/').replace("$", "\\$")
    generatedDir.resolve("TestCorpus.kt").writeText(
        """
        |package ${settings.packageName}
        |
        |/** Where the build put the ZXing test images. */
        |internal object TestCorpus {
        |    const val ROOT: String = "$root"
        |
        |    /** The images that slow targets read. */
        |    val SUBSET: Set<String> = setOf(
        |${subset(settings, corpusDir).joinToString("\n") { "        \"blackbox/$it\"," }}
        |    )
        |}
        |
        """.trimMargin()
    )
}

/** The first image of each suite in name order, plus the middle one of suites with more than 20 images. */
private fun subset(settings: CorpusSettings, corpusDir: Path): List<String> {
    val picks = corpusDir.resolve("blackbox").listDirectoryEntries().filter { it.isDirectory() }.sorted().flatMap { suite ->
        val images = suite.listDirectoryEntries("*.png").map { "${suite.name}/${it.name}" }.sorted()
        listOfNotNull(images.firstOrNull(), images.getOrNull(images.size / 2).takeIf { images.size > 20 })
    }
    val unknown = settings.subsetReplacements.filter { (from, to) ->
        from !in picks || !corpusDir.resolve("blackbox/$to").exists()
    }
    check(unknown.isEmpty()) { "subsetReplacements names images that are not in the subset or not in the corpus: $unknown" }
    return picks.map { settings.subsetReplacements[it] ?: it }.distinct()
}

/** Fetches one commit without its history, and of that commit only the files in [RESOURCES]. */
@OptIn(ExperimentalPathApi::class)
private fun download(settings: CorpusSettings, corpusDir: Path) {
    val checkout = corpusDir.resolveSibling("${corpusDir.fileName}.git")
    deleteCheckout(checkout)
    checkout.createDirectories()
    println("Fetching the test images of ${settings.repository} at ${settings.revision}")
    git(checkout, "init", "--quiet")
    git(checkout, "remote", "add", "origin", settings.repository)
    git(checkout, "sparse-checkout", "set", "--no-cone", "/$RESOURCES/")
    git(checkout, "fetch", "--quiet", "--depth=1", "--filter=blob:none", "origin", settings.revision)
    // The sizes and texts are compared byte for byte, so Git must not change the line ends on Windows.
    git(checkout, "-c", "core.autocrlf=false", "-c", "core.eol=lf", "checkout", "--quiet", "FETCH_HEAD")
    checkout.resolve(RESOURCES).moveTo(corpusDir)
    deleteCheckout(checkout)
}

/** Git makes its object files read-only, and Windows does not delete such files. */
@OptIn(ExperimentalPathApi::class)
private fun deleteCheckout(checkout: Path) {
    if (!checkout.exists()) return
    checkout.walk().forEach { it.toFile().setWritable(true) }
    checkout.deleteRecursively()
}

private fun git(directory: Path, vararg arguments: String) {
    val process = ProcessBuilder(listOf("git") + arguments)
        .directory(directory.toFile())
        .redirectErrorStream(true)
        .start()
    val output = process.inputStream.bufferedReader().readText()
    check(process.waitFor() == 0) { "git ${arguments.joinToString(" ")} failed:\n$output" }
}

/** The library reads PNG files only, and one suite uses a JPEG. The copies go outside `blackbox`. */
private fun convertJpegs(corpusDir: Path) {
    val target = corpusDir.resolve("converted").createDirectories()
    for (jpeg in listOf(corpusDir.resolve("blackbox/triggeringImage1567.jpg"))) {
        val image = checkNotNull(ImageIO.read(jpeg.toFile())) { "Cannot read $jpeg" }
        ImageIO.write(image, "png", target.resolve("${jpeg.nameWithoutExtension}.png").toFile())
    }
}
