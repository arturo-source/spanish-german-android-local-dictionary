package io.github.arturosource.esde.core

/** One line of a tense: "nosotros" + "vamos". Alternatives are separated by " / ". */
data class VerbRow(val person: String, val form: String)

data class Tense(val name: String, val rows: List<VerbRow>)

data class Mood(val name: String, val tenses: List<Tense>)

/**
 * The complete conjugation of a verb. The database stores only the simple tenses; compound ones are
 * regular ("haber" + participle, "haben/sein/werden" + participle/infinitive) and are built here.
 */
data class VerbTable(val moods: List<Mood>) {
    companion object {
        fun of(lang: Lang, word: String, cells: List<String>): VerbTable = VerbTable(
            when (lang) {
                Lang.ES -> SpanishConjugation(word, cells).moods()
                Lang.DE -> GermanConjugation(word, cells).moods()
            }.map { mood -> mood.copy(tenses = mood.tenses.filter { t -> t.rows.any { it.form.isNotEmpty() } }) }
                .filter { it.tenses.isNotEmpty() },
        )
    }
}

internal const val SEPARATOR = " / "

private fun String.alternatives() = split('/').filter { it.isNotEmpty() }

private fun List<String>.joined() = distinct().joinToString(SEPARATOR)

/** Order of the stored cells: 3 non-finite forms, then 10 tenses of 7 persons (see build.py). */
private class SpanishConjugation(word: String, private val cells: List<String>) {
    private val reflexive = word.endsWith("se")
    private val infinitive = cells[0].ifEmpty { word }
    private val gerund = cells[1].alternatives()
    private val participle = cells[2].alternatives()

    private fun tense(index: Int) = List(7) { cells.getOrElse(3 + index * 7 + it) { "" }.alternatives().joined() }

    private val present = tense(0)
    private val imperfect = tense(1)

    private fun simple(name: String, forms: List<String>, vos: Boolean = false) = Tense(
        name,
        PERSONS.indices.filter { it != VOS || (vos && forms[VOS].isNotEmpty()) }.map { VerbRow(PERSONS[it], forms[it]) },
    )

    private fun compound(name: String, vararg auxiliaries: List<String>) = Tense(
        name,
        PERSONS.indices.filter { it != VOS }.map { person ->
            // Defective verbs ("llover") only have the persons they have in the simple tenses.
            val exists = participle.isNotEmpty() && imperfect[person].isNotEmpty()
            val aux = auxiliaries.map { it[person] }.joined()
            val pronoun = if (reflexive) PRONOUNS[person] + " " else ""
            VerbRow(PERSONS[person], if (exists) "$pronoun$aux ${participle.joined()}" else "")
        },
    )

