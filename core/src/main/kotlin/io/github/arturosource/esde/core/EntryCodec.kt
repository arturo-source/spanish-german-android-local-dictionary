package io.github.arturosource.esde.core

/** Reads the binary records written by `tools/dictionary/codec.py`. */
internal class EntryReader(private val bytes: ByteArray) {
    private var at = 0

    fun int(): Int {
        var result = 0
        var shift = 0
        while (true) {
            val b = bytes[at++].toInt()
            result = result or ((b and 127) shl shift)
            if (b >= 0) return result
            shift += 7
        }
    }

    fun string(): String {
        val length = int()
        if (length == 0) return ""
        return String(bytes, at, length, Charsets.UTF_8).also { at += length }
    }

    inline fun <T> list(read: () -> T): List<T> {
        val size = int()
        if (size == 0) return emptyList()
        return ArrayList<T>(size).apply { repeat(size) { add(read()) } }
    }

    fun link(): Link {
        val flags = bytes[at++].toInt()
        val word = string()
        return Link(
            word = word,
            gender = Gender(GENDERS[flags and 7]),
            id = if (flags and 32 != 0) int() else 0,
            region = REGIONS[flags shr 3 and 3],
        )
    }

    /** Front-coded strings: each one only stores what differs from the previous one. */
    fun cells(base: String): List<String> {
        var previous = base
        return list {
            val shared = int()
            val suffix = string()
            val cell = if (shared == 0) suffix else previous.substring(0, shared) + suffix
            if (cell.isNotEmpty()) previous = cell
            cell
        }
    }

    fun detail(word: String, labels: List<String>) = Detail(
        translations = list { link() },
        senses = list {
            Sense(
                definition = string(),
                labels = list { labels[int()] },
                translations = list { link() },
                synonyms = list { link() },
                antonyms = list { link() },
                example = string(),
            )
        },
        synonyms = list { link() },
        antonyms = list { link() },
        phrases = list { Phrase(string(), string(), int()) },
        declension = cells(word),
        adjective = cells(word),
        forms = cells(word),
        exampleIds = list { int() },
    )

    private companion object {
        val GENDERS = arrayOf("", "m", "f", "mf", "n", "mn", "fn", "mfn")
        val REGIONS = arrayOf(Region.ANY, Region.SPAIN, Region.AMERICA, Region.ANY)
    }
}
