package io.github.arturosource.esde.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.arturosource.esde.Entry
import io.github.arturosource.esde.Repository
import io.github.arturosource.esde.core.Example
import io.github.arturosource.esde.core.Headword
import io.github.arturosource.esde.core.Hit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class Results(val query: String, val hits: List<Hit>, val sentences: List<Example>)

class SearchViewModel(val repository: Repository) : ViewModel() {
    val query = TextFieldState()

    /** Null while nothing has been typed. There is no debounce: a search is faster than one frame. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val results: StateFlow<Results?> = snapshotFlow { query.text.toString() }
        .mapLatest { text -> if (text.isBlank()) null else results(text.trim()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Counted again every time the screen comes back, because words become due as time goes by. */
    val dueCount: Flow<Int> = repository.saved.map { repository.dueWords().size }

    fun setQuery(text: String) = query.setTextAndPlaceCursorAtEnd(text)

    fun clear() = query.clearText()

    /** Sentences are only useful for phrases or when there are few words to show. */
    private suspend fun results(text: String): Results {
        val hits = repository.search(text)
        val wanted = ' ' in text || hits.size < 10
        return Results(text, hits, if (wanted) repository.sentences(text) else emptyList())
    }

    fun openStored(word: Headword, open: (Int, String?) -> Unit) {
        viewModelScope.launch { repository.resolve(word)?.let { open(it, null) } }
    }
}

/** One review session: words that were not known come back at the end until they are. */
class ReviewViewModel(private val repository: Repository) : ViewModel() {
    data class Session(val queue: List<Headword>, val revealed: Boolean = false, val done: Int = 0)

    val session: StateFlow<Session?> field = MutableStateFlow<Session?>(null)

    init {
        viewModelScope.launch { session.value = Session(repository.dueWords()) }
    }

    fun reveal() = session.update { it?.copy(revealed = true) }

    fun answer(known: Boolean) {
        val current = session.value ?: return
        val word = current.queue.firstOrNull() ?: return
        repository.recordReview(word, known)
        val rest = current.queue.drop(1)
        session.value = if (known) Session(rest, done = current.done + 1) else Session(rest + word, done = current.done)
    }
}

class EntryViewModel(private val repository: Repository, id: Int) : ViewModel() {
    val entry: StateFlow<Entry?> field = MutableStateFlow<Entry?>(null)

    val saved: StateFlow<Boolean> = combine(entry, repository.saved) { entry, list ->
        entry != null && list.orEmpty().any { it.sameAs(entry.headword) }
    }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        viewModelScope.launch {
            val loaded = repository.entry(id) ?: return@launch
            entry.value = loaded
            repository.recordVisit(loaded.headword)
        }
    }

    fun toggleSaved() {
        entry.value?.let { repository.setSaved(it.headword, !saved.value) }
    }

    private fun Headword.sameAs(other: Headword) =
        word == other.word && lang == other.lang && pos == other.pos && gender == other.gender
}
