package io.github.arturosource.esde.core

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.execSQL

/**
 * History and saved words, in their own file so that updating the dictionary never touches them.
 * Rows keep everything needed to draw the lists without opening the dictionary at all.
 */
class UserData(private val db: SQLiteConnection) : AutoCloseable {
    enum class Collection(internal val table: String) { HISTORY("history"), SAVED("saved") }

    init {
        db.execSQL("PRAGMA journal_mode=WAL")
        db.execSQL("PRAGMA synchronous=NORMAL")
        for (c in Collection.entries) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS ${c.table}(lang INTEGER, word TEXT, pos INTEGER, gender TEXT, ipa TEXT, " +
                    "summary TEXT, entry INTEGER, at INTEGER, PRIMARY KEY(lang, word, pos, gender)) WITHOUT ROWID",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS ${c.table}_at ON ${c.table}(at)")
        }
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS review(lang INTEGER, word TEXT, pos INTEGER, gender TEXT, " +
                "box INTEGER, due INTEGER, PRIMARY KEY(lang, word, pos, gender)) WITHOUT ROWID",
        )
    }

    fun list(c: Collection, limit: Int = 500): List<Headword> = db.prepare(
        "SELECT entry, lang, pos, gender, word, ipa, summary FROM ${c.table} ORDER BY at DESC LIMIT $limit",
    ).use { it.headwords() }

    /** Saved words to review now: the ones already started first, by due date, and then the new ones. */
    fun due(now: Long = System.currentTimeMillis()): List<Headword> = db.prepare(
        "SELECT entry, lang, pos, gender, word, ipa, summary FROM saved LEFT JOIN review USING(lang, word, pos, gender) " +
            "WHERE summary <> '' AND (due IS NULL OR due <= ?) ORDER BY due IS NULL, due, at",
    ).use { s ->
        s.bindLong(1, now)
        s.headwords()
    }

    /** Leitner boxes: each right answer moves the word to a longer interval and a wrong one to the start. */
    fun review(w: Headword, known: Boolean, now: Long = System.currentTimeMillis()) {
        val box = if (known) minOf(box(w) + 1, INTERVALS.lastIndex) else 0
        // A few hours less, so that reviewing every day at about the same time works.
        val due = if (box == 0) now else now + INTERVALS[box] * DAY - DAY / 3
        db.prepare("INSERT OR REPLACE INTO review(lang,word,pos,gender,box,due) VALUES(?,?,?,?,?,?)").use { s ->
            s.bindKey(w)
            s.bindLong(5, box.toLong())
            s.bindLong(6, due)
            s.step()
        }
    }

    private fun box(w: Headword): Int =
        db.prepare("SELECT box FROM review WHERE lang=? AND word=? AND pos=? AND gender=?").use { s ->
            s.bindKey(w)
            if (s.step()) s.getLong(0).toInt() else 0
        }

    private fun SQLiteStatement.headwords() = buildList {
        while (step()) add(
            Headword(
                getLong(0).toInt(), Lang.entries[getLong(1).toInt()], Pos.of(getLong(2).toInt()),
                Gender(getText(3)), getText(4), getText(5), getText(6),
            ),
        )
    }

    fun add(c: Collection, w: Headword, now: Long = System.currentTimeMillis()) {
        db.prepare("INSERT OR REPLACE INTO ${c.table}(lang,word,pos,gender,ipa,summary,entry,at) VALUES(?,?,?,?,?,?,?,?)").use { s ->
            s.bindKey(w)
            s.bindText(5, w.ipa)
            s.bindText(6, w.summary)
            s.bindLong(7, w.id.toLong())
            s.bindLong(8, now)
            s.step()
        }
        if (c == Collection.HISTORY) {
            db.execSQL("DELETE FROM history WHERE at < (SELECT at FROM history ORDER BY at DESC LIMIT 1 OFFSET 499)")
        }
    }

    fun remove(c: Collection, w: Headword) {
        db.prepare("DELETE FROM ${c.table} WHERE lang=? AND word=? AND pos=? AND gender=?").use { s ->
            s.bindKey(w)
            s.step()
        }
    }

    /**
     * Takes over the genders corrected by a newer dictionary, which are part of the key, keeping the reviews.
     * [find] looks a noun up in the dictionary. Returns whether anything changed.
     */
    fun updateGenders(find: (Headword) -> Headword?): Boolean {
        val changes = Collection.entries.flatMap { list(it, Int.MAX_VALUE) }
            .filter { it.pos == Pos.NOUN }
            .distinctBy { Triple(it.lang, it.word, it.gender) }
            .mapNotNull { old -> find(old)?.takeIf { it.pos == old.pos && it.gender != old.gender }?.let { old to it.gender } }
        if (changes.isEmpty()) return false
        db.execSQL("BEGIN")
        for ((word, gender) in changes) {
            for (table in Collection.entries.map { it.table } + "review") {
                // The corrected word may be there already: that row wins.
                db.prepare("UPDATE OR IGNORE $table SET gender=?5 WHERE lang=?1 AND word=?2 AND pos=?3 AND gender=?4").use { s ->
                    s.bindKey(word)
                    s.bindText(5, gender.code)
                    s.step()
                }
                db.prepare("DELETE FROM $table WHERE lang=? AND word=? AND pos=? AND gender=?").use { s ->
                    s.bindKey(word)
                    s.step()
                }
            }
        }
        db.execSQL("COMMIT")
        return true
    }

    fun clear(c: Collection) = db.execSQL("DELETE FROM ${c.table}")

    fun contains(c: Collection, w: Headword): Boolean =
        db.prepare("SELECT 1 FROM ${c.table} WHERE lang=? AND word=? AND pos=? AND gender=?").use { s ->
            s.bindKey(w)
            s.step()
        }

    override fun close() = db.close()

    private fun SQLiteStatement.bindKey(w: Headword) {
        bindLong(1, w.lang.ordinal.toLong())
        bindText(2, w.word)
        bindLong(3, w.pos.ordinal + 1L)
        bindText(4, w.gender.code)
    }

    private companion object {
        const val DAY = 86_400_000L
        val INTERVALS = intArrayOf(0, 1, 3, 7, 16, 35, 90)
    }
}
