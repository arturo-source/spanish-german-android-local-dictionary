package io.github.arturosource.esde.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.arturosource.esde.DictionaryState
import io.github.arturosource.esde.R
import io.github.arturosource.esde.core.Headword

private const val HISTORY = 0
private const val SAVED = 1

@Composable
fun SearchScreen(model: SearchViewModel, openEntry: (Int, String?) -> Unit, openAbout: () -> Unit, openReview: () -> Unit) {
    val results by model.results.collectAsStateWithLifecycle()
    val state by model.repository.state.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    var firstTime by rememberSaveable { mutableIntStateOf(1) }

    LaunchedEffect(Unit) {
        if (firstTime == 1) { // ready to type on launch, but do not reopen the keyboard when coming back
            firstTime = 0
            focus.requestFocus()
        }
    }

    fun open(id: Int, form: String?) {
        keyboard?.hide()
        openEntry(id, form)
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding()) {
            SearchField(
                model = model,
                focus = focus,
                onSearch = { results?.hits?.firstOrNull()?.let { open(it.headword.id, it.form) } },
                openAbout = openAbout,
            )
            (state as? DictionaryState.Preparing)?.progress?.let { FirstRun(it) }
            if (state == DictionaryState.Failed) {
                EmptyMessage(stringResource(R.string.dictionary_failed))
            }
            val bottom = WindowInsets.navigationBars.union(WindowInsets.ime).asPaddingValues()
            when (val current = results) {
                null -> Collections(model, bottom, ::open, openReview = {
                    keyboard?.hide()
                    openReview()
                })
                else -> ResultList(current, bottom, ::open)
            }
        }
    }
}

@Composable
private fun SearchField(model: SearchViewModel, focus: FocusRequester, onSearch: () -> Unit, openAbout: () -> Unit) {
    TextField(
        state = model.query,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .focusRequester(focus)
            .testTag("search"),
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (model.query.text.isEmpty()) {
                IconButton(openAbout) { Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings)) }
            } else {
                IconButton({
                    model.clear()
                    focus.requestFocus()
                }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear)) }
            }
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Search,
        ),
        onKeyboardAction = { onSearch() },
    )
}

@Composable
private fun FirstRun(progress: Float) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.preparing), style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().padding(top = 8.dp))
    }
}

@Composable
private fun ResultList(results: Results, padding: PaddingValues, open: (Int, String?) -> Unit) {
    if (results.hits.isEmpty() && results.sentences.isEmpty()) {
        EmptyMessage(stringResource(R.string.no_results, results.query))
        return
    }
    val list = rememberLazyListState()
    LaunchedEffect(results.query) { list.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize().testTag("results"), state = list, contentPadding = padding) {
        items(results.hits, key = { it.headword.id }, contentType = { 0 }) { hit ->
            WordRow(hit.headword, onClick = { open(hit.headword.id, hit.form) }, form = hit.form)
        }
        if (results.sentences.isNotEmpty()) {
            item(key = "sentences", contentType = 1) { SectionTitle(stringResource(R.string.in_sentences)) }
            items(results.sentences, contentType = { 2 }) { ExampleItem(it, spanishFirst = true) }
        }
    }
}

@Composable
private fun Collections(
    model: SearchViewModel,
    padding: PaddingValues,
    open: (Int, String?) -> Unit,
    openReview: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(HISTORY) }
    val history by model.repository.history.collectAsStateWithLifecycle()
    val saved by model.repository.saved.collectAsStateWithLifecycle()
    val due by model.dueCount.collectAsStateWithLifecycle(0)

    PrimaryTabRow(tab) {
        TextTab(stringResource(R.string.history), tab == HISTORY) { tab = HISTORY }
        TextTab(stringResource(R.string.saved), tab == SAVED) { tab = SAVED }
    }
    val words = (if (tab == HISTORY) history else saved) ?: return // still loading: a few milliseconds
    if (words.isEmpty()) {
        EmptyMessage(
            stringResource(if (tab == HISTORY) R.string.history_empty else R.string.saved_empty),
        )
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        if (tab == HISTORY) {
            item(key = "clear", contentType = 1) {
                Column(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalAlignment = Alignment.End) {
                    TextButton(model.repository::clearHistory) { Text(stringResource(R.string.clear_history)) }
                }
            }
        } else {
            item(key = "review", contentType = 2) {
                FilledTonalButton(
                    openReview,
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("review"),
                    enabled = due > 0,
                ) { Text(if (due > 0) stringResource(R.string.review_due, due) else stringResource(R.string.review_done_today)) }
            }
        }
        items(words, key = { it.key() }, contentType = { 0 }) { word ->
            WordRow(word, onClick = { model.openStored(word, open) }, modifier = Modifier.animateItem()) {
                val history = tab == HISTORY
                IconButton({ if (history) model.repository.removeFromHistory(word) else model.repository.setSaved(word, false) }) {
                    Icon(
                        painterResource(if (history) R.drawable.ic_close else R.drawable.ic_bookmark),
                        contentDescription = stringResource(if (history) R.string.remove_history else R.string.remove_saved),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun Headword.key() = "$lang/$pos/${gender.code}/$word"
