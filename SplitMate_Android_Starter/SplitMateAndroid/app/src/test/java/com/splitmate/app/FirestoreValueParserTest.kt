package com.splitmate.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestoreValueParserTest {
    @Test
    fun parsesFirestoreIntegerAndDecimalNumberTypes() {
        val parsed = FirestoreValueParser.toDoubleMap(
            mapOf("double" to 12.5, "int" to 12, "long" to 13L, "float" to 14.25f)
        )

        assertEquals(4, parsed.size)
        assertEquals(12.5, parsed["double"]!!, 0.000001)
        assertEquals(12.0, parsed["int"]!!, 0.000001)
        assertEquals(13.0, parsed["long"]!!, 0.000001)
        assertEquals(14.25, parsed["float"]!!, 0.000001)
    }

    @Test
    fun ignoresMalformedKeysValuesAndNonFiniteNumbers() {
        val parsed = FirestoreValueParser.toDoubleMap(
            mapOf("valid" to 10.0, "text" to "20.0", "nan" to Double.NaN, "infinite" to Double.POSITIVE_INFINITY)
        )

        assertEquals(mapOf("valid" to 10.0), parsed)
    }

    @Test
    fun returnsEmptyMapForMissingOrNonMapValue() {
        assertTrue(FirestoreValueParser.toDoubleMap(null).isEmpty())
        assertTrue(FirestoreValueParser.toDoubleMap(listOf(1, 2)).isEmpty())
    }
}
