package io.github.arturosource.esde.core

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import java.io.File
import java.util.zip.GZIPInputStream

/** The database that ships in the APK, unpacked once per test run. */
object TestDictionary {
    private val file: File by lazy {
        File.createTempFile("dictionary", ".db").apply {
            deleteOnExit()
            GZIPInputStream(File(System.getProperty("dictionary.asset")).inputStream(), 1 shl 16).use { input ->
                outputStream().use { input.copyTo(it, 1 shl 18) }
            }
            val start = System.nanoTime()
            BundledSQLiteDriver().open(path).use(Dictionary::indexSentences)
            println("PERF sentence index built in ${(System.nanoTime() - start) / 1_000_000} ms")
        }
    }

    val dictionary: Dictionary by lazy { Dictionary(BundledSQLiteDriver().open(file.path, SQLITE_OPEN_READONLY)) }

    fun entry(lang: Lang, word: String, pos: Pos, gender: String? = null): Headword =
        dictionary.search(word).map { it.headword }
            .first { it.lang == lang && it.word == word && it.pos == pos && (gender == null || it.gender.code == gender) }
}
