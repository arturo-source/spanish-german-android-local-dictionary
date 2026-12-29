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
    }

    fun list(c: Collection, limit: Int = 500): List<Headword> = db.prepare(
        "SELECT entry, lang, pos, gender, word, ipa, summary FROM ${c.table} ORDER BY at DESC LIMIT $limit",
    ).use { s ->
        buildList {
            while (s.step()) add(
                Headword(
                    s.getLong(0).toInt(), Lang.entries[s.getLong(1).toInt()], Pos.of(s.getLong(2).toInt()),
                    Gender(s.getText(3)), s.getText(4), s.getText(5), s.getText(6),
                ),
            )
        }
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
}
