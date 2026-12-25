/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitArray
import io.github.yuroyami.kiteqr.oned.rss.expanded.RSSExpandedReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * [widths] are the element widths in modules, starting with a bar. The symbols were made with bwip-js.
 * The element [thin] is drawn [thinBy] pixels too narrow.
 */
internal fun row(widths: String, scale: Int = 2, thin: Int = -1, thinBy: Int = 0): BitArray {
    val px = "0".repeat(10 * scale) +
        widths.mapIndexed { i, c ->
            (if (i % 2 == 0) "1" else "0").repeat(scale * (c - '0') - (if (i == thin) thinBy else 0))
        }.joinToString("") +
        "0".repeat(10 * scale)
    return BitArray(px.length).also { r -> px.forEachIndexed { i, c -> if (c == '1') r.set(i) } }
}

class DataBarExpandedTest {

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

    @Test
    fun fields_after_a_price() {
        for ((printed, widths) in listOf(
            "(01)90614141000015(3922)1299(3103)001750" to
                "14122133118411431411123214131211562126121221111327136411235112124312312111823132231142311431234611112432131",
            "(01)90614141000015(3922)1299(3103)001750(17)261231(10)LOT7" to
                "1233114211841115213212321413121148112612122111132713641123511212431231211146313223114231143123461111252123131512311164321152123121151513281142143111311112351182311",
        )) {
            assertEquals(printed, RSSExpandedReader().decodeRow(0, row(widths), null).getText())
        }
    }

    @Test
    fun impossible_values_are_reading_errors() {
        fun read(widths: String) = RSSExpandedReader().decodeRow(0, row(widths), null).getText()
        assertEquals(
            "(01)95011015300007(3103)001750(15)261231",
            read("123311142184111112154212222314116433422212123111441364113112142342211115118232144211211"),
        )
        for (widths in listOf(
            "131133132184111112154212222314116433422212123111441364113112142342221411118232181112111", // date 45000
            "121511421184111112154212222314116433422212123111441364112111513312441122118232144211211", // weight 1012345
            "131122341184111112154215212411116432213143123111441364113112142342211115118232144211211", // 1010 for three digits
            "122132142184112125122212222314116433422212123111441364114242211112522122118232515111111", // currency 1010
        )) {
            assertFailsWith<NotFoundException>(widths) { read(widths) }
        }
    }

    @Test
    fun long_company_fields() {
        for ((printed, widths) in listOf(
            "(91)12345678901234567890123456789012345678" to
                "12314312118411221415111253113111562341122311431121436411111223341112351311823333131213421231126511233132121232331211922114114141312315122911532211121",
            "(91)1234567890123456789012345678901234(10)A1" to
                "1213125121841135112311125311311148134112231143112143641111122334111235131146333313121342123113461123313212123233121164311411414133111163281122312124211344111182311",
        )) {
            assertEquals(printed, RSSExpandedReader().decodeRow(0, row(widths), null).getText())
        }
    }
}
