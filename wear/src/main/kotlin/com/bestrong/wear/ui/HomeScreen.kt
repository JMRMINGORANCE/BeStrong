package com.bestrong.wear.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.bestrong.core.model.Routine
import com.bestrong.core.model.Workout
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.core.stats.Rank
import com.bestrong.core.stats.WorkoutStats
import com.bestrong.core.util.formatDuration
import com.bestrong.wear.R
import com.bestrong.wear.WearContainer
import java.time.LocalDate
import java.time.ZoneId

/**
 * Inicio del reloj (Aurora): «HOY TOCA · Torso A» con la píldora Empezar y los puntos de la semana; debajo, entreno
 * libre, cardio y las rutinas en píldoras oscuras. Tocar una rutina abre su vista previa. Bajo la semana, el rango de
 * fuerza que manda el móvil; al final, los ajustes del reloj.
 */
@Composable
fun HomeScreen(
    container: WearContainer,
    onStart: () -> Unit,
    onCardio: () -> Unit = {},
    onCreateRoutine: () -> Unit = {},
    onPreview: (String) -> Unit = {},
    onSettings: () -> Unit = {},
) {
    val routines by container.store.routines.collectAsStateWithLifecycle()
    val history by container.store.history.collectAsStateWithLifecycle()
    val active by container.session.workout.collectAsStateWithLifecycle()
    val settings by container.store.settings.collectAsStateWithLifecycle()
    val listState = rememberScalingLazyListState()
    val zone = ZoneId.systemDefault()
    // Solo cambian con el historial (no a cada recomposición al girar la corona)
    val thisWeek = remember(history) { WorkoutStats.weeklySummary(history, 1, LocalDate.now(zone), zone).first().workouts }
    val streak = remember(history) { WorkoutStats.weeklyStreak(history, LocalDate.now(zone), zone) }
    // La de hoy (como el tile «Hoy toca»), arriba del todo: sin girar la corona para buscarla
    // Con el día como clave: la rutina asignada cambia al cambiar de día
    val today = remember(routines, history, LocalDate.now(zone)) { container.store.todayRoutine() }
    val startToday = today?.takeIf { active == null }
    val week = Week(thisWeek, settings.weeklyGoal, streak)
    // Rango de fuerza calculado en el móvil (null hasta que llega o sin peso corporal)
    val rank = Rank.fromId(settings.rankId)

    ScreenScaffold(scrollState = listState) { contentPadding ->
        ScalingLazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxWidth()) {
            if (startToday != null) {
                todayHero(startToday, week, rank) { container.session.startRoutine(startToday); onStart() }
            } else {
                item { ListHeader { Text(stringResource(R.string.app_name), color = KickerTint, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) } }
                item { WeekLine(week) }
                rank?.let { item { RankChip(it) } }
            }
            active?.let { w ->
                item { PillButton(stringResource(R.string.continue_), onStart, icon = R.drawable.ic_aur_play, secondary = w.name, primary = true) }
            }
            if (active == null) {
                item {
                    PillButton(
                        stringResource(R.string.empty_workout),
                        onClick = { container.session.startEmpty(); onStart() },
                        icon = R.drawable.ic_aur_bolt,
                        primary = today == null,
                    )
                }
                item { PillButton(stringResource(R.string.cardio), onCardio, icon = R.drawable.ic_aur_pin) }
                routineItems(routines, onPreview, onCreateRoutine)
            }
            history.firstOrNull()?.let { last ->
                item { ScreenTitle(stringResource(R.string.last)) }
                item { LastWorkout(last) }
            }
            item { PillButton(stringResource(R.string.watch_settings), onSettings, icon = R.drawable.ic_aur_settings) }
        }
    }
}

/** Entrenos de esta semana, objetivo del móvil y racha de semanas seguidas. */
private class Week(val done: Int, val goal: Int, val streak: Int)

@Composable
private fun WeekLine(week: Week) = WeekDots(week.done, week.goal.coerceAtLeast(1), if (week.streak > 0) " · 🔥 ${week.streak}" else "")

/** «HOY TOCA / Torso A», la píldora Empezar y la semana: lo primero que se ve. */
private fun ScalingLazyListScope.todayHero(routine: Routine, week: Week, rank: Rank?, onStart: () -> Unit) {
    item {
        // Primer elemento, arriba de una esfera redonda: más estrecho para que nada se corte por el borde
        Column(Modifier.fillMaxWidth(TOP_ITEM_WIDTH).padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AuroraKicker(stringResource(R.string.tile_today))
            Text(
                routine.displayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
    item {
        Button(
            onClick = onStart,
            colors = actionColors(),
            modifier = Modifier.fillMaxWidth(START_WIDTH),
            icon = { Icon(painterResource(R.drawable.ic_aur_play), contentDescription = null) },
            label = { Text(stringResource(R.string.aur_wear_start), fontWeight = FontWeight.Bold, maxLines = 1) },
        )
    }
    item { WeekLine(week) }
    rank?.let { item { RankChip(it) } }
}

/** Las rutinas (cada una a su vista previa) y crear una nueva. */
private fun ScalingLazyListScope.routineItems(routines: List<Routine>, onPreview: (String) -> Unit, onCreateRoutine: () -> Unit) {
    item { ScreenTitle(stringResource(R.string.routines)) }
    if (routines.isEmpty()) {
        item {
            Text(
                stringResource(R.string.create_routines_on_phone),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
    items(routines, key = { it.id }) { routine ->
        PillButton(routine.displayName, onClick = { onPreview(routine.id) }, icon = R.drawable.ic_dumbbell, secondary = routineMeta(routine))
    }
    item { PillButton(stringResource(R.string.create_routine), onCreateRoutine, icon = R.drawable.ic_aur_plus) }
}

/** «5 ejercicios · ≈ 55 min»: ejercicios y tiempo aproximado (series × 40 s + descansos). */
@Composable
internal fun routineMeta(routine: Routine): String {
    val minutes = remember(routine) { (WorkoutEditor.estimatedRemainingSeconds(routine.toWorkout(0)) + 59) / 60 }
    val exercises = pluralStringResource(R.plurals.n_exercises, routine.exercises.size, routine.exercises.size)
    return if (minutes > 0) stringResource(R.string.routine_minutes_suffix, exercises, minutes) else exercises
}

/** El último entreno: solo información (un botón desactivado se ve apagado y TalkBack dice «desactivado»). */
@Composable
private fun LastWorkout(last: Workout) {
    val unit = LocalWeightUnit.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(last.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        Text(
            "${formatDuration(last.durationSeconds())} · ${unit.formatVolume(last.totalVolume)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Ancho del título «Hoy toca» respecto a la pantalla: cabe entero en la parte de arriba de una esfera redonda. */
private const val TOP_ITEM_WIDTH = 0.74f

/** La píldora Empezar, algo más estrecha que la pantalla, como en el diseño. */
private const val START_WIDTH = 0.8f
