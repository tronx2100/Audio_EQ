package com.audioeq

import com.audioeq.audio.AgeReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgeReferenceTest {
    private val freqs = listOf(250, 500, 1000, 2000, 3000, 4000, 6000, 8000)

    @Test
    fun `older age groups never hear better than younger ones`() {
        AgeReference.AGES.zipWithNext().forEach { (young, old) ->
            freqs.forEach { f ->
                assertTrue("$young vs $old at $f", AgeReference.relativeLossDb(old, f) >= AgeReference.relativeLossDb(young, f))
            }
        }
    }

    @Test
    fun `loss grows towards high tones and low tones stay near zero`() {
        AgeReference.AGES.forEach { age ->
            val row = freqs.map { AgeReference.relativeLossDb(age, it) }
            assertEquals(0f, row.first())
            assertTrue(row.zipWithNext().all { (a, b) -> b >= a })
        }
    }

    @Test
    fun `any age maps to the nearest group`() {
        assertEquals(60, AgeReference.normalize(57))
        assertEquals(20, AgeReference.normalize(5))
        assertEquals(70, AgeReference.normalize(95))
    }
}
