package io.github.arturosource.esde.core

import io.github.arturosource.esde.core.TestDictionary.dictionary
import org.junit.Assert.assertEquals
import org.junit.Test

class SpanishArticleTest {
    private fun check(gender: String, vararg nouns: String) {
        for (noun in nouns) {
            val (article, word) = noun.split(' ', limit = 2)
            assertEquals(noun, article, Gender(gender).article(Lang.ES, word))
        }
    }

    @Test
    fun feminineNounsWithAStressedATakeEl() {
        check(
            "f", "el agua", "el águila", "el alma", "el hambre", "el hacha", "el aula", "el ansia", "el área", "el haz",
            "el agua mineral", "el arma de fuego", "el ama de casa",
        )
        check(
            "f", "la casa", "la harina", "la abeja", "la amiga", "la actriz", "la acción", "la almohada", "la alegría",
            "la ahijada", "la aguja", "la a", "la hache", "la alta mar", "la árbitra", "la aguanieve",
        )
    }

    @Test
    fun pluralNouns() {
        check("f", "las gafas", "las gafas de sol", "las tijeras", "las aguas residuales", "las vacaciones", "las elecciones")
        check("f", "la crisis", "la diabetes", "la tragaperras")
        check("m", "los celos", "los pantalones", "los datos", "el paraguas", "el lunes", "el caos", "el autobús", "el dos")
    }

    @Test
    fun bothGenders() {
        check("mf", "el/la guardaespaldas", "el/la árbitro", "el arte", "el/la app")
    }

    @Test
    fun properNamesHaveNone() {
        assertEquals("", Gender("f").article(Lang.ES, "Asia"))
        assertEquals("", Gender("").article(Lang.ES, "casa"))
    }

    /** The rule relies on the spelling; the pronunciations of the dictionary must agree with it. */
    @Test
    fun agreesWithThePronunciation() {
        val foreign = setOf("ale", "app")
        var checked = 0
        for (id in 1..dictionary.meta("entries")!!.toInt()) {
            val noun = dictionary.headword(id) ?: continue
            if (noun.lang != Lang.ES || noun.pos != Pos.NOUN || noun.gender.code != "f" || noun.ipa.isEmpty()) continue
            val article = noun.gender.article(Lang.ES, noun.word)
            if (' ' in noun.word || article !in setOf("el", "la") || noun.word in foreign + setOf("a", "hache", "alfa")) continue
            val stressedA = Regex("^[\\[/]ˈa").containsMatchIn(noun.ipa.replace("\u0303", "").replace("ã", "a"))
            assertEquals("${noun.word} ${noun.ipa}", if (stressedA) "el" else "la", article)
            checked++
        }
        assert(checked > 1000) { "only $checked nouns" }
    }
}
