package io.github.arturosource.esde.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.arturosource.esde.Entry
import io.github.arturosource.esde.R
import io.github.arturosource.esde.core.FormTable
import io.github.arturosource.esde.core.Lang
import io.github.arturosource.esde.core.adjectiveTables
import io.github.arturosource.esde.core.nounTable
import kotlinx.coroutines.launch

private enum class Page(@StringRes val title: Int) {
    MEANING(R.string.meaning), CONJUGATION(R.string.conjugation), DECLENSION(R.string.declension), EXAMPLES(R.string.examples)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryScreen(model: EntryViewModel, form: String?, openEntry: (Int, String?) -> Unit, back: () -> Unit) {
    val entry by model.entry.collectAsStateWithLifecycle()
    val saved by model.saved.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val word = entry?.headword
                    if (word != null) Column {
                        Text(
                            word.colorTitle(),
                            modifier = Modifier.testTag("title"),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            listOf(word.ipa, word.grammar()).filter { it.isNotEmpty() }.joinToString("  ·  "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = { IconButton(back) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) } },
                actions = {
                    entry?.let { LangBadge(it.headword.lang) }
                    IconButton(model::toggleSaved) {
                        Icon(
                            painterResource(if (saved) R.drawable.ic_bookmark else R.drawable.ic_bookmark_border),
                            contentDescription = stringResource(if (saved) R.string.remove_saved else R.string.save_word),
                            tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
    ) { padding ->
        entry?.let { EntryPages(it, form, padding, openEntry) }
    }
}

@Composable
private fun EntryPages(entry: Entry, form: String?, padding: PaddingValues, openEntry: (Int, String?) -> Unit) {
    val tables = remember(entry) { entry.formTables() }
    val pages = remember(entry) {
        listOfNotNull(
            Page.MEANING,
            Page.CONJUGATION.takeIf { entry.verb != null },
            Page.DECLENSION.takeIf { tables.isNotEmpty() },
            Page.EXAMPLES.takeIf { entry.examples.isNotEmpty() },
        )
    }
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        if (pages.size > 1) {
            PrimaryTabRow(pager.currentPage) {
                pages.forEachIndexed { i, page ->
                    TextTab(stringResource(page.title), selected = pager.currentPage == i) {
                        scope.launch { pager.animateScrollToPage(i) }
                    }
                }
            }
        }
        val inner = PaddingValues(bottom = padding.calculateBottomPadding() + 24.dp)
        HorizontalPager(pager, Modifier.fillMaxSize()) { i ->
            when (pages[i]) {
                Page.MEANING -> MeaningPage(entry, inner, openEntry)
                Page.CONJUGATION -> ConjugationPage(entry.verb!!, form, inner)
                Page.DECLENSION -> DeclensionPage(entry, tables, inner)
                Page.EXAMPLES -> ExamplesPage(entry, inner)
            }
        }
    }
}

private fun Entry.formTables(): List<FormTable> {
    if (headword.lang != Lang.DE) return emptyList()
    return listOfNotNull(nounTable(headword.gender, detail.declension)) + adjectiveTables(detail.adjective.getOrElse(2) { "" })
}
