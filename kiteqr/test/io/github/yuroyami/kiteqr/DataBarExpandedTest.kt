/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.oned.rss.expanded.RSSExpandedReader
import kotlin.test.Test
import kotlin.test.assertEquals

class DataBarExpandedTest {

    /** [widths] are the element widths in modules, starting with a bar. The symbols were made with bwip-js. */
    private fun row(widths: String): BitArray {
        val px = "0".repeat(20) +
            widths.mapIndexed { i, c -> (if (i % 2 == 0) "1" else "0").repeat(2 * (c - '0')) }.joinToString("") +
            "0".repeat(20)
        return BitArray(px.length).also { r -> px.forEachIndexed { i, c -> if (c == '1') r.set(i) } }
    }

    /** FNC1 after letters also switches to numeric mode, so the next field is read as digits. */
    @Test
    fun field_after_a_lot_that_ends_in_a_letter() {
        for ((printed, widths) in listOf(
            "(01)09501101530003(10)L1(17)261231" to
                "14233112118411321411231621211311562221161223311313236411332214111212214411823123132231132323234611221113341",
            "(01)09501101530003(10)LOTAB(17)261231" to
                "111244212184113214112316212113115622211612233113132364113322141111134124118231321511321415112328116132121112521231119222421114211",
            "(01)09501101530003(21)ABC(10)XYZ" to
                "1112421331841134312211162121131156222116122331131323641124222113123161211182321151214214312133281131711121123151131192211",
            "(01)09501101530003(10)TGY(15)280316" to
                "1111442221841134312211162121131156222116122331131323641133221411321313311182322322141131221253281135131121311241231192211",
            "(10)SV(15)280620" to
                "1211431411841111131523226111311164334124111211235213641111431412111171321182311",
        )) {
            assertEquals(printed, RSSExpandedReader().decodeRow(0, row(widths), null).getText())
        }
    }
}
