package io.github.arturosource.esde.core

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.execSQL

/**
 * Read-only access to the dictionary. Not thread safe: use it from a single thread.
 *
 * Why it is fast:
 *  - Entry ids are assigned by descending usefulness, so "the 40 best matches" is "the first 40 rowids".
 *    FTS5 returns rowids in order, hence every query stops after a handful of steps and never sorts.
 *  - `word_fts` has prefix indexes for 1-3 letters, the only prefixes that match thousands of words.
 *  - Everything a result row shows is in `entry`; everything the detail screen shows is one blob.
 *  - Statements are compiled once and reused for every keystroke.
 */
class Dictionary(private val db: SQLiteConnection) : AutoCloseable {
    private val statements = HashMap<String, SQLiteStatement>()
    private val labels: List<String>

    init {
        // The file never changes: read it straight from the page cache instead of copying pages.
        db.execSQL("PRAGMA mmap_size=268435456")
        db.execSQL("PRAGMA temp_store=MEMORY")
        labels = query("SELECT v FROM meta WHERE k='labels'") { getText(0) }.single().split('\n')
    }

    /** Best matches for what has been typed so far, in either language. */
    fun search(text: String, limit: Int = 40): List<Hit> {
        val key = Normalizer.key(text)
        if (key.isEmpty()) return emptyList()
        val typed = text.trim()

        val exact = query("$ENTRY WHERE e.key=? ORDER BY e.id LIMIT 12", { bindText(1, key) }) { Hit(headword()) }
        // "fui" -> ir, "Häuser" -> Haus, "fährt ab" -> abfahren
        val inflected = query(
            "$ENTRY JOIN form_fts f ON f.rowid=e.id WHERE form_fts MATCH ? ORDER BY f.rowid LIMIT 8",
            { bindText(1, "\"${key.replace(" ", "")}\"") },
        ) { Hit(headword(), typed) }
        val prefix = query(
            "$ENTRY JOIN word_fts f ON f.rowid=e.id WHERE word_fts MATCH ? ORDER BY f.rowid LIMIT ?",
            {
                bindText(1, key.split(' ').joinToString(" ") { "\"$it\"" } + "*")
                bindLong(2, limit.toLong())
            },
        ) { Hit(headword()) }

        // An exact headword wins, unless it is an obscure word that hides a very common form.
        val top = (exact + inflected).sortedBy { hit ->
            when {
                hit.form != null -> hit.headword.id
                hit.headword.word.equals(typed, ignoreCase = true) -> hit.headword.id / 60
                else -> hit.headword.id / 20
            }
        }
        val hits = (top + prefix).distinctBy { it.headword.id }
        return hits.ifEmpty { similar(key) }.take(limit)
    }

    /** "Did you mean": closest headwords with the same first letter. Only runs when nothing matches. */
    private fun similar(key: String): List<Hit> {
        if (key.length < 3) return emptyList()
        val max = if (key.length < 6) 1 else 2
        val first = key[0]
        return query(
            "SELECT id, key FROM entry WHERE key>=? AND key<? AND length(key) BETWEEN ? AND ?",
            {
                bindText(1, first.toString())
                bindText(2, (first + 1).toString())
                bindLong(3, (key.length - max).toLong())
                bindLong(4, (key.length + max).toLong())
            },
        ) { getLong(0).toInt() to editDistance(key, getText(1), max) }
            .filter { it.second <= max }
            .sortedWith(compareBy({ it.second }, { it.first }))
            .take(12)
            .mapNotNull { (id, _) -> headword(id)?.let(::Hit) }
    }

    /** Example sentences that contain every word of [text], in either language; shortest first. */
    fun sentences(text: String, limit: Int = 15): List<Example> {
        val key = Normalizer.key(text)
        if (key.length < 3) return emptyList()
        return query(
            "SELECT x.es, x.de, x.credit FROM sentence_fts f JOIN example x ON x.id=f.rowid WHERE sentence_fts MATCH ? " +
                "ORDER BY length(x.es)+length(x.de) LIMIT ?",
            {
                val terms = key.split(' ').joinToString(" ") { "\"$it\"" } + "*"
                bindText(1, "es:($terms) OR de:($terms)")
                bindLong(2, limit.toLong())
            },
        ) { Example(getText(0), getText(1), getText(2)) }
    }

