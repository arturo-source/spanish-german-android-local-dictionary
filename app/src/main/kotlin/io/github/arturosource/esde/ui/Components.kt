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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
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
import io.github.arturosource.esde.R
import io.github.arturosource.esde.core.Gender
import io.github.arturosource.esde.core.Headword
import io.github.arturosource.esde.core.Lang
import io.github.arturosource.esde.core.Pos

@Composable
fun Pos.label(): String = when (this) {
    Pos.NOUN -> stringResource(R.string.pos_noun)
    Pos.NAME -> stringResource(R.string.pos_name)
    Pos.VERB -> stringResource(R.string.pos_verb)
    Pos.ADJECTIVE -> stringResource(R.string.pos_adjective)
    Pos.ADVERB -> stringResource(R.string.pos_adverb)
    Pos.PRONOUN -> stringResource(R.string.pos_pronoun)
    Pos.PREPOSITION -> stringResource(R.string.pos_preposition)
    Pos.CONJUNCTION -> stringResource(R.string.pos_conjunction)
    Pos.INTERJECTION -> stringResource(R.string.pos_interjection)
    Pos.NUMERAL -> stringResource(R.string.pos_numeral)
    Pos.DETERMINER -> stringResource(R.string.pos_determiner)
    Pos.PARTICLE -> stringResource(R.string.pos_particle)
    Pos.PHRASE -> stringResource(R.string.pos_phrase)
    Pos.CONTRACTION -> stringResource(R.string.pos_contraction)
    Pos.ABBREVIATION -> stringResource(R.string.pos_abbreviation)
    Pos.PREFIX -> stringResource(R.string.pos_prefix)
    Pos.SUFFIX -> stringResource(R.string.pos_suffix)
    Pos.OTHER -> ""
}

@Composable
private fun Gender.label(): String = code.map {
    stringResource(if (it == 'm') R.string.masculine else if (it == 'f') R.string.feminine else R.string.neuter)
}.joinToString(" / ")

/** "sustantivo neutro", "verbo"... */
@Composable
fun Headword.grammar(): String {
    val pos = pos.label()
    val gender = gender.label()
    return if (pos.isEmpty() || gender.isEmpty()) pos + gender else stringResource(R.string.pos_and_gender, pos, gender)
}

/** Nouns are always shown with their article: "das Haus", "la casa". */
fun withArticle(word: String, gender: Gender, lang: Lang): String {
    val article = gender.article(lang, word)
    return if (article.isEmpty() || word.startsWith("$article ")) word else "$article $word"
}

fun Headword.title(): String = if (pos == Pos.NOUN) withArticle(word, gender, lang) else word

@Composable
fun Headword.colorTitle(): AnnotatedString = colorWord(title(), gender, LocalGenderColors.current)

/** The whole text in the colour of its gender. "el agua" is red: the article does not change the gender. */
fun colorWord(text: String, gender: Gender, colors: GenderColors): AnnotatedString =
    AnnotatedString(text, SpanStyle(color = colors.of(gender) ?: Color.Unspecified))

@Composable
fun LangBadge(lang: Lang, modifier: Modifier = Modifier) {
    val spanish = lang == Lang.ES
    val name = stringResource(if (spanish) R.string.spanish else R.string.german)
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .width(34.dp)
            .semantics(mergeDescendants = true) { contentDescription = name },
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
                    append(word.colorTitle())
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
