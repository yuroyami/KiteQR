/* Copyright 2026 yuroyami. Apache License, Version 2.0 (see LICENSE). */

package io.github.yuroyami.buildplugins.corpus

import org.jetbrains.amper.plugins.Configurable

@Configurable
interface CorpusSettings {
    /** The Git repository that holds the images. */
    val repository: String get() = "https://github.com/zxing/zxing.git"

    /** The full commit hash of the revision that the test sources were ported from. */
    val revision: String

    /** Number of files under `blackbox` at [revision]. The fetch fails when it finds another number. */
    val blackboxFiles: Int

    /**
     * Images of the subset to swap for others, both as `suite/image.png`. The rule for the subset cannot tell
     * which images are readable.
     */
    val subsetReplacements: Map<String, String> get() = emptyMap()

    /** Package of the generated test source. */
    val packageName: String
}