    fun moods(): List<Mood> {
        val subjunctive = tense(5)
        val imperfectSubjunctive = tense(6).zip(tense(7)) { ra, se -> listOf(ra, se).filter { it.isNotEmpty() }.joined() }
        val imperative = tense(9)
        val se = if (reflexive) "se" else ""
        return listOf(
            Mood(
                "Indicativo",
                listOf(
                    simple("Presente", present, vos = true),
                    simple("Pretérito perfecto simple", tense(2)),
                    simple("Pretérito imperfecto", imperfect),
                    compound("Pretérito perfecto compuesto", aux("he", "has", "ha", "hemos", "habéis", "han")),
                    compound("Pretérito pluscuamperfecto", aux("había", "habías", "había", "habíamos", "habíais", "habían")),
                    simple("Futuro simple", tense(3)),
                    compound("Futuro compuesto", aux("habré", "habrás", "habrá", "habremos", "habréis", "habrán")),
                    simple("Condicional simple", tense(4)),
                    compound("Condicional compuesto", aux("habría", "habrías", "habría", "habríamos", "habríais", "habrían")),
                    compound("Pretérito anterior", aux("hube", "hubiste", "hubo", "hubimos", "hubisteis", "hubieron")),
                ),
            ),
            Mood(
                "Subjuntivo",
                listOf(
                    simple("Presente", subjunctive),
                    simple("Pretérito imperfecto", imperfectSubjunctive),
                    compound("Pretérito perfecto compuesto", aux("haya", "hayas", "haya", "hayamos", "hayáis", "hayan")),
                    compound(
                        "Pretérito pluscuamperfecto",
                        aux("hubiera", "hubieras", "hubiera", "hubiéramos", "hubierais", "hubieran"),
                        aux("hubiese", "hubieses", "hubiese", "hubiésemos", "hubieseis", "hubiesen"),
                    ),
                    simple("Futuro simple", tense(8)),
                    compound("Futuro compuesto", aux("hubiere", "hubieres", "hubiere", "hubiéremos", "hubiereis", "hubieren")),
                ),
            ),
            Mood(
                "Imperativo",
                listOf(
                    Tense(
                        "Afirmativo",
                        IMPERATIVE.filter { (i, _) -> i != VOS || imperative[VOS].isNotEmpty() }
                            .map { (i, person) -> VerbRow(person, imperative[i]) },
                    ),
                    Tense(
                        "Negativo",
                        IMPERATIVE.filter { (i, _) -> i != VOS && imperative.any { it.isNotEmpty() } }
                            .map { (i, person) -> VerbRow(person, subjunctive[i].ifNotEmpty { "no $it" }) },
                    ),
                ),
            ),
            Mood(
                "Formas no personales",
                listOf(
                    Tense(
                        "Simples",
                        listOf(
                            VerbRow("infinitivo", infinitive),
                            VerbRow("gerundio", gerund.joined()),
                            VerbRow("participio", participle.joined()),
                        ),
                    ),
                    Tense(
                        "Compuestas",
                        listOf(
                            VerbRow("infinitivo", participle.joined().ifNotEmpty { "haber$se $it" }),
                            VerbRow("gerundio", participle.joined().ifNotEmpty { (if (reflexive) "habiéndose" else "habiendo") + " $it" }),
                        ),
                    ),
                ),
            ),
        )
    }

    private fun aux(yo: String, tu: String, el: String, nosotros: String, vosotros: String, ellos: String) =
        listOf(yo, tu, tu, el, nosotros, vosotros, ellos)

    private companion object {
        const val VOS = 2
        val PERSONS = listOf("yo", "tú", "vos", "él/ella/usted", "nosotros/-as", "vosotros/-as", "ellos/ellas/ustedes")
        val PRONOUNS = listOf("me", "te", "te", "se", "nos", "os", "se")
        val IMPERATIVE = listOf(1 to "tú", 2 to "vos", 3 to "usted", 4 to "nosotros/-as", 5 to "vosotros/-as", 6 to "ustedes")
    }
}

/** Order of the stored cells: 4 non-finite forms, 5 tenses of 6 persons, auxiliary verb. */
private class GermanConjugation(word: String, private val cells: List<String>) {
    private val infinitive = cells[0].alternatives().firstOrNull() ?: word
    private val withZu = cells[1].alternatives().joined().ifEmpty { "zu $infinitive" }
    private val participle = cells[3].alternatives().joined()
    private val auxiliaries = cells.getOrElse(34) { "" }.alternatives().ifEmpty { listOf("haben") }

    private fun tense(index: Int) = List(6) { cells.getOrElse(4 + index * 6 + it) { "" }.alternatives().joined() }

    private fun simple(name: String, forms: List<String>) = Tense(name, PERSONS.zip(forms, ::VerbRow))

    /** "habe / bin" + "abgefahren" */
    private fun perfect(name: String, haben: List<String>, sein: List<String>) = Tense(
        name,
        PERSONS.indices.map { i ->
            val aux = auxiliaries.map { if (it == "sein") sein[i] else haben[i] }.joined()
            VerbRow(PERSONS[i], participle.ifNotEmpty { "$aux $it" })
        },
    )

