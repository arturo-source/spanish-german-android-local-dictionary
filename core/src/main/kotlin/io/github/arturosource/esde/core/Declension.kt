package io.github.arturosource.esde.core

/** A noun, or an adjective without article, after "der/die/das" or after "ein/kein/mein". */
enum class Declension { NOUN, STRONG, WEAK, MIXED }

/** A small table: header row and labelled rows. */
data class FormTable(val type: Declension, val columns: List<String>, val rows: List<Pair<String, List<String>>>)

/**
 * In the order of German courses for foreigners. The number is the position in the data, which follows the
 * traditional order of German grammars (1. Fall, 2. Fall...).
 */
private val CASES = listOf("Nominativ" to 0, "Akkusativ" to 3, "Dativ" to 2, "Genitiv" to 1)

/** German noun: "das Haus", "des Hauses"... */
fun nounTable(gender: Gender, cells: List<String>): FormTable? {
    if (cells.size != 8 || cells.all { it.isEmpty() }) return null
    val singular = gender.code.firstOrNull()?.let { ARTICLES.getValue(it) }
    fun cell(article: String?, form: String) = when {
        form.isEmpty() -> "–"
        article == null -> form.replace("/", SEPARATOR)
        else -> "$article ${form.replace("/", SEPARATOR)}"
    }
    return FormTable(
        Declension.NOUN,
        listOf("Singular", "Plural"),
        CASES.map { (case, i) ->
            case to listOf(cell(singular?.get(i), cells[i]), cell(ARTICLES.getValue('p')[i], cells[4 + i]))
        },
    )
}

/** German adjective: strong, weak and mixed declension from the inflection stem ("dunkl", "schön"). */
fun adjectiveTables(stem: String): List<FormTable> {
    if (stem.isEmpty()) return emptyList()
    val columns = listOf("Mask.", "Fem.", "Neutr.", "Plural")
    return ENDINGS.map { (type, endings) ->
        FormTable(
            type,
            columns,
            CASES.map { (case, i) -> case to endings[i].split(' ').map { stem + it } },
        )
    }
}

private val ARTICLES = mapOf(
    'm' to listOf("der", "des", "dem", "den"),
    'f' to listOf("die", "der", "der", "die"),
    'n' to listOf("das", "des", "dem", "das"),
    'p' to listOf("die", "der", "den", "die"),
)

private val ENDINGS = listOf(
    Declension.STRONG to listOf("er e es e", "en er en er", "em er em en", "en e es e"),
    Declension.WEAK to listOf("e e e en", "en en en en", "en en en en", "en e e en"),
    Declension.MIXED to listOf("er e es en", "en en en en", "en en en en", "en e es en"),
)
