package io.github.arturosource.esde

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.arturosource.esde.ui.AppNavigation
import io.github.arturosource.esde.ui.EsdeTheme
import io.github.arturosource.esde.ui.isDark

class MainActivity : ComponentActivity() {
    /** Text selected in another app ("Diccionario ES·DE" in the selection menu). */
    private var externalQuery by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readIntent(intent)
        val repository = (application as App).repository
        setContent {
            val appearance by repository.settings.appearance.collectAsStateWithLifecycle()
            val dark = appearance.isDark()
            LaunchedEffect(dark) { styleSystemBars(dark) }
            EsdeTheme(dark, appearance.wallpaperColors) {
                AppNavigation(repository, externalQuery, onExternalQueryUsed = { externalQuery = null })
            }
            ReportDrawnWhen { repository.history.value != null }
        }
    }

    /** The icons of the system bars follow the theme of the app, which can differ from the one of the system. */
    private fun styleSystemBars(dark: Boolean) = enableEdgeToEdge(
        SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
        // Same scrims as the default ones; only used with the three-button navigation.
        SystemBarStyle.auto(Color.argb(0xe6, 0xFF, 0xFF, 0xFF), Color.argb(0x80, 0x1b, 0x1b, 0x1b)) { dark },
    )

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent) {
        if (intent.action != Intent.ACTION_PROCESS_TEXT) return
        externalQuery = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()?.take(80)
    }
}
