package io.github.arturosource.esde.core

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.arturosource.esde.core.UserData.Collection.HISTORY
import io.github.arturosource.esde.core.UserData.Collection.SAVED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserDataTest {
    private val data = UserData(BundledSQLiteDriver().open(":memory:"))
    private fun word(text: String) = Headword(1, Lang.DE, Pos.NOUN, Gender("n"), text, "", "")

    @Test
    fun historyIsNewestFirstWithoutDuplicates() {
        data.add(HISTORY, word("Haus"), 1)
        data.add(HISTORY, word("Auto"), 2)
        data.add(HISTORY, word("Haus"), 3)
        assertEquals(listOf("Haus", "Auto"), data.list(HISTORY).map { it.word })
    }

    @Test
    fun historyIsBounded() {
        repeat(520) { data.add(HISTORY, word("w$it"), it.toLong()) }
        assertEquals(500, data.list(HISTORY, 1000).size)
        assertEquals("w519", data.list(HISTORY).first().word)
    }

    @Test
    fun savedWords() {
        data.add(SAVED, word("Haus"))
        assertTrue(data.contains(SAVED, word("Haus")))
        data.clear(HISTORY)
        assertTrue(data.contains(SAVED, word("Haus")))
        data.remove(SAVED, word("Haus"))
        assertFalse(data.contains(SAVED, word("Haus")))
    }
}
