package io.github.arturosource.esde.core

import io.github.arturosource.esde.core.TestDictionary.dictionary
import org.junit.Assert.assertEquals
import org.junit.Test

class SenseLabelsTest {
    @Test
    fun everyLabelHasAGermanName() {
        assertEquals(emptySet<String>(), dictionary.meta("labels")!!.split('\n').toSet() - German.keys - SameInGerman)
        assertEquals("umgangssprachlich", senseLabel("coloquial", "de"))
        assertEquals("coloquial", senseLabel("coloquial", "es"))
    }
}
