package com.bestrong.mobile.ui.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.Routine
import com.bestrong.core.stats.MuscleTargets
import com.bestrong.core.stats.RoutineWeek
import com.bestrong.core.stats.WorkoutStats
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.label

/**
 * Series por músculo de la rutina mientras se edita («Pecho 9 · Espalda 6») y, debajo, las de toda la semana
 * contando las demás rutinas ([stored]). Más de lo que se recomienda a la semana en una sola sesión se marca en rojo.
 */
@Composable
fun RoutineMusclesCard(routine: Routine, stored: List<Routine>, weeklyTarget: Int, modifier: Modifier = Modifier) {
    val perMuscle = remember(routine) { WorkoutStats.routineSetsPerMuscle(routine) }
    if (perMuscle.isEmpty()) return
    val week = remember(routine, stored) { WorkoutStats.routineWeek(routine, stored) }
    Card(modifier) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.routine_muscles_title), fontWeight = FontWeight.SemiBold)
            MuscleSetChips(perMuscle, tooMuch = MuscleTargets.MAX_WEEKLY_SETS)
            if (week != null) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                RoutineWeekSection(week, routine.folder, weeklyTarget)
            }
            MutedText(stringResource(R.string.routine_muscles_hint, MuscleTargets.MIN_WEEKLY_SETS.toInt(), MuscleTargets.MAX_WEEKLY_SETS.toInt()))
        }
    }
}

/** El total de la semana: qué rutinas suma (y cuántas veces) y las series de cada músculo. */
@Composable
private fun RoutineWeekSection(week: RoutineWeek, folder: String?, weeklyTarget: Int) {
    val title = when {
        week.planned -> stringResource(R.string.propuesta24_week_title)
        folder.isNullOrBlank() -> stringResource(R.string.propuesta24_group_title)
        else -> stringResource(R.string.propuesta24_folder_title, folder)
    }
    Text(title, fontWeight = FontWeight.SemiBold)
    val untitled = stringResource(R.string.routine_untitled)
    val names = week.sessions.joinToString(" · ") { (r, times) -> r.copy(name = r.name.ifBlank { untitled }).displayName + if (times > 1) " ×$times" else "" }
    MutedText(names, maxLines = 3)
    if (week.planned) {
        MuscleSetChips(week.setsPerMuscle, tooMuch = maxOf(MuscleTargets.MAX_WEEKLY_SETS, weeklyTarget.toDouble()), reached = weeklyTarget.toDouble())
        MutedText(stringResource(R.string.propuesta24_week_hint, weeklyTarget))
    } else {
        // Sin días no se sabe cuántas veces se hace cada una: se suman sin compararlas con lo recomendado
        MuscleSetChips(week.setsPerMuscle)
        MutedText(stringResource(R.string.propuesta24_group_hint))
    }
}

/** Una etiqueta por músculo con sus series: «⚠» si pasan de [tooMuch] y «✓» si llegan a [reached]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MuscleSetChips(sets: Map<MuscleGroup, Double>, tooMuch: Double = Double.MAX_VALUE, reached: Double = Double.MAX_VALUE) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        sets.forEach { (muscle, n) ->
            val over = n > tooMuch
            // No solo color (modo daltónico): un aviso visible
            val mark = when {
                over -> "⚠ "
                n >= reached -> "✓ "
                else -> ""
            }
            // Solo informativo: no es un botón
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(
                    mark + muscle.label() + " " + "%.1f".format(n).removeSuffix(",0").removeSuffix(".0"),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun MutedText(text: String, maxLines: Int = Int.MAX_VALUE) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}
