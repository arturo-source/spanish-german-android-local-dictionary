package io.github.arturosource.esde

import android.content.Context
import android.os.Process
import android.util.Log
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import io.github.arturosource.esde.core.Detail
import io.github.arturosource.esde.core.Dictionary
import io.github.arturosource.esde.core.Example
import io.github.arturosource.esde.core.Headword
import io.github.arturosource.esde.core.Hit
import io.github.arturosource.esde.core.UserData
import io.github.arturosource.esde.core.UserData.Collection
import io.github.arturosource.esde.core.VerbTable
import java.util.concurrent.Executors
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the detail screen shows, loaded in one go. */
data class Entry(
    val headword: Headword,
    val detail: Detail,
    val verb: VerbTable?,
    val examples: List<Example>,
)

sealed interface DictionaryState {
    /** [progress] is null while it is simply being opened, which takes a few milliseconds. */
    data class Preparing(val progress: Float?) : DictionaryState
    data object Ready : DictionaryState
    data object Failed : DictionaryState
}

/**
 * Owns both databases. Each one lives on its own thread: queries take well under a millisecond, so one
 * warm connection with compiled statements beats a pool, and the history is available at once even
 * while the dictionary is being unpacked for the first time.
 */
class Repository(private val context: Context) {
    private val dictionaryThread = thread("dictionary")
    private val userThread = thread("user-data")
    private val scope = CoroutineScope(SupervisorJob())
    private val driver = BundledSQLiteDriver()
    val settings = Settings(context)

    private val dictionary = CompletableDeferred<Dictionary>()
    private val userData by lazy {
        val file = context.getDatabasePath("user.db").apply { parentFile?.mkdirs() }
        UserData(driver.open(file.path))
    }

    val state: StateFlow<DictionaryState> field = MutableStateFlow<DictionaryState>(DictionaryState.Preparing(null))
    val history: StateFlow<List<Headword>?> field = MutableStateFlow<List<Headword>?>(null)
    val saved: StateFlow<List<Headword>?> field = MutableStateFlow<List<Headword>?>(null)

    fun start() {
        scope.launch(userThread) {
            history.value = userData.list(Collection.HISTORY)
            saved.value = userData.list(Collection.SAVED)
        }
        scope.launch(dictionaryThread) {
            try {
                val file = DictionaryFile(context).prepare { state.value = DictionaryState.Preparing(it) }
                val opened = Dictionary(driver.open(file.path, SQLITE_OPEN_READONLY))
                opened.search("a") // compiles the statements and brings the index root into memory
                dictionary.complete(opened)
                state.value = DictionaryState.Ready
                updateGenders()
            } catch (e: Exception) {
                Log.e("Repository", "Cannot prepare the dictionary", e)
                state.value = DictionaryState.Failed
            }
        }
    }

    /** The history and the saved words keep the gender that an older dictionary gave them. */
    private fun updateGenders() = scope.launch(userThread) {
        val stored = (userData.list(Collection.HISTORY) + userData.list(Collection.SAVED, Int.MAX_VALUE)).distinct()
        val current = read { stored.associateWith { find(it.lang, it.word, it.pos, it.gender) } }
        if (userData.updateGenders(current::get)) {
            history.value = userData.list(Collection.HISTORY)
            saved.value = userData.list(Collection.SAVED)
        }
    }

    suspend fun search(text: String): List<Hit> = read { search(text) }

    suspend fun sentences(text: String): List<Example> = read { sentences(text) }

    suspend fun entry(id: Int): Entry? = read {
        val headword = headword(id) ?: return@read null
        val detail = detail(headword) ?: return@read null
        Entry(headword, detail, verbTable(headword), examples(detail.exampleIds))
    }

    /** Current id of an entry stored in the history, perhaps by an older version of the dictionary. */
    suspend fun resolve(stored: Headword): Int? = read {
        headword(stored.id)?.takeIf { it.word == stored.word && it.lang == stored.lang && it.pos == stored.pos }?.id
            ?: find(stored.lang, stored.word, stored.pos, stored.gender)?.id
    }

    suspend fun meta(key: String): String? = read { meta(key) }

    fun recordVisit(word: Headword) = updateUserData(Collection.HISTORY) { add(Collection.HISTORY, word) }

    fun setSaved(word: Headword, value: Boolean) = updateUserData(Collection.SAVED) {
        if (value) add(Collection.SAVED, word) else remove(Collection.SAVED, word)
    }

    fun removeFromHistory(word: Headword) = updateUserData(Collection.HISTORY) { remove(Collection.HISTORY, word) }

    fun clearHistory() = updateUserData(Collection.HISTORY) { clear(Collection.HISTORY) }

    suspend fun dueWords(): List<Headword> = withContext(userThread) { userData.due() }

    fun recordReview(word: Headword, known: Boolean) {
        scope.launch(userThread) { userData.review(word, known) }
    }

    private fun updateUserData(collection: Collection, change: UserData.() -> Unit) {
        scope.launch(userThread) {
            userData.change()
            val target = if (collection == Collection.HISTORY) history else saved
            target.value = userData.list(collection)
        }
    }

    private suspend fun <T> read(block: Dictionary.() -> T): T {
        val db = dictionary.await()
        return withContext(dictionaryThread) { db.block() }
    }

    private fun thread(name: String) = Executors.newSingleThreadExecutor { task ->
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_DISPLAY)
            task.run()
        }, name)
    }.asCoroutineDispatcher()
}
