package io.github.arturosource.esde.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.arturosource.esde.Appearance
import io.github.arturosource.esde.R
import io.github.arturosource.esde.Settings
import io.github.arturosource.esde.ThemeMode

private val Modes = listOf(
    ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.DARK to R.string.theme_dark,
)

@Composable
fun Appearance.isDark(): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun AppearanceSettings(settings: Settings) {
    val appearance by settings.appearance.collectAsStateWithLifecycle()
    Column {
        SectionTitle(stringResource(R.string.theme))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Modes.forEachIndexed { i, (mode, name) ->
                SegmentedButton(
                    selected = appearance.mode == mode,
                    onClick = { settings.setAppearance(appearance.copy(mode = mode)) },
                    shape = SegmentedButtonDefaults.itemShape(i, Modes.size),
                ) { Text(stringResource(name)) }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .toggleable(appearance.wallpaperColors, role = Role.Switch) {
                        settings.setAppearance(appearance.copy(wallpaperColors = it))
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(stringResource(R.string.system_colors), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.system_colors_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(appearance.wallpaperColors, onCheckedChange = null)
            }
        }
    }
}
