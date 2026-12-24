/*
 * Copyright 2026 yuroyami. Apache-2.0.
 */
package io.github.yuroyami.kiteqr

import io.github.yuroyami.kiteqr.multi.MultipleBarcodeReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Swift can only catch what a function declares, and Java cannot catch undeclared checked exceptions. */
class DeclaredExceptionsTest {

    @Test
    fun public_entry_points_declare_what_they_throw() {
        val reads = setOf<Class<*>>(ReaderException::class.java, IllegalArgumentException::class.java)
        val writes = setOf<Class<*>>(WriterException::class.java, IllegalArgumentException::class.java)
        for ((type, name, expected) in listOf(
            Triple(Reader::class.java, "decode", reads),
            Triple(MultipleBarcodeReader::class.java, "decodeMultiple", reads),
            Triple(MultiFormatReader::class.java, "decodeWithState", reads),
            Triple(Qr::class.java, "decode", reads),
            Triple(Writer::class.java, "encode", writes),
            Triple(Qr::class.java, "encode", writes),
        )) {
            val methods = type.declaredMethods.filter { it.name == name }
            assertTrue(methods.isNotEmpty())
            for (method in methods) assertEquals(expected, method.exceptionTypes.toSet(), "$method")
        }
        for (type in listOf(ReaderException::class.java, WriterException::class.java)) {
            assertEquals<Class<*>?>(RuntimeException::class.java, type.superclass)
        }
    }
}