    fun headword(id: Int): Headword? =
        query("$ENTRY WHERE e.id=?", { bindLong(1, id.toLong()) }) { headword() }.firstOrNull()

    /** Finds an entry saved with an older version of the dictionary, whose ids may have changed. */
    fun find(lang: Lang, word: String, pos: Pos, gender: Gender): Headword? =
        query("$ENTRY WHERE e.key=? ORDER BY e.id", { bindText(1, Normalizer.key(word)) }) { headword() }
            .filter { it.lang == lang && it.word == word }
            .minByOrNull { (if (it.pos == pos) 0 else 2) + (if (it.gender == gender) 0 else 1) }

    fun detail(headword: Headword): Detail? =
        query("SELECT body FROM detail WHERE id=?", { bindLong(1, headword.id.toLong()) }) {
            EntryReader(getBlob(0)).detail(headword.word, labels)
        }.firstOrNull()

    fun verbTable(headword: Headword): VerbTable? =
        query("SELECT forms FROM verb WHERE id=?", { bindLong(1, headword.id.toLong()) }) {
            VerbTable.of(headword.lang, headword.word, EntryReader(getBlob(0)).cells(headword.word))
        }.firstOrNull()

    fun examples(ids: List<Int>): List<Example> = ids.mapNotNull { id ->
        query("SELECT es, de, credit FROM example WHERE id=?", { bindLong(1, id.toLong()) }) {
            Example(getText(0), getText(1), getText(2))
        }.firstOrNull()
    }

    fun meta(key: String): String? =
        query("SELECT v FROM meta WHERE k=?", { bindText(1, key) }) { getText(0) }.firstOrNull()

    override fun close() {
        statements.values.forEach { it.close() }
        statements.clear()
        db.close()
    }

    private inline fun <T> query(
        sql: String,
        bind: SQLiteStatement.() -> Unit = {},
        read: SQLiteStatement.() -> T,
    ): List<T> {
        val statement = statements.getOrPut(sql) { db.prepare(sql) }
        try {
            statement.bind()
            val rows = ArrayList<T>()
            while (statement.step()) rows += statement.read()
            return rows
        } finally {
            statement.reset()
        }
    }

    private fun SQLiteStatement.headword() = Headword(
        id = getLong(0).toInt(),
        lang = Lang.entries[getLong(1).toInt()],
        pos = Pos.of(getLong(2).toInt()),
        gender = Gender(getText(3)),
        word = getText(4),
        ipa = getText(5),
        summary = getText(6),
    )

    companion object {
        /**
         * Adds the full-text index of the example sentences to a freshly unpacked database. Building it on
         * the phone takes a moment, once, and keeps several MB out of the APK.
         */
        fun indexSentences(db: SQLiteConnection) {
            db.execSQL("PRAGMA synchronous=OFF")
            db.execSQL("BEGIN")
            db.execSQL("CREATE VIRTUAL TABLE sentence_fts USING fts5(es, de, content='', columnsize=0, detail=column, tokenize='ascii')")
            db.prepare("SELECT id, es, de FROM example ORDER BY id").use { read ->
                db.prepare("INSERT INTO sentence_fts(rowid, es, de) VALUES(?,?,?)").use { write ->
                    while (read.step()) {
                        write.bindLong(1, read.getLong(0))
                        write.bindText(2, Normalizer.key(read.getText(1)))
                        write.bindText(3, Normalizer.key(read.getText(2)))
                        write.step()
                        write.reset()
                    }
                }
            }
            db.execSQL("COMMIT")
        }

        private const val ENTRY = "SELECT e.id, e.lang, e.pos, e.gender, e.word, e.ipa, e.summary FROM entry e"
    }
}

/** Levenshtein distance (a swapped pair counts as one), or `max + 1` as soon as it exceeds [max]. */
internal fun editDistance(a: String, b: String, max: Int): Int {
    if (kotlin.math.abs(a.length - b.length) > max) return max + 1
    var beforePrevious = IntArray(b.length + 1)
    var previous = IntArray(b.length + 1) { it }
    var current = IntArray(b.length + 1)
    for (i in 1..a.length) {
        current[0] = i
        var best = i
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            var d = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d = minOf(d, beforePrevious[j - 2] + 1)
            current[j] = d
            if (d < best) best = d
        }
        if (best > max) return max + 1
        val recycled = beforePrevious
        beforePrevious = previous
        previous = current
        current = recycled
    }
    return previous[b.length]
}
