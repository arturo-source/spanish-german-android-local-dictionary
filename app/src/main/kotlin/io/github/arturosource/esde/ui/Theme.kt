package io.github.arturosource.esde.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Light = lightColorScheme(
    primary = Color(0xFF3F51A8), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE1FF), onPrimaryContainer = Color(0xFF00105C),
    tertiary = Color(0xFF795900), tertiaryContainer = Color(0xFFFFDF9F), onTertiaryContainer = Color(0xFF261A00),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFB9C3FF), onPrimary = Color(0xFF0B2278),
    primaryContainer = Color(0xFF26398F), onPrimaryContainer = Color(0xFFDDE1FF),
    tertiary = Color(0xFFF8BD2A), tertiaryContainer = Color(0xFF5B4300), onTertiaryContainer = Color(0xFFFFDF9F),
)

/** System colours (Material You) and system light/dark mode; own palette before Android 12. */
@Composable
fun EsdeTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            LocalContext.current.let { if (dark) dynamicDarkColorScheme(it) else dynamicLightColorScheme(it) }
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = colors, content = content)
}
