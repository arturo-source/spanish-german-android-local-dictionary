package io.github.arturosource.esde.core

import io.github.arturosource.esde.core.TestDictionary.dictionary
import io.github.arturosource.esde.core.TestDictionary.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DictionaryTest {
    private fun words(text: String) = dictionary.search(text).map { it.headword.word }

    @Test
    fun exactWordGoesFirst() {
        for (word in listOf("casa", "Haus", "comer", "gehen", "rápido", "schön", "móvil", "ordenador")) {
            assertEquals(word, words(word).first())
        }
    }

    @Test
    fun accentsAndUmlautsAreOptional() {
        assertEquals("Mädchen", words("madchen").first())
        assertEquals("Mädchen", words("maedchen").first())
        assertEquals("corazón", words("corazon").first())
        assertTrue("groß" in words("gross").take(2))
    }

    @Test
    fun inflectedFormsLeadToTheLemma() {
        for ((form, lemma) in listOf("fui" to "ir", "ging" to "gehen", "Häuser" to "Haus", "fährt ab" to "abfahren", "comisteis" to "comer")) {
            val hit = dictionary.search(form).take(3).firstOrNull { it.headword.word == lemma }
            assertNotNull("$form -> $lemma", hit)
            assertEquals(form, hit!!.form)
        }
    }

    @Test
    fun prefixReturnsCommonWordsFirst() {
        assertTrue("gehen" in words("geh").take(8))
        assertTrue("comer" in words("com").take(12))
        assertEquals(40, words("a").size)
    }

    @Test
    fun severalWords() {
        assertTrue(words("guten mor").any { it.equals("guten Morgen", ignoreCase = true) })
    }

    @Test
    fun typosGetSuggestions() {
        assertTrue("Schmetterling" in words("schmeterlinng"))
        assertTrue("ordenador" in words("ordemador"))
    }

    @Test
    fun sentencesContainEveryWord() {
        val hits = dictionary.sentences("ich habe hunger")
        assertTrue(hits.isNotEmpty())
        for (hit in hits) for (word in listOf("ich", "habe", "hunger")) assertTrue(hit.de, word in Normalizer.key(hit.de))
        assertTrue(dictionary.sentences("tengo que").all { "tengo que" in Normalizer.key(it.es) || "tengo" in Normalizer.key(it.es) })
        assertTrue(dictionary.sentences("xyzxyz").isEmpty())
    }

    @Test
    fun oddInputIsHarmless() {
        for (text in listOf("", "   ", "\"", "*", "a*", "' OR 1=1", "NOT", "¿", "ß", "日本", "a".repeat(500), "es:", "OR", "a AND b")) {
            dictionary.search(text)
            dictionary.sentences(text)
        }
    }

    @Test
    fun nounDetail() {
        val haus = entry(Lang.DE, "Haus", Pos.NOUN)
        assertEquals("das", haus.gender.article(Lang.DE))
        assertEquals("neutro", haus.gender.label)
        assertEquals("[haʊ̯s]", haus.ipa)
        val detail = dictionary.detail(haus)!!
        assertEquals("casa", detail.translations.first().word)
        assertEquals("f", detail.translations.first().gender.code)
        assertEquals("casa", dictionary.headword(detail.translations.first().id)!!.word)
        assertTrue(detail.senses.any { it.synonyms.isNotEmpty() })
        val table = nounTable(haus.gender, detail.declension)!!
        assertEquals(listOf("Nominativ", "Akkusativ", "Dativ", "Genitiv"), table.rows.map { it.first })
        assertEquals(listOf("das Haus", "die Häuser"), table.rows[1].second)
        assertEquals("den Häusern", table.rows[2].second[1])
        assertEquals(listOf("des Hauses", "der Häuser"), table.rows[3].second)
        assertTrue(dictionary.examples(detail.exampleIds).all { it.es.isNotEmpty() && it.de.isNotEmpty() })
        assertTrue(detail.exampleIds.isNotEmpty())
    }

    @Test
    fun homographsKeepTheirGender() {
        assertEquals("Drachen", dictionary.detail(entry(Lang.ES, "cometa", Pos.NOUN, "f"))!!.translations.first().word)
        assertEquals("Komet", dictionary.detail(entry(Lang.ES, "cometa", Pos.NOUN, "m"))!!.translations.first().word)
    }

    @Test
    fun americanWordsAreLabelled() {
        val translations = dictionary.detail(entry(Lang.DE, "Computer", Pos.NOUN))!!.translations
        assertEquals("ordenador", translations.first().word)
        assertEquals(Region.AMERICA, translations.first { it.word == "computadora" }.region)
    }

    @Test
    fun savedWordsSurviveADictionaryUpdate() {
        val haus = entry(Lang.DE, "Haus", Pos.NOUN)
        assertEquals(haus, dictionary.find(haus.lang, haus.word, haus.pos, haus.gender))
    }

    @Test
    fun editDistances() {
        assertEquals(0, editDistance("haus", "haus", 2))
        assertEquals(1, editDistance("huas", "haus", 2))
        assertEquals(2, editDistance("hau", "hausx", 2))
        assertEquals(3, editDistance("katze", "hunde", 2))
    }

    /** Every blob must decode; a mismatch between codec.py and EntryCodec.kt would show up here. */
    @Test
    fun everySampledEntryDecodes() {
        val total = dictionary.meta("entries")!!.toInt()
        for (id in 1..total step 7) {
            val word = dictionary.headword(id) ?: continue
            assertNotNull(dictionary.detail(word))
            if (word.pos == Pos.VERB) dictionary.verbTable(word)
        }
    }
}
