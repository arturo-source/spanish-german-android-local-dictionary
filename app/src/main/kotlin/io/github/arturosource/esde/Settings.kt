package io.github.arturosource.esde

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** [wallpaperColors] is Material You; it only has an effect since Android 12. */
data class Appearance(val mode: ThemeMode, val wallpaperColors: Boolean)

class Settings(private val context: Context) {
    // Read synchronously: it is a tiny file, and otherwise the app would start with the wrong theme.
    private val stored by lazy { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }

    val appearance: StateFlow<Appearance> get() = state
    private val state by lazy {
        val mode = stored.getString(MODE, null)
        MutableStateFlow(
            Appearance(ThemeMode.entries.find { it.name == mode } ?: ThemeMode.SYSTEM, stored.getBoolean(WALLPAPER, true)),
        )
    }

    fun setAppearance(value: Appearance) {
        stored.edit {
            putString(MODE, value.mode.name)
            putBoolean(WALLPAPER, value.wallpaperColors)
        }
        state.value = value
        // Android 12 and later remember it as well, and then the splash screen follows the chosen theme.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(UiModeManager::class.java).setApplicationNightMode(
                when (value.mode) {
                    ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                    ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                    ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
                },
            )
        }
    }

    private companion object {
        const val MODE = "theme"
        const val WALLPAPER = "wallpaper_colors"
    }
}
