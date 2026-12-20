package com.bestrong.wear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.core.stats.WorkoutStats
import com.bestrong.core.util.formatDuration
import com.bestrong.wear.R
import com.bestrong.wear.WearContainer
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HomeScreen(container: WearContainer, onStart: () -> Unit, onCardio: () -> Unit = {}, onCreateRoutine: () -> Unit = {}) {
    val routines by container.store.routines.collectAsStateWithLifecycle()
    val history by container.store.history.collectAsStateWithLifecycle()
    val active by container.session.workout.collectAsStateWithLifecycle()
    val unit = LocalWeightUnit.current
    val listState = rememberScalingLazyListState()
    val zone = ZoneId.systemDefault()
    // Solo cambian con el historial (no a cada recomposición al girar la corona)
    val thisWeek = androidx.compose.runtime.remember(history) { WorkoutStats.weeklySummary(history, 1, LocalDate.now(zone), zone).first().workouts }
    val streak = androidx.compose.runtime.remember(history) { WorkoutStats.weeklyStreak(history, LocalDate.now(zone), zone) }
    // La de hoy (como el tile «Hoy toca»), arriba del todo: sin girar la corona para buscarla
    val today = androidx.compose.runtime.remember(routines, history) { container.store.todayRoutine() }

    // «Enfoque»: con rutina para hoy y sin entreno abierto, EMPEZAR ocupa el borde inferior, como HECHA en la serie
    val startToday = today?.takeIf { active == null }
    val body: @Composable androidx.compose.foundation.layout.BoxScope.(androidx.compose.foundation.layout.PaddingValues) -> Unit = { contentPadding ->
        ScalingLazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxWidth()) {
            startToday?.let { r -> item { TodayHero(r) } } ?: item { ListHeader { Text(stringResource(R.string.app_name), color = Brand, style = MaterialTheme.typography.titleLarge) } }
            item {
                Text(
                    pluralStringResource(R.plurals.week_summary, thisWeek, thisWeek, streak),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
            }
            active?.let { w ->
                item {
                    Button(
                        onClick = onStart,
                        label = { Text(stringResource(R.string.continue_)) },
                        secondaryLabel = { Text(w.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (active == null) {
                item {
                    Button(
                        onClick = { container.session.startEmpty(); onStart() },
                        colors = if (today != null) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(),
                        label = { Text(stringResource(R.string.empty_workout)) },
                        icon = { Text("＋", Modifier.clearAndSetSemantics { }) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    Button(
                        onClick = onCardio,
                        label = { Text(stringResource(R.string.cardio)) },
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item { ListHeader { Text(stringResource(R.string.routines)) } }
                if (routines.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.create_routines_on_phone),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                item {
                    Button(
                        onClick = onCreateRoutine,
                        label = { Text(stringResource(R.string.create_routine)) },
                        colors = ButtonDefaults.outlinedButtonColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                items(routines, key = { it.id }) { routine ->
                    Button(
                        onClick = { container.session.startRoutine(routine); onStart() },
                        label = { Text(routine.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = {
                            // Ejercicios y tiempo aproximado (series × 40 s + descansos)
                            val minutes = remember(routine) { (WorkoutEditor.estimatedRemainingSeconds(routine.toWorkout(0)) + 59) / 60 }
                            val exercises = pluralStringResource(R.plurals.n_exercises, routine.exercises.size, routine.exercises.size)
                            Text(if (minutes > 0) stringResource(R.string.routine_minutes_suffix, exercises, minutes) else exercises)
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            history.firstOrNull()?.let { last ->
                item { ListHeader { Text(stringResource(R.string.last)) } }
                item {
                    // Solo información: texto normal (un botón desactivado se ve apagado y TalkBack dice «desactivado»)
                    androidx.compose.foundation.layout.Column(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                    ) {
                        Text(last.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                        Text(
                            "${formatDuration(last.durationSeconds())} · ${unit.formatVolume(last.totalVolume)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    if (startToday != null) {
        ScreenScaffold(
            scrollState = listState,
            edgeButton = {
                EdgeButton(
                    onClick = { container.session.startRoutine(startToday); onStart() },
                    colors = ButtonDefaults.buttonColors(containerColor = Brand, contentColor = MaterialTheme.colorScheme.onPrimary),
                ) { EdgeLabel(stringResource(R.string.enf_start), fontWeight = FontWeight.Black, letterSpacing = 1.sp) }
            },
            content = body,
        )
    } else {
        ScreenScaffold(scrollState = listState, content = body)
    }
}

/** «HOY TOCA / Torso A / 6 ejercicios»: lo primero que se ve; EMPEZAR va en el borde inferior. */
@Composable
private fun TodayHero(routine: com.bestrong.core.model.Routine) {
    // Rediseño Bento: «Toca hoy» en el bloque del color de acción, como en el móvil
    val scheme = MaterialTheme.colorScheme
    // Primer elemento, arriba de una esfera redonda: más estrecho que la pantalla para que las esquinas del bloque
    // no se corten por el borde (con letra grande del sistema el bloque crece y sube)
    androidx.compose.foundation.layout.Column(
        Modifier
            .fillMaxWidth(TOP_ITEM_WIDTH)
            .padding(top = 12.dp, bottom = 4.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
            .background(scheme.primary)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.tile_today), style = KickerStyle, color = scheme.onPrimary.copy(alpha = 0.75f))
        Text(
            routine.displayName,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = scheme.onPrimary,
        )
        Text(
            pluralStringResource(R.plurals.n_exercises, routine.exercises.size, routine.exercises.size),
            style = KickerStyle,
            color = scheme.onPrimary.copy(alpha = 0.75f),
        )
    }
}

/** Ancho del bloque «Hoy toca» respecto a la pantalla: cabe entero en la parte de arriba de una esfera redonda. */
private const val TOP_ITEM_WIDTH = 0.74f
