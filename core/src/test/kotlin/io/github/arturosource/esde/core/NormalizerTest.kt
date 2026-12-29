package io.github.arturosource.esde.core

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class NormalizerTest {
    /** Same vectors as the Python side, which computes the keys stored in the database. */
    @Test
    fun matchesThePipeline() {
        val json = File(System.getProperty("normalization.vectors")).readText()
        val vectors = Regex("""\["(.*?)", "(.*?)"]""").findAll(json).map { it.groupValues[1] to it.groupValues[2] }.toList()
        assertEquals(16, vectors.size)
        for ((text, key) in vectors) assertEquals(text, key, Normalizer.key(text))
    }
}
