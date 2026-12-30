package com.bestrong.mobile.ui.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bestrong.mobile.feature.exercises.R as LibR
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.enfoque

/*
 * Cabecera y botón de abajo del selector de ejercicios (rediseño Aurora): Volver cuadrado, «Añadir ejercicios» con
 * cuántos llevas en una pastilla violeta, y «＋ Añadir N» a todo el ancho, al alcance del pulgar.
 */

/** «‹  Añadir ejercicios (3)». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickerTopBar(count: Int, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(TopAppBarDefaults.windowInsets).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val shape = RoundedCornerShape(14.dp)
        val back = stringResource(R.string.action_back)
        Box(
            Modifier.size(48.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                .clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = back },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(22.dp)) }
        Text(
            stringResource(R.string.add_exercises),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).semantics { heading() },
        )
        // Cuántos van marcados (el botón de abajo ya lo dice: aquí es solo visual)
        if (count > 0) {
            Box(
                Modifier.sizeIn(minWidth = 28.dp, minHeight = 28.dp).clip(CircleShape).background(enfoque.action)
                    .padding(horizontal = 8.dp).clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) { Text("$count", color = enfoque.onAction, fontFamily = FigureFont, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

/** «＋ Añadir N»: el botón grande de abajo, violeta, con lo marcado. */
@Composable
internal fun PickerAddBar(count: Int, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.add_n, count)
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
            .heightIn(min = 60.dp)
            .shadow(16.dp, shape, ambientColor = enfoque.action, spotColor = enfoque.action)
            .clip(shape).background(enfoque.action)
            // Etiqueta explícita: TalkBack (y UiAutomator) leen el botón aunque el texto cambie
            .clickable(role = Role.Button, onClick = onAdd)
            .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Add, null, tint = enfoque.onAction)
        Text(label, color = enfoque.onAction, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

/** «Añadir como superserie» encima del botón de añadir (con dos o más marcados): se hacen seguidos, sin descanso. */
@Composable
internal fun PickerSupersetToggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp)
            .heightIn(min = 56.dp)
            .clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, if (checked) enfoque.action else MaterialTheme.colorScheme.outlineVariant, shape)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Default.Link, null, Modifier.size(22.dp), tint = if (checked) enfoque.action else MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(stringResource(LibR.string.aur_lib_picker_superset), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(LibR.string.aur_lib_picker_superset_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
