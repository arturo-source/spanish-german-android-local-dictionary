package io.github.arturosource.esde.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.arturosource.esde.Entry
import io.github.arturosource.esde.R
import io.github.arturosource.esde.core.Declension
import io.github.arturosource.esde.core.Example
import io.github.arturosource.esde.core.FormTable
import io.github.arturosource.esde.core.Lang
import io.github.arturosource.esde.core.Link
import io.github.arturosource.esde.core.Region
import io.github.arturosource.esde.core.Sense
import io.github.arturosource.esde.core.Tense
import io.github.arturosource.esde.core.VerbTable
import io.github.arturosource.esde.core.senseLabel
import kotlinx.coroutines.launch

private typealias Open = (Int, String?) -> Unit

// ------------------------------------------------------------------------------------- Significado

@Composable
fun MeaningPage(entry: Entry, padding: PaddingValues, open: Open) {
    val lang = entry.headword.lang
    val other = if (lang == Lang.ES) Lang.DE else Lang.ES
    val detail = entry.detail
    val forms = entry.formsLine()
    LazyColumn(Modifier.fillMaxSize().testTag("meaning"), contentPadding = padding) {
        if (detail.translations.isNotEmpty()) {
            item(contentType = "title") { SectionTitle(stringResource(R.string.translations)) }
            item(contentType = "links") { Translations(detail.translations, other, open) }
        }
        if (forms != null) {
            item(contentType = "forms") {
                Text(forms, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (detail.senses.isNotEmpty()) {
            item(contentType = "title") { SectionTitle(stringResource(if (detail.senses.size == 1) R.string.definition else R.string.senses)) }
            itemsIndexed(detail.senses, contentType = { _, _ -> "sense" }) { i, sense ->
                SenseItem(if (detail.senses.size > 1) i + 1 else null, sense, lang, other, open)
            }
        }
        if (detail.synonyms.isNotEmpty()) {
            item(contentType = "title") { SectionTitle(stringResource(R.string.synonyms)) }
            item(contentType = "words") { LinkText("", detail.synonyms, lang, open, Modifier.padding(horizontal = 16.dp)) }
        }
        if (detail.antonyms.isNotEmpty()) {
            item(contentType = "title") { SectionTitle(stringResource(R.string.antonyms)) }
            item(contentType = "words") { LinkText("", detail.antonyms, lang, open, Modifier.padding(horizontal = 16.dp)) }
        }
        if (detail.phrases.isNotEmpty()) {
            item(contentType = "title") { SectionTitle(stringResource(R.string.phrases)) }
            items(detail.phrases, contentType = { "phrase" }) { phrase ->
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    LinkText("", listOf(Link(phrase.text, NoGender, phrase.id, Region.ANY)), lang, open)
                    if (phrase.meaning.isNotEmpty()) {
                        Text(
                            phrase.meaning,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private val NoGender = io.github.arturosource.esde.core.Gender("")

/** Plural and feminine of Spanish words; comparative and superlative of German adjectives. */
@Composable
private fun Entry.formsLine(): AnnotatedString? {
    val names = if (headword.lang == Lang.ES) {
        listOf(R.string.plural, R.string.feminine_form, R.string.feminine_plural)
    } else {
        listOf(R.string.comparative, R.string.superlative)
    }
    val forms = if (headword.lang == Lang.ES) detail.forms else detail.adjective.take(2)
    val present = names.zip(forms).filter { it.second.isNotEmpty() }
    if (present.isEmpty()) return null
    return buildAnnotatedString {
        present.forEachIndexed { i, (name, form) ->
            if (i > 0) append("  ·  ")
            append(stringResource(name) + " ")
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(form) }
        }
    }
}

@Composable
private fun Translations(links: List<Link>, lang: Lang, open: Open) {
    val genders = LocalGenderColors.current
    FlowRow(
        Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        links.forEachIndexed { i, link ->
            val main = i < 3
            val colors = MaterialTheme.colorScheme
            Surface(
                onClick = { open(link.id, null) },
                enabled = link.id != 0,
                shape = MaterialTheme.shapes.medium,
                color = if (main) colors.surfaceContainerHighest else colors.surfaceContainerLow,
                contentColor = colors.onSurface,
            ) {
                Text(
                    buildAnnotatedString {
                        append(colorWord(withArticle(link.word, link.gender, lang), link.gender, genders))
                        link.region.label()?.let {
                            withStyle(SpanStyle(fontSize = MaterialTheme.typography.labelSmall.fontSize)) { append("  $it") }
                        }
                    },
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun Region.label(): String? = when (this) {
    Region.SPAIN -> stringResource(R.string.region_spain)
    Region.AMERICA -> stringResource(R.string.region_america)
    Region.ANY -> null
}

@Composable
private fun Declension.label(): String = stringResource(
    when (this) {
        Declension.NOUN -> R.string.declension
        Declension.STRONG -> R.string.declension_strong
        Declension.WEAK -> R.string.declension_weak
        Declension.MIXED -> R.string.declension_mixed
    },
)

@Composable
private fun SenseItem(number: Int?, sense: Sense, lang: Lang, other: Lang, open: Open) {
    val language = stringResource(R.string.ui_language)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (number != null) {
            Text(
                "$number",
                Modifier.width(28.dp),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                buildAnnotatedString {
                    if (sense.labels.isNotEmpty()) {
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.tertiary, fontStyle = FontStyle.Italic)) {
                            append(sense.labels.joinToString(", ") { senseLabel(it, language) } + "  ")
                        }
                    }
                    append(sense.definition)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (sense.translations.isNotEmpty()) LinkText("→ ", sense.translations, other, open, bold = true)
            if (sense.synonyms.isNotEmpty()) LinkText(stringResource(R.string.synonyms) + ": ", sense.synonyms, lang, open)
            if (sense.antonyms.isNotEmpty()) LinkText(stringResource(R.string.antonyms) + ": ", sense.antonyms, lang, open)
            if (sense.example.isNotEmpty()) {
                Text(
                    sense.example,
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Comma separated words; those with an entry of their own are links. */
@Composable
private fun LinkText(
    prefix: String,
    links: List<Link>,
    lang: Lang,
    open: Open,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val genders = LocalGenderColors.current
    val regions = links.map { it.region.label() }
    val text = remember(prefix, links, colors, genders, regions) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = colors.onSurfaceVariant)) { append(prefix) }
            links.forEachIndexed { i, link ->
                if (i > 0) append(", ")
                val word = if (bold) colorWord(withArticle(link.word, link.gender, lang), link.gender, genders) else AnnotatedString(link.word)
                val color = genders.of(link.gender).takeIf { bold } ?: colors.primary
                val style = TextLinkStyles(SpanStyle(color = color, fontWeight = if (bold) FontWeight.SemiBold else null))
                if (link.id == 0) append(word) else withLink(LinkAnnotation.Clickable("${link.id}", style) { open(link.id, null) }) { append(word) }
                if (bold) regions[i]?.let { withStyle(SpanStyle(color = colors.onSurfaceVariant)) { append(" ($it)") } }
            }
        }
    }
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium)
}

// ------------------------------------------------------------------------------------- Conjugación

@Composable
fun ConjugationPage(table: VerbTable, form: String?, padding: PaddingValues) {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // One list item per mood title and one per tense.
    val starts = remember(table) { table.moods.runningFold(0) { at, mood -> at + 1 + mood.tenses.size } }
    val current by remember(table) {
        derivedStateOf { (starts.indexOfLast { it <= list.firstVisibleItemIndex }).coerceIn(table.moods.indices) }
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            table.moods.forEachIndexed { i, mood ->
                FilterChip(current == i, onClick = { scope.launch { list.animateScrollToItem(starts[i]) } }, label = { Text(mood.name) })
            }
        }
        LazyColumn(Modifier.fillMaxSize().testTag("conjugation"), state = list, contentPadding = padding) {
            table.moods.forEach { mood ->
                item(contentType = "title") { SectionTitle(mood.name) }
                items(mood.tenses, contentType = { "tense" }) { TenseCard(it, form) }
            }
        }
    }
}

/** Background a little wider than the row, so that the text stays aligned with the others. */
private fun Modifier.highlight(color: Color) = drawBehind {
    val margin = 8.dp.toPx()
    drawRoundRect(color, Offset(-margin, 0f), Size(size.width + 2 * margin, size.height), CornerRadius(margin))
}

@Composable
private fun TenseCard(tense: Tense, highlighted: String?) {
    val colors = MaterialTheme.colorScheme
    TableCard(tense.name) {
        tense.rows.forEach { row ->
            val match = highlighted != null && row.form.split(" / ").any { it.equals(highlighted, ignoreCase = true) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (match) Modifier.highlight(colors.tertiaryContainer) else Modifier)
                    .padding(vertical = 4.dp),
            ) {
                Text(
                    row.person,
                    Modifier.weight(0.42f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (match) colors.onTertiaryContainer else colors.onSurfaceVariant,
                )
                Text(
                    row.form.ifEmpty { "–" },
                    Modifier.weight(0.58f),
                    color = if (match) colors.onTertiaryContainer else Color.Unspecified,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (match) FontWeight.Bold else null,
                )
            }
        }
    }
}

// ------------------------------------------------------------------------------------- Declinación

@Composable
fun DeclensionPage(entry: Entry, tables: List<FormTable>, padding: PaddingValues) {
    val forms = entry.formsLine()
    LazyColumn(Modifier.fillMaxSize().testTag("declension"), contentPadding = padding) {
        if (forms != null) {
            item { Text(forms, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp), style = MaterialTheme.typography.bodyMedium) }
        }
        items(tables) { table ->
            TableCard(table.type.label()) {
                FormRow("", table.columns, header = true)
                table.rows.forEach { (case, cells) ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    FormRow(case, cells, header = false)
                }
            }
        }
    }
}

@Composable
private fun FormRow(name: String, cells: List<String>, header: Boolean) {
    val style = if (cells.size > 2 || header) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium
    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(name, Modifier.weight(1.1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        cells.forEach {
            Text(it, Modifier.weight(if (cells.size > 2) 1f else 1.5f), style = style, fontWeight = if (header) FontWeight.SemiBold else null)
        }
    }
}

@Composable
private fun TableCard(title: String, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        SelectionContainer {
            Column(Modifier.padding(16.dp)) {
                Text(title, Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
                content()
            }
        }
    }
}

// ---------------------------------------------------------------------------------------- Ejemplos

@Composable
fun ExamplesPage(entry: Entry, padding: PaddingValues) {
    val spanishFirst = entry.headword.lang == Lang.ES
    LazyColumn(Modifier.fillMaxSize().testTag("examples"), contentPadding = padding) {
        items(entry.examples) { ExampleItem(it, spanishFirst) }
    }
}

@Composable
fun ExampleItem(example: Example, spanishFirst: Boolean) {
    SelectionContainer {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(if (spanishFirst) example.es else example.de, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (spanishFirst) example.de else example.es,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                example.attribution(),
                Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

/** "123:ana 456:kurt" -> "Tatoeba #123 (ana), #456 (kurt)", as its CC BY licence requires. */
private fun Example.attribution() = "Tatoeba " + credit.split(' ').joinToString {
    val (id, author) = it.split(':', limit = 2)
    if (author.isEmpty()) "#$id" else "#$id ($author)"
}
