package io.github.arturosource.esde.core

import io.github.arturosource.esde.core.TestDictionary.dictionary
import io.github.arturosource.esde.core.TestDictionary.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VerbTableTest {
    private fun table(lang: Lang, verb: String) = dictionary.verbTable(entry(lang, verb, Pos.VERB))!!

    private fun VerbTable.forms(mood: String, tense: String) =
        moods.first { it.name == mood }.tenses.first { it.name == tense }.rows.map { it.form }

    @Test
    fun spanishIrregular() {
        val ir = table(Lang.ES, "ir")
        assertEquals(listOf("voy", "vas", "va", "vamos", "vais", "van"), ir.forms("Indicativo", "Presente"))
        assertEquals(listOf("fui", "fuiste", "fue", "fuimos", "fuisteis", "fueron"), ir.forms("Indicativo", "Pretérito perfecto simple"))
        assertEquals("habéis ido", ir.forms("Indicativo", "Pretérito perfecto compuesto")[4])
        assertEquals("fuera / fuese", ir.forms("Subjuntivo", "Pretérito imperfecto")[0])
        assertEquals("no vayáis", ir.forms("Imperativo", "Negativo")[3])
    }

    @Test
    fun spanishPersonsIncludeVosotros() {
        val present = table(Lang.ES, "comer").moods.first().tenses.first().rows
        assertEquals("coméis", present.first { it.person.startsWith("vosotros") }.form)
        assertEquals("comés", present.first { it.person == "vos" }.form)
    }

    @Test
    fun spanishReflexive() {
        val t = table(Lang.ES, "arrepentirse")
        assertEquals("me arrepiento", t.forms("Indicativo", "Presente")[0])
        assertEquals("os habéis arrepentido", t.forms("Indicativo", "Pretérito perfecto compuesto")[4])
        assertEquals("haberse arrepentido", t.forms("Formas no personales", "Compuestas")[0])
    }

    @Test
    fun germanSeparable() {
        val t = table(Lang.DE, "abfahren")
        assertEquals(listOf("fahre ab", "fährst ab", "fährt ab", "fahren ab", "fahrt ab", "fahren ab"), t.forms("Indikativ", "Präsens"))
        assertEquals("werde abfahren", t.forms("Indikativ", "Futur I")[0])
        assertTrue(t.forms("Indikativ", "Perfekt")[0].endsWith("abgefahren"))
        assertEquals("fahren Sie ab", t.forms("Imperativ", "Präsens")[2])
        assertEquals("abzufahren", t.forms("Infinite Formen", "Infinitiv & Partizip")[1])
    }

    @Test
    fun germanAuxiliaries() {
        assertEquals("ist gegangen", table(Lang.DE, "gehen").forms("Indikativ", "Perfekt")[2])
        assertEquals("habe gemacht", table(Lang.DE, "machen").forms("Indikativ", "Perfekt")[0])
        assertEquals("wäre gewesen", table(Lang.DE, "sein").forms("Konjunktiv II", "Plusquamperfekt")[0])
        assertEquals("seien Sie", table(Lang.DE, "sein").forms("Imperativ", "Präsens")[2])
        assertEquals("zu gehen", table(Lang.DE, "gehen").forms("Infinite Formen", "Infinitiv & Partizip")[1])
    }

    @Test
    fun adjectiveDeclension() {
        val stem = dictionary.detail(entry(Lang.DE, "schön", Pos.ADJECTIVE))!!.adjective
        assertEquals(listOf("schöner", "am schönsten", "schön"), stem)
        assertEquals(listOf("schöner", "schöne", "schönes", "schöne"), adjectiveTables(stem[2])[0].rows[0].second)
        assertEquals(listOf("schönen", "schöne", "schöne", "schönen"), adjectiveTables(stem[2])[1].rows[3].second)
    }
}
