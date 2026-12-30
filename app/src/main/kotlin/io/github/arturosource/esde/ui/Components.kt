package io.github.arturosource.esde.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.arturosource.esde.core.Gender
import io.github.arturosource.esde.core.Headword
import io.github.arturosource.esde.core.Lang
import io.github.arturosource.esde.core.Pos

/** "sustantivo neutro", "verbo"... */
fun Headword.grammar(): String = listOf(pos.label, gender.label).filter { it.isNotEmpty() }.joinToString(" ")

/** German nouns are always shown with their article: "das Haus". */
fun withArticle(word: String, gender: Gender, lang: Lang): String {
    val article = gender.article(lang)
    return if (article.isEmpty() || (lang == Lang.DE && word.startsWith("$article "))) word else "$article $word"
}

fun Headword.title(): String = if (pos == Pos.NOUN && lang == Lang.DE) withArticle(word, gender, lang) else word

/** The same text with the German article in the colour of its gender. */
fun colorArticle(text: String, gender: Gender, lang: Lang, colors: GenderColors): AnnotatedString {
    val color = colors.of(gender)
    val article = gender.article(lang)
    if (lang != Lang.DE || color == null || !text.startsWith("$article ")) return AnnotatedString(text)
    return buildAnnotatedString {
        withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(article) }
        append(text.substring(article.length))
    }
}

@Composable
fun LangBadge(lang: Lang, modifier: Modifier = Modifier) {
    val spanish = lang == Lang.ES
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .width(34.dp)
            .semantics(mergeDescendants = true) { contentDescription = if (spanish) "español" else "alemán" },
        shape = MaterialTheme.shapes.small,
        color = if (spanish) colors.primaryContainer else colors.tertiaryContainer,
        contentColor = if (spanish) colors.onPrimaryContainer else colors.onTertiaryContainer,
    ) {
        Text(
            if (spanish) "ES" else "DE",
            modifier = Modifier.padding(vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

/** A row in the results, the history and the saved words. */
@Composable
fun WordRow(
    word: Headword,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    form: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val genders = LocalGenderColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LangBadge(word.lang)
        Column(Modifier.weight(1f)) {
            Text(
                buildAnnotatedString {
                    if (form != null && !form.equals(word.word, ignoreCase = true)) {
                        withStyle(SpanStyle(color = colors.onSurfaceVariant)) { append("$form → ") }
                    }
                    append(colorArticle(word.title(), word.gender, word.lang, genders))
                    withStyle(SpanStyle(color = colors.onSurfaceVariant, fontSize = MaterialTheme.typography.bodySmall.fontSize)) {
                        append("  " + word.grammar())
                    }
                },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                word.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

/** The default colours do not tell the selected tab apart from the others. */
@Composable
fun TextTab(title: String, selected: Boolean, onClick: () -> Unit) {
    Tab(
        selected,
        onClick,
        text = { Text(title, maxLines = 1) },
        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
fun EmptyMessage(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 48.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
