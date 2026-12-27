package com.bestrong.mobile.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.model.CaloriesSource
import com.bestrong.core.model.Workout
import com.bestrong.core.stats.RestStats
import com.bestrong.core.stats.RestSummary
import com.bestrong.core.util.formatDuration
import com.bestrong.core.util.formatVolume
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit

// Las líneas pequeñas del detalle de un entreno pasado: comparación con la vez anterior, descansos, calorías y gimnasio.

private const val NO_CHANGE_KG = 0.5

/** Línea de comparación de una sola cifra (reps o tiempo), en verde si subió. */
@Composable
private fun SimpleComparisonLine(delta: Double, text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (delta > 0) com.bestrong.mobile.ui.theme.statusColors.good else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

/** «Frente a la vez anterior: +250 kg de volumen · 1RM +2,5 kg», en verde si mejoró. */
@Composable
internal fun ComparisonLine(c: com.bestrong.core.stats.WorkoutStats.ExerciseComparison, tracking: com.bestrong.core.model.TrackingType) {
    when (com.bestrong.core.util.ComparisonKind.of(tracking)) {
        com.bestrong.core.util.ComparisonKind.VOLUME -> WeightComparisonLine(c)
        // Sin peso: reps totales; de tiempo: segundos totales; cardio: distancia (más es mejor en todos)
        com.bestrong.core.util.ComparisonKind.REPS ->
            SimpleComparisonLine(c.repsDelta.toDouble(), stringResource(R.string.history_vs_previous_reps, com.bestrong.core.util.signedCount(c.repsDelta)))
        com.bestrong.core.util.ComparisonKind.TIME ->
            SimpleComparisonLine(c.durationDelta.toDouble(), stringResource(R.string.history_vs_previous_time, com.bestrong.core.util.signedDuration(c.durationDelta)))
        com.bestrong.core.util.ComparisonKind.DISTANCE -> com.bestrong.core.util.distanceComparison(c).let { (delta, text) ->
            SimpleComparisonLine(delta, stringResource(R.string.history_vs_previous_time, text))
        }
        com.bestrong.core.util.ComparisonKind.NONE -> Unit
    }
}

@Composable
private fun WeightComparisonLine(c: com.bestrong.core.stats.WorkoutStats.ExerciseComparison) {
    val unit = LocalWeightUnit.current

    // Lo que no llega a medio kilo es «sin cambio» (±0); si no, con su signo
    fun signed(v: Double, text: String) = when {
        kotlin.math.abs(v) < NO_CHANGE_KG -> "±0"
        v > 0 -> "+$text"
        else -> "−$text"
    }
    val up = c.best1rmDelta > 0.01 || (c.best1rmDelta >= -0.01 && c.volumeDelta > 0)
    Text(
        stringResource(
            R.string.history_vs_previous,
            signed(c.volumeDelta, unit.formatVolume(kotlin.math.abs(c.volumeDelta))),
            signed(c.best1rmDelta, unit.format(kotlin.math.abs(c.best1rmDelta), withUnit = true)),
        ),
        style = MaterialTheme.typography.bodySmall,
        color = if (up) com.bestrong.mobile.ui.theme.statusColors.good else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

/** Descanso real medio frente al previsto (solo si las series tienen hora de marcado). */
@Composable
internal fun RestSummaryLine(w: Workout) {
    val rest = remember(w) { RestStats.summary(w) } ?: return
    Text(
        stringResource(R.string.rest_real_avg, formatDuration(rest.realSeconds.toLong()), formatDuration(rest.plannedSeconds.toLong())),
        style = MaterialTheme.typography.bodySmall,
        color = if (rest.realSeconds > rest.plannedSeconds * OVERRUN_FACTOR) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Descanso real de un ejercicio y, si la rutina lo tiene distinto, botón para usarlo en ella. */
@Composable
internal fun ExerciseRestLine(w: Workout, we: com.bestrong.core.model.WorkoutExercise, r: RestSummary, routines: Map<String, com.bestrong.core.model.Routine>, vm: HistoryViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.rest_real_exercise, formatDuration(r.realSeconds.toLong()), formatDuration(r.plannedSeconds.toLong())),
            style = MaterialTheme.typography.bodySmall,
            color = if (r.realSeconds > r.plannedSeconds * OVERRUN_FACTOR) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        // La misma aparición del ejercicio en la rutina (puede salir más de una vez)
        val occurrence = w.exercises.takeWhile { it.id != we.id }.count { it.exercise.id == we.exercise.id }
        val planned = w.routineId?.let { routines[it] }?.exercises?.filter { it.exercise.id == we.exercise.id }?.getOrNull(occurrence)?.restSeconds
        if (planned != null && planned != r.suggestedSeconds) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val done = stringResource(R.string.rest_use_real_done, formatDuration(r.suggestedSeconds.toLong()))
            val notFound = stringResource(R.string.routine_not_found)
            TextButton(
                onClick = {
                    vm.useRealRest(w, we.exercise.id, occurrence, r.suggestedSeconds) { ok ->
                        android.widget.Toast.makeText(context, if (ok) done else notFound, android.widget.Toast.LENGTH_SHORT).show()
                    }
                },
            ) {
                Text(stringResource(R.string.rest_use_real, formatDuration(r.suggestedSeconds.toLong())))
            }
        }
    }
}

/** Descansar más de un 50 % de lo previsto se resalta. */
private const val OVERRUN_FACTOR = 1.5

/** De dónde salen las calorías y cuántas son activas (sin el gasto en reposo). */
@Composable
internal fun caloriesSourceLine(w: Workout): String? {
    val source = when (w.caloriesSource) {
        CaloriesSource.WATCH -> stringResource(R.string.calories_source_watch)
        CaloriesSource.HEART_RATE -> stringResource(R.string.calories_source_hr)
        CaloriesSource.ESTIMATE -> stringResource(R.string.calories_source_estimate)
        null -> null
    }
    val active = w.activeCalories?.let { stringResource(R.string.active_kcal, it) }
    return listOfNotNull(source, active).joinToString(" · ").ifEmpty { null }
}

/** «◆ Hotel» (con varios gimnasios): tocarlo deja corregir dónde se hizo (p. ej. si se guardó con otro activo). */
@Composable
internal fun WorkoutGymLine(w: Workout, vm: HistoryViewModel) {
    val gyms by vm.gymProfileNames.collectAsStateWithLifecycle()
    if (w.gymName == null && gyms.size < 2) return
    var picking by remember(w.id) { mutableStateOf(false) }
    Text(
        "◆ " + (w.gymName ?: stringResource(R.string.history_gym_unknown)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        // Zona de toque de 48 dp: la línea sola mide unos 16
        modifier = Modifier.clickable(onClickLabel = stringResource(R.string.history_gym_change)) { picking = true }.minimumInteractiveComponentSize(),
    )
    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(stringResource(R.string.history_gym_change)) },
            text = {
                Column {
                    (gyms + listOfNotNull(w.gymName)).distinct().forEach { g ->
                        TextButton(onClick = { vm.changeGym(w, g); picking = false }, modifier = Modifier.fillMaxWidth()) { Text(g, Modifier.fillMaxWidth()) }
                    }
                    TextButton(onClick = { vm.changeGym(w, null); picking = false }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.history_gym_unknown), Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
