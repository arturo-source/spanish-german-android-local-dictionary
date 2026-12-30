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
    fun reviewsAreSpacedOut() {
        val day = 86_400_000L
        val haus = word("Haus").copy(summary = "casa")
        val auto = word("Auto").copy(summary = "coche")
        data.add(SAVED, haus, 1)
        data.add(SAVED, auto, 2)
        data.add(SAVED, word("Unübersetzt"), 3) // nothing to ask about
        assertEquals(listOf("Haus", "Auto"), data.due(0).map { it.word })

        data.review(haus, known = true, now = 0)
        data.review(auto, known = false, now = 0)
        assertEquals(listOf("Auto"), data.due(0).map { it.word })
        assertEquals(listOf("Auto", "Haus"), data.due(day).map { it.word })

        data.review(haus, known = true, now = day) // second box: three days
        assertFalse(haus in data.due(day * 3))
        assertTrue(haus in data.due(day * 4))
        data.review(haus, known = false, now = day * 4) // forgotten: back to the start
        data.review(haus, known = true, now = day * 4)
        assertTrue(haus in data.due(day * 5))

        repeat(20) { data.review(haus, known = true, now = 0) }
        assertTrue(haus in data.due(day * 90))

        data.remove(SAVED, haus)
        assertFalse(haus in data.due(day * 1000))
    }

    @Test
    fun correctedGendersKeepTheReviews() {
        fun noun(word: String, gender: String) = Headword(1, Lang.ES, Pos.NOUN, Gender(gender), word, "", "Mut")
        val dictionary = mapOf("valentía" to noun("valentía", "f"), "niño" to noun("niño", "m"), "día" to noun("día", "m"))
        data.add(SAVED, noun("valentía", "m"), 1)
        data.review(noun("valentía", "m"), known = true, now = 0)
        data.add(SAVED, noun("día", "m"), 2)
        data.add(HISTORY, noun("niño", "mf"), 1)
        data.add(HISTORY, noun("niño", "m"), 2) // both: only one is left

        assertTrue(data.updateGenders { dictionary[it.word] })
        assertEquals(listOf(noun("día", "m"), noun("valentía", "f")), data.list(SAVED))
        assertEquals(listOf(noun("niño", "m")), data.list(HISTORY))
        assertEquals(listOf("día"), data.due(0).map { it.word })
        assertFalse(data.updateGenders { dictionary[it.word] })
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
