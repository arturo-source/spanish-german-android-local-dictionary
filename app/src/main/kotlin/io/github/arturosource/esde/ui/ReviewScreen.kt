package io.github.arturosource.esde.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.arturosource.esde.R
import io.github.arturosource.esde.core.Headword

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(model: ReviewViewModel, back: () -> Unit) {
    val session by model.session.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.review)) },
                navigationIcon = { IconButton(back) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        val current = session ?: return@Scaffold
        val word = current.queue.firstOrNull()
        Column(
            Modifier.padding(padding).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LinearProgressIndicator(
                { current.done / (current.done + current.queue.size).coerceAtLeast(1).toFloat() },
                Modifier.fillMaxWidth(),
            )
            if (word == null) {
                EmptyMessage(stringResource(R.string.review_finished))
            } else {
                Question(word, current.revealed, Modifier.weight(1f))
                if (current.revealed) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton({ model.answer(false) }, Modifier.weight(1f)) { Text(stringResource(R.string.not_known)) }
                        Button({ model.answer(true) }, Modifier.weight(1f)) { Text(stringResource(R.string.known)) }
                    }
                } else {
                    Button(model::reveal, Modifier.fillMaxWidth()) { Text(stringResource(R.string.show_answer)) }
                }
            }
        }
    }
}

@Composable
private fun Question(word: Headword, revealed: Boolean, modifier: Modifier) {
    Card(modifier.fillMaxWidth().testTag("card")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LangBadge(word.lang)
            // The gender is part of what has to be remembered, so the article and the colour come with the answer.
            Text(
                if (revealed) word.colorTitle() else AnnotatedString(word.word),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                if (revealed) listOf(word.ipa, word.grammar()).filter { it.isNotEmpty() }.joinToString("  ·  ") else word.pos.label(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (revealed) {
                Text(word.summary, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            }
        }
    }
}
