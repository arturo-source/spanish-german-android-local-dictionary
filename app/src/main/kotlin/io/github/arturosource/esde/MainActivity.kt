package io.github.arturosource.esde

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.arturosource.esde.ui.AppNavigation
import io.github.arturosource.esde.ui.EsdeTheme

class MainActivity : ComponentActivity() {
    /** Text selected in another app ("Diccionario ES·DE" in the selection menu). */
    private var externalQuery by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readIntent(intent)
        val repository = (application as App).repository
        setContent {
            EsdeTheme {
                AppNavigation(repository, externalQuery, onExternalQueryUsed = { externalQuery = null })
            }
            ReportDrawnWhen { repository.history.value != null }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent) {
        if (intent.action != Intent.ACTION_PROCESS_TEXT) return
        externalQuery = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()?.take(80)
    }
}
