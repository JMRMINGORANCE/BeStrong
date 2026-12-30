package com.bestrong.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bestrong.core.stats.WorkoutStats
import com.bestrong.mobile.shared.R

/**
 * Algo buscable de Ajustes: la página que abre (el nombre de su `SettingsPageId`), cómo se llama esa página
 * y el título y resumen de lo buscado (las palabras con que se encuentra). Lo usan la búsqueda universal y el
 * buscador de arriba de Ajustes.
 */
data class SettingEntry(val page: String, val pageTitle: Int, val title: Int, val summary: Int)

val SettingsIndex: List<SettingEntry> = listOf(
    SettingEntry("TRAINING", R.string.s_training_title, R.string.s_training_title, R.string.s_training_summary),
    SettingEntry("TRAINING", R.string.s_training_title, R.string.s_body_title, R.string.body_data_body),
    SettingEntry("TRAINING", R.string.s_training_title, R.string.settings_during, R.string.s_during_summary),
    SettingEntry("APPEARANCE", R.string.appearance, R.string.appearance, R.string.style_footer),
    SettingEntry("DATA", R.string.s_data_title, R.string.s_data_title, R.string.s_data_summary),
    SettingEntry("DATA", R.string.s_data_title, R.string.s_health_title, R.string.s_health_summary),
    SettingEntry("DATA", R.string.s_data_title, R.string.s_privacy_title, R.string.s_privacy_summary),
    SettingEntry("CONNECTIONS", R.string.perm_title, R.string.perm_title, R.string.perm_subtitle),
    SettingEntry("CONNECTIONS", R.string.perm_title, R.string.s_notif_title, R.string.reminders),
    SettingEntry("CONNECTIONS", R.string.perm_title, R.string.nudge_setting, R.string.nudge_setting_body),
    SettingEntry("ADVANCED", R.string.s_advanced_title, R.string.s_advanced_title, R.string.s_advanced_summary),
)

/** Las entradas de [SettingsIndex] cuyo título o resumen contienen [query] (ya pasada por `plainText`). */
@Composable
fun settingsMatches(query: String): List<SettingEntry> {
    val texts = SettingsIndex.map { it to WorkoutStats.plainText(stringResource(it.title) + " " + stringResource(it.summary)) }
    return if (query.isEmpty()) emptyList() else texts.filter { it.second.contains(query) }.map { it.first }
}

/** Buscador de arriba de Ajustes: campo redondeado con la lupa y una cruz para borrar. */
@Composable
fun SettingsSearchField(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (com.bestrong.mobile.ui.theme.isAurora) 18.dp else 14.dp)
    val placeholder = stringResource(R.string.aur_extra_settings_search)
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape).background(scheme.surfaceContainer)
            .border(1.dp, scheme.outlineVariant, shape).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, null, Modifier.size(20.dp), tint = scheme.primary)
        BasicTextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 14.dp).semantics { contentDescription = placeholder },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) {
            IconButton(onClick = { onChange("") }) {
                Icon(Icons.Default.Close, stringResource(R.string.srch_clear), Modifier.size(18.dp).clip(CircleShape), tint = scheme.onSurfaceVariant)
            }
        }
    }
}

/** Lo encontrado en Ajustes: cada ajuste con su apartado debajo; tocarlo abre esa página ([onOpen] con su nombre). */
@Composable
fun SettingsSearchResults(query: String, onOpen: (String) -> Unit) {
    val found = settingsMatches(WorkoutStats.plainText(query.trim()))
    SettingsGroup(null) {
        if (found.isEmpty()) {
            Text(
                stringResource(R.string.aur_extra_settings_search_empty),
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        found.forEachIndexed { i, entry ->
            if (i > 0) SettingsDivider()
            SettingsNavRow(stringResource(entry.title), Icons.Default.Settings, Color.Unspecified, { onOpen(entry.page) }, stringResource(entry.pageTitle))
        }
    }
}
