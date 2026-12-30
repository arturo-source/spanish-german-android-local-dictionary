package io.github.arturosource.esde.core

enum class Lang { ES, DE }

/** The order matches `POS_IDS` in tools/dictionary/build.py. */
enum class Pos {
    NOUN, NAME, VERB, ADJECTIVE, ADVERB, PRONOUN, PREPOSITION, CONJUNCTION, INTERJECTION, NUMERAL, DETERMINER, PARTICLE,
    PHRASE, CONTRACTION, ABBREVIATION, PREFIX, SUFFIX, OTHER;

    companion object {
        fun of(id: Int): Pos = entries.getOrElse(id - 1) { OTHER }
    }
}

/** "m", "f", "n" or a combination such as "mf". */
@JvmInline
value class Gender(val code: String) {
    /** In Spanish it depends on the [word] too: "la casa", but "el agua". */
    fun article(lang: Lang, word: String): String = when (lang) {
        Lang.DE -> code.map { DE.getValue(it) }.joinToString("/")
        Lang.ES -> spanishArticle(word, this)
    }

    private companion object {
        val DE = mapOf('m' to "der", 'f' to "die", 'n' to "das")
    }
}

/** What a result list needs; [summary] holds the main translations. */
data class Headword(
    val id: Int,
    val lang: Lang,
    val pos: Pos,
    val gender: Gender,
    val word: String,
    val ipa: String,
    val summary: String,
)

/** [form] is the inflected form that led here: "fui" for "ir". */
data class Hit(val headword: Headword, val form: String? = null)

enum class Region { ANY, SPAIN, AMERICA }

/** Another word; [id] is 0 when the dictionary has no entry for it. */
data class Link(val word: String, val gender: Gender, val id: Int, val region: Region)

data class Sense(
    val definition: String,
    val labels: List<String>,
    val translations: List<Link>,
    val synonyms: List<Link>,
    val antonyms: List<Link>,
    val example: String,
)

data class Phrase(val text: String, val meaning: String, val id: Int)

data class Detail(
    val translations: List<Link>,
    val senses: List<Sense>,
    val synonyms: List<Link>,
    val antonyms: List<Link>,
    val phrases: List<Phrase>,
    /** German nouns: nominative, genitive, dative, accusative; singular then plural. */
    val declension: List<String>,
    /** German adjectives: comparative, superlative, inflection stem. */
    val adjective: List<String>,
    /** Spanish nouns and adjectives: plural, feminine, feminine plural. */
    val forms: List<String>,
    val exampleIds: List<Int>,
)

/** A sentence pair from Tatoeba. [credit] looks like "123:author 456:author". */
data class Example(val es: String, val de: String, val credit: String)
