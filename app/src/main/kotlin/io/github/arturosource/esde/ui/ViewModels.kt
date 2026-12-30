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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Results(val query: String, val hits: List<Hit>, val sentences: List<Example>)

class SearchViewModel(val repository: Repository) : ViewModel() {
    val query = TextFieldState()

    /** Null while nothing has been typed. There is no debounce: a search is faster than one frame. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val results: StateFlow<Results?> = snapshotFlow { query.text.toString() }
        .mapLatest { text -> if (text.isBlank()) null else results(text.trim()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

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
