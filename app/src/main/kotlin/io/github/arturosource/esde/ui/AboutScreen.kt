package io.github.arturosource.esde.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import io.github.arturosource.esde.BuildConfig
import io.github.arturosource.esde.R
import io.github.arturosource.esde.Repository

private class Source(
    @StringRes val name: Int,
    @StringRes val use: Int,
    val licence: String,
    val url: String,
    @StringRes val licenceUrl: Int,
)

private val Sources = listOf(
    Source(R.string.source_wiktionary, R.string.source_wiktionary_use, "CC BY-SA 4.0", "https://kaikki.org", R.string.url_by_sa),
    Source(R.string.source_wikdict, R.string.source_wikdict_use, "CC BY-SA 4.0", "https://www.wikdict.com", R.string.url_by_sa),
    Source(R.string.source_tatoeba, R.string.source_tatoeba_use, "CC BY 2.0 FR", "https://tatoeba.org", R.string.url_by_fr),
)

/** Settings, and below them the credits of the sources, which have to be easy to find. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(repository: Repository, back: () -> Unit) {
    val facts by produceState<Pair<String?, String?>?>(null) {
        value = repository.meta("built") to repository.meta("entries")
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = { IconButton(back) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item { AppearanceSettings(repository.settings) }
            item { SectionTitle(stringResource(R.string.about)) }
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text(stringResource(R.string.app_name) + " " + BuildConfig.VERSION_NAME, style = MaterialTheme.typography.titleLarge)
                    Text(
                        facts?.let { (built, entries) -> stringResource(R.string.about_facts, built.orEmpty(), entries.orEmpty()) }.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        stringResource(R.string.about_offline),
                        Modifier.padding(vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Link(stringResource(R.string.source_code), "https://github.com/arturo-source/spanish-german-android-local-dictionary")
                }
            }
            item { SectionTitle(stringResource(R.string.dictionary_sources)) }
            items(Sources) { source ->
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Link(stringResource(source.name), source.url)
                    Text(stringResource(source.use), style = MaterialTheme.typography.bodyMedium)
                    Link(source.licence, stringResource(source.licenceUrl))
                }
            }
            item {
                Text(
                    stringResource(R.string.database_licence),
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun Link(text: String, url: String) {
    val style = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary))
    Text(buildAnnotatedString { withLink(LinkAnnotation.Url(url, style)) { append(text) } }, style = MaterialTheme.typography.bodyLarge)
}
