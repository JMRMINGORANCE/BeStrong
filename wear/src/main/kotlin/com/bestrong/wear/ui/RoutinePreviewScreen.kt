package com.bestrong.wear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.bestrong.core.model.Routine
import com.bestrong.core.model.RoutineExercise
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.wear.R
import com.bestrong.wear.WearContainer

/**
 * Vista previa de una rutina (Aurora): «RUTINA · Torso A», ejercicios, tiempo y hora de fin, la lista numerada con sus
 * series y EMPEZAR en el borde inferior.
 */
@Composable
fun RoutinePreviewScreen(container: WearContainer, routineId: String, onStart: () -> Unit) {
    val routines by container.store.routines.collectAsStateWithLifecycle()
    val routine = routines.firstOrNull { it.id == routineId } ?: return
    val listState = rememberScalingLazyListState()
    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(onClick = { container.session.startRoutine(routine); onStart() }, colors = edgeActionColors()) {
                EdgeLabel(stringResource(R.string.enf_start), fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
        },
    ) { contentPadding ->
        ScalingLazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxWidth()) {
            item { AuroraKicker(stringResource(R.string.aur_wear_routine), Modifier.padding(top = 8.dp)) }
            item {
                Text(
                    routine.displayName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(TITLE_WIDTH).semantics { heading() },
                )
            }
            item { PreviewMeta(routine) }
            itemsIndexed(routine.exercises, key = { _, re -> re.id }) { i, re -> PreviewRow(i + 1, re) }
        }
    }
}

/** «5 ejercicios · ≈ 55 min · fin 11:08». */
@Composable
private fun PreviewMeta(routine: Routine) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val seconds = remember(routine) { WorkoutEditor.estimatedRemainingSeconds(routine.toWorkout(0)) }
    val text = if (seconds > 0) {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(androidx.compose.ui.platform.LocalConfiguration.current.locales[0], if (android.text.format.DateFormat.is24HourFormat(context)) "Hm" else "hm")
        val ends = java.time.format.DateTimeFormatter.ofPattern(pattern)
            .format(java.time.Instant.ofEpochMilli(System.currentTimeMillis() + seconds * 1000L).atZone(java.time.ZoneId.systemDefault()))
        androidx.compose.ui.res.pluralStringResource(R.plurals.n_exercises, routine.exercises.size, routine.exercises.size) + " · " +
            stringResource(R.string.remaining_eta, (seconds + 59) / 60, ends)
    } else {
        routineMeta(routine)
    }
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

/** «① Press banca   4×8». */
@Composable
private fun PreviewRow(number: Int, re: RoutineExercise) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(NUMBER_SIZE).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
            Text("$number", style = MaterialTheme.typography.labelSmall, fontSize = fixedSp(11f), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            re.exercise.displayName(),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(scheme(re), style = MaterialTheme.typography.labelSmall.merge(FigureStyle.copy(fontWeight = FontWeight.Medium)), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** «4×8», «3×30 s» o la duración del bloque de cardio. */
private fun scheme(re: RoutineExercise): String {
    val first = re.sets.firstOrNull() ?: return ""
    val each = if (first.durationSec > 0) com.bestrong.core.util.formatDuration(first.durationSec.toLong()) else "${first.reps}"
    return if (re.sets.size > 1) "${re.sets.size}×$each" else each
}

private const val TITLE_WIDTH = 0.8f
private val NUMBER_SIZE = 20.dp
