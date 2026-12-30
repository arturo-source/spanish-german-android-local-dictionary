package io.github.arturosource.esde.ui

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
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import io.github.arturosource.esde.BuildConfig
import io.github.arturosource.esde.R
import io.github.arturosource.esde.Repository

private class Source(val name: String, val use: String, val licence: String, val url: String, val licenceUrl: String)

private const val BY_SA = "https://creativecommons.org/licenses/by-sa/4.0/deed.es"
private val Sources = listOf(
    Source(
        "Wikcionario, Wiktionary (de) y Wiktionary (en)",
        "Definiciones, traducciones, sinónimos, pronunciación, conjugaciones y declinaciones. © sus colaboradores, " +
            "extraído con Wiktextract (kaikki.org). Los datos se han combinado, filtrado y reordenado.",
        "CC BY-SA 4.0", "https://kaikki.org", BY_SA,
    ),
    Source("WikDict", "Traducciones adicionales, a partir de Wiktionary y DBnary.", "CC BY-SA 4.0", "https://www.wikdict.com", BY_SA),
    Source(
        "Tatoeba", "Frases de ejemplo. El autor de cada una figura junto a ella.", "CC BY 2.0 FR",
        "https://tatoeba.org", "https://creativecommons.org/licenses/by/2.0/fr/",
    ),
)

/** Settings, and below them the credits of the sources, which have to be easy to find. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(repository: Repository, back: () -> Unit) {
    val facts by produceState("") {
        value = "Diccionario del ${repository.meta("built")}, ${repository.meta("entries")} entradas"
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ajustes") },
                navigationIcon = { IconButton(back) { Icon(painterResource(R.drawable.ic_back), "Volver") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item { AppearanceSettings(repository.settings) }
            item { SectionTitle("Acerca de") }
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text("Diccionario ES·DE ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge)
                    Text(facts, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Funciona sin conexión y no recoge ningún dato.",
                        Modifier.padding(vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Link("Código fuente (licencia MIT)", "https://github.com/arturo-source/spanish-german-android-local-dictionary")
                }
            }
            item { SectionTitle("Fuentes del diccionario") }
            items(Sources) { source ->
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Link(source.name, source.url)
                    Text(source.use, style = MaterialTheme.typography.bodyMedium)
                    Link(source.licence, source.licenceUrl)
                }
            }
            item {
                Text(
                    "La base de datos resultante es una obra derivada y se distribuye bajo CC BY-SA 4.0.",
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
