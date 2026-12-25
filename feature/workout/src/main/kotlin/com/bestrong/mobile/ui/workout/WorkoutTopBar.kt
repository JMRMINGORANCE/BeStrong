package com.bestrong.mobile.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bestrong.core.model.Workout
import com.bestrong.core.util.formatDuration
import com.bestrong.designsystem.BeStrongPalette
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.rememberNow
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.enfoque

/**
 * Cabecera del entreno en curso (rediseño Aurora): Volver cuadrado y, a la derecha, las acciones (vista, pausa,
 * Terminar y más opciones); debajo el nombre (tocarlo lo cambia) con el tiempo y el pulso, y un tramo por ejercicio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkoutTopBar(
    w: Workout,
    heartRate: Int?,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onTogglePause: () -> Unit,
    onFinish: () -> Unit,
    /** Botón de cambiar entre serie y lista (null = no se ofrece). */
    viewToggle: (@Composable () -> Unit)?,
    menuItems: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().windowInsetsPadding(TopAppBarDefaults.windowInsets)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            WoSquareButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.workout_minimize), onBack)
            Spacer(Modifier.weight(1f))
            viewToggle?.invoke()
            IconButton(onClick = onTogglePause) {
                if (w.isPaused) {
                    Icon(Icons.Default.PlayArrow, stringResource(R.string.workout_resume))
                } else {
                    Icon(Icons.Default.Pause, stringResource(R.string.workout_pause))
                }
            }
            Button(
                onClick = onFinish,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) { Text(stringResource(R.string.workout_finish), maxLines = 1, fontWeight = FontWeight.SemiBold) }
            Box {
                var menu by remember { mutableStateOf(false) }
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.more_options)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { menuItems { menu = false } }
            }
        }
        TitleLine(w, heartRate, onRename)
        ExerciseSegments(w)
    }
}

/** El nombre del entreno en grande (tocarlo lo cambia) y, a la derecha, el tiempo con su punto y el pulso. */
@Composable
private fun TitleLine(w: Workout, heartRate: Int?, onRename: () -> Unit) {
    val now = rememberNow()
    val elapsed = formatDuration(w.durationSeconds(now))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            w.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = stringResource(R.string.action_rename), onClick = onRename)
                .semantics { heading() },
        )
        heartRate?.let { hr ->
            val desc = stringResource(R.string.enf_wo_hr, hr)
            Text(
                "♥ $hr",
                color = BeStrongPalette.Heart,
                fontFamily = FigureFont,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.clearAndSetSemantics { contentDescription = desc },
            )
        }
        val elapsedDesc = stringResource(R.string.enf_wo_elapsed, elapsed)
        Row(
            Modifier.clearAndSetSemantics { contentDescription = elapsedDesc },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Punto violeta con el entreno en marcha; en pausa, apagado
            val dot = if (w.isPaused) MaterialTheme.colorScheme.outline else enfoque.action
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Text(elapsed, fontFamily = FigureFont, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
    }
}
