/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.common.BitMatrix
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class StackTraceTest {

    private object StartScreen {
        fun checkPhoto() = Qr.decode(luminanceOf(BitMatrix(50)))
    }

    private object CheckoutScreen {
        fun scan() = MultiFormatReader().decode(bitmapOf(BitMatrix(50)))
    }

    @Test
    fun the_stack_trace_is_that_of_the_failed_call() {
        assertFailsWith<NotFoundException> { StartScreen.checkPhoto() }
        val trace = assertFailsWith<NotFoundException> { CheckoutScreen.scan() }.stackTraceToString()
        assertTrue("CheckoutScreen.scan" in trace && "StartScreen" !in trace, trace)
    }
}
