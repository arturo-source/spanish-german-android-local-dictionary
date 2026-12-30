package io.github.arturosource.esde.ui

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import io.github.arturosource.esde.core.Gender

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

/** der = blue, die = red, das = green: the usual convention in German courses. Spanish nouns follow it as well. */
@Immutable
data class GenderColors(val masculine: Color, val feminine: Color, val neuter: Color) {
    fun of(gender: Gender): Color? = when (gender.code) {
        "m" -> masculine
        "f" -> feminine
        "n" -> neuter
        else -> null // der/die, der/das: no single colour applies
    }
}

// Every pair has a contrast of at least 4.5:1 on the surfaces where it is used (see GenderColorsTest).
internal val LightGenders = GenderColors(Color(0xFF0B57A4), Color(0xFFA8201A), Color(0xFF1B6327))
internal val DarkGenders = GenderColors(Color(0xFFA8CBFF), Color(0xFFFFB4A9), Color(0xFF9CD8A0))

val LocalGenderColors = staticCompositionLocalOf { LightGenders }

/** System colours (Material You) and system light/dark mode; own palette before Android 12. */
@Composable
fun EsdeTheme(dark: Boolean, wallpaperColors: Boolean, content: @Composable () -> Unit) {
    val colors = when {
        wallpaperColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            LocalContext.current.let { if (dark) dynamicDarkColorScheme(it) else dynamicLightColorScheme(it) }
        dark -> Dark
        else -> Light
    }
    CompositionLocalProvider(LocalGenderColors provides if (dark) DarkGenders else LightGenders) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
