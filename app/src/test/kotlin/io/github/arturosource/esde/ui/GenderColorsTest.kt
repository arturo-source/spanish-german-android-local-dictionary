package io.github.arturosource.esde.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.arturosource.esde.core.Gender
import io.github.arturosource.esde.core.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GenderColorsTest {
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    /** Material's darkest light container and lightest dark container; dynamic colours keep these tones. */
    @Test
    fun articlesAreReadable() {
        for (color in with(LightGenders) { listOf(masculine, feminine, neuter) }) {
            assertTrue("$color", contrast(color, Color(0xFFE6E0E9)) >= 4.5f)
        }
        for (color in with(DarkGenders) { listOf(masculine, feminine, neuter) }) {
            assertTrue("$color", contrast(color, Color(0xFF36343B)) >= 4.5f)
        }
    }

    @Test
    fun theWholeWordIsColoured() {
        fun color(word: String, gender: String) = colorWord(word, Gender(gender), LightGenders).spanStyles.singleOrNull()
        val haus = color("das Haus", "n")!!
        assertEquals(LightGenders.neuter, haus.item.color)
        assertEquals(0 to "das Haus".length, haus.start to haus.end)
        assertEquals(LightGenders.feminine, color("el agua", "f")!!.item.color)
        assertNull(LightGenders.of(Gender("mf")))
    }

    @Test
    fun nounsHaveAnArticle() {
        assertEquals("das Wasser", withArticle("Wasser", Gender("n"), Lang.DE))
        assertEquals("el agua", withArticle("agua", Gender("f"), Lang.ES))
        assertEquals("Asia", withArticle("Asia", Gender("f"), Lang.ES))
    }
}