    private fun future(name: String, werden: List<String>, rest: String) =
        Tense(name, PERSONS.indices.map { i -> VerbRow(PERSONS[i], rest.ifNotEmpty { "${werden[i]} $it" }) })

    fun moods(): List<Mood> {
        val subjunctive1 = tense(2)
        val imperative = tense(4)
        val perfectInfinitive = participle.ifNotEmpty { "$it ${auxiliaries.joined()}" }
        // "fahren ab" -> "fahren Sie ab"
        val formal = subjunctive1[5].substringBefore(SEPARATOR).ifNotEmpty { it.replaceFirst(Regex("^\\S+"), "$0 Sie") }
        val hasImperative = imperative[1].isNotEmpty() || imperative[4].isNotEmpty()
        return listOf(
            Mood(
                "Indikativ",
                listOf(
                    simple("Präsens", tense(0)),
                    simple("Präteritum", tense(1)),
                    perfect("Perfekt", HABEN, SEIN),
                    perfect("Plusquamperfekt", HATTE, WAR),
                    future("Futur I", WERDE, infinitive),
                    future("Futur II", WERDE, perfectInfinitive),
                ),
            ),
            Mood(
                "Konjunktiv II",
                listOf(
                    simple("Präteritum", tense(3)),
                    future("würde-Form", WUERDE, infinitive),
                    perfect("Plusquamperfekt", HAETTE, WAERE),
                    future("Futur II", WUERDE, perfectInfinitive),
                ),
            ),
            Mood(
                "Konjunktiv I",
                listOf(
                    simple("Präsens", subjunctive1),
                    perfect("Perfekt", HABE, SEI),
                    future("Futur I", WERDE_K1, infinitive),
                    future("Futur II", WERDE_K1, perfectInfinitive),
                ),
            ),
            Mood(
                "Imperativ",
                listOf(
                    Tense(
                        "Präsens",
                        if (!hasImperative) emptyList() else listOf(
                            VerbRow("du", imperative[1]),
                            VerbRow("ihr", imperative[4]),
                            VerbRow("Sie", formal),
                        ),
                    ),
                ),
            ),
            Mood(
                "Infinite Formen",
                listOf(
                    Tense(
                        "Infinitiv & Partizip",
                        listOf(
                            VerbRow("Infinitiv", infinitive),
                            VerbRow("mit zu", withZu),
                            VerbRow("Infinitiv Perfekt", perfectInfinitive),
                            VerbRow("Partizip I", cells[2].alternatives().joined()),
                            VerbRow("Partizip II", participle),
                        ),
                    ),
                ),
            ),
        )
    }

    private companion object {
        val PERSONS = listOf("ich", "du", "er/sie/es", "wir", "ihr", "sie/Sie")
        val HABEN = listOf("habe", "hast", "hat", "haben", "habt", "haben")
        val SEIN = listOf("bin", "bist", "ist", "sind", "seid", "sind")
        val HATTE = listOf("hatte", "hattest", "hatte", "hatten", "hattet", "hatten")
        val WAR = listOf("war", "warst", "war", "waren", "wart", "waren")
        val HABE = listOf("habe", "habest", "habe", "haben", "habet", "haben")
        val SEI = listOf("sei", "seist", "sei", "seien", "seiet", "seien")
        val HAETTE = listOf("hätte", "hättest", "hätte", "hätten", "hättet", "hätten")
        val WAERE = listOf("wäre", "wärst", "wäre", "wären", "wärt", "wären")
        val WERDE = listOf("werde", "wirst", "wird", "werden", "werdet", "werden")
        val WERDE_K1 = listOf("werde", "werdest", "werde", "werden", "werdet", "werden")
        val WUERDE = listOf("würde", "würdest", "würde", "würden", "würdet", "würden")
    }
}

private inline fun String.ifNotEmpty(transform: (String) -> String) = if (isEmpty()) this else transform(this)
