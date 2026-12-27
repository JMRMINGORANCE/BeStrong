package com.bestrong.wear.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.openOnPhoneDialogCurvedText
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.Workout
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.core.stats.formatValue
import com.bestrong.core.util.formatDuration
import com.bestrong.wear.R
import com.bestrong.wear.WearContainer
import com.bestrong.wear.session.StemAction
import com.bestrong.wear.session.WorkoutSession
import kotlinx.coroutines.launch

@Composable
fun MenuScreen(
    session: WorkoutSession,
    onBack: () -> Unit,
    onAddExercise: () -> Unit,
    onInfo: () -> Unit,
    onDiscarded: () -> Unit,
    onCalibrate: () -> Unit = {},
) {
    val workout by session.workout.collectAsStateWithLifecycle()
    val index by session.exerciseIndex.collectAsStateWithLifecycle()
    val repCounting by session.repCounting.collectAsStateWithLifecycle()
    val unit = LocalWeightUnit.current
    val listState = rememberScalingLazyListState()
    val lowPower by session.lowPower.collectAsStateWithLifecycle()
    var maxHr by remember { mutableIntStateOf(session.maxHeartRate) }
    val voice = rememberVoiceInput(stringResource(R.string.voice_prompt)) { text -> if (session.applySpoken(text)) onBack() }
    val w = workout ?: return
    val context = androidx.compose.ui.platform.LocalContext.current
    val hasWeight = w.exercises.getOrNull(index)?.sets?.any { it.weightKg > 0 } == true
    val warnIfNot: (Boolean) -> Unit = { added -> warnIfNotLighter(context, added, hasWeight) }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            FinishEdgeButton(session, pending = w.exercises.any { e -> e.sets.any { !it.completed } })
        },
    ) { contentPadding ->
        ScalingLazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxWidth()) {
            item { ScreenTitle(w.name) }
            item {
                Text(
                    pluralStringResource(R.plurals.sets_volume, w.completedSetCount, w.completedSetCount, unit.formatVolume(w.totalVolume)),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
            }
            // Lo que queda (con el descanso en marcha) y a qué hora se acabaría
            item { RemainingEta(session, w) }
            item { ScreenTitle(stringResource(R.string.exercises)) }
            itemsIndexed(w.exercises, key = { _, we -> we.id }) { i, we ->
                val done = we.sets.count { it.completed }
                Button(
                    onClick = { session.selectExercise(i); onBack() },
                    label = { Text(we.exercise.displayName(), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    secondaryLabel = { Text(stringResource(R.string.done_of_sets, done, we.sets.size) + if (i == index) stringResource(R.string.current_suffix) else "") },
                    colors = exerciseColors(current = i == index, finished = done == we.sets.size),
                    border = if (done == we.sets.size && i != index) ButtonDefaults.outlinedButtonBorder(enabled = true) else CardBorder,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Button(
                    onClick = onInfo,
                    label = { Text(stringResource(R.string.menu_progress)) },
                    secondaryLabel = { Text(stringResource(R.string.menu_progress_sub)) },
                    colors = cardColors(),
                    border = CardBorder,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            voice?.let { launch ->
                item {
                    PillButton(stringResource(R.string.voice_set), onClick = launch)
                }
            }
            item {
                PillButton(stringResource(R.string.menu_warmup), onClick = { session.addWarmup(); onBack() })
            }
            // Drop set y series de descarga, como en el móvil (solo ejercicios con peso)
            if (w.exercises.getOrNull(index)?.exercise?.tracking == com.bestrong.core.model.TrackingType.WEIGHT_REPS) {
                item {
                    PillButton(stringResource(R.string.menu_drop_set), onClick = { warnIfNot(session.addDropSet()); onBack() })
                }
                item {
                    PillButton(stringResource(R.string.menu_back_off), onClick = { warnIfNot(session.addBackOff()); onBack() })
                }
            }
            item {
                PillButton(stringResource(R.string.add_set), onClick = { session.addSet(); onBack() })
            }
            setCorrections(w, index, session, onBack)
            item {
                PillButton(stringResource(R.string.add_exercise), onClick = onAddExercise)
            }
            item {
                val stem by session.stemAction.collectAsStateWithLifecycle()
                Button(
                    onClick = session::cycleStemAction,
                    label = { Text(stringResource(R.string.stem_button)) },
                    secondaryLabel = {
                        Text(
                            stringResource(
                                when (stem) {
                                    StemAction.COMPLETE_SET -> R.string.stem_complete
                                    StemAction.SKIP_REST -> R.string.stem_skip_rest
                                    StemAction.NEXT_EXERCISE -> R.string.stem_next
                                },
                            ),
                        )
                    },
                    colors = cardColors(),
                    border = CardBorder,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (session.repCounter.isAvailable) {
                item {
                    SwitchButton(
                        checked = repCounting,
                        onCheckedChange = session::setRepCounting,
                        label = { Text(stringResource(R.string.count_reps)) },
                        secondaryLabel = { Text(stringResource(R.string.with_accelerometer)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (session.repCounter.isAvailable) {
                item {
                    PillButton(stringResource(R.string.calibrate), onClick = onCalibrate)
                }
            }
            item {
                Button(
                    onClick = { maxHr = session.cycleMaxHeartRate() },
                    label = { Text(stringResource(R.string.max_hr)) },
                    secondaryLabel = { Text(stringResource(R.string.max_hr_value, maxHr)) },
                    colors = cardColors(),
                    border = CardBorder,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                SwitchButton(
                    checked = lowPower,
                    onCheckedChange = session::setLowPower,
                    label = { Text(stringResource(R.string.low_power)) },
                    secondaryLabel = { Text(stringResource(R.string.low_power_sub)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item { DiscardButton(session, onDiscarded) }
        }
    }
}

/** «≈ 25 min · fin 18:45»: lo que queda, con el descanso en marcha. */
@Composable
private fun RemainingEta(session: WorkoutSession, w: Workout) {
    val rest by session.rest.collectAsStateWithLifecycle()
    val settings by session.settings.collectAsStateWithLifecycle()
    // Se recalcula cada 30 s mientras el menú sigue abierto
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            kotlinx.coroutines.delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    val remaining = WorkoutEditor.estimatedRemainingSeconds(w, nowEpochMs = now, warmupRestSeconds = settings.warmupRestSeconds, restEndsAtEpochMs = rest?.endsAtEpochMs)
    if (remaining <= 0) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(java.util.Locale.getDefault(), if (android.text.format.DateFormat.is24HourFormat(context)) "Hm" else "hm")
    val ends = java.time.format.DateTimeFormatter.ofPattern(pattern)
        .format(java.time.Instant.ofEpochMilli(now + remaining * 1000L).atZone(java.time.ZoneId.systemDefault()))
    Text(stringResource(R.string.remaining_eta, (remaining + 59) / 60, ends), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 10.dp))
}

/** Selector de ejercicios en el reloj: recientes primero, luego por grupo muscular. */
@Composable
fun ExercisePickerScreen(container: WearContainer, onPick: (Exercise) -> Unit) {
    val history by container.store.history.collectAsStateWithLifecycle()
    val routines by container.store.routines.collectAsStateWithLifecycle()
    var muscle by remember { mutableStateOf<MuscleGroup?>(null) }
    val listState = rememberScalingLazyListState()
    // Ejercicios personalizados del móvil llegan dentro del historial/rutinas
    val known = (
        ExerciseLibrary.all +
            routines.flatMap { r -> r.exercises.map { it.exercise } } +
            history.flatMap { w -> w.exercises.map { it.exercise } }
        ).distinctBy { it.id }
        // Sin los ocultos en la biblioteca del móvil (los recientes sí: ya se hicieron)
        .filter { it.id !in container.store.settings.value.hiddenExercises }
    val recent = history.flatMap { w -> w.exercises.map { it.exercise } }.distinctBy { it.id }.take(6)

    ScreenScaffold(scrollState = listState) { contentPadding ->
        ScalingLazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxWidth()) {
            val m = muscle
            if (m == null) {
                if (recent.isNotEmpty()) {
                    item { ScreenTitle(stringResource(R.string.recent)) }
                    items(recent, key = { "r-" + it.id }) { ex ->
                        PillButton(ex.displayName(), onClick = { onPick(ex) })
                    }
                }
                item { ScreenTitle(stringResource(R.string.muscle_group)) }
                items(MuscleGroup.entries.filter { g -> known.any { it.primaryMuscle == g } }, key = { it.name }) { g ->
                    PillButton(g.label(), onClick = { muscle = g })
                }
            } else {
                item {
                    Button(onClick = { muscle = null }, label = { Text(stringResource(R.string.back_to, m.label())) }, colors = ButtonDefaults.outlinedButtonColors(), modifier = Modifier.fillMaxWidth())
                }
                items(known.filter { it.primaryMuscle == m }.sortedBy { it.id }, key = { it.id }) { ex ->
                    Button(
                        onClick = { onPick(ex) },
                        label = { Text(ex.displayName(), maxLines = 2) },
                        secondaryLabel = { Text(ex.equipment.label()) },
                        colors = cardColors(),
                        border = CardBorder,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
fun SummaryScreen(session: WorkoutSession, onDone: () -> Unit) {
    val summary by session.summary.collectAsStateWithLifecycle()
    val unit = LocalWeightUnit.current
    val s = summary ?: return
    val w = s.workout
    val listState = rememberScalingLazyListState()
    // «En el móvil»: abre este entreno en el Historial del móvil (con la animación estándar de Wear)
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var openedOnPhone by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    ScreenScaffold(
        scrollState = listState,
        edgeButton = { EdgeButton(onClick = onDone) { EdgeLabel(stringResource(R.string.done)) } },
    ) { contentPadding ->
        ScalingLazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxWidth()) {
            // «Enfoque»: «TORSO A · 54:10» arriba, en pequeño; lo que manda son los anillos
            item {
                Text(
                    "${w.name.uppercase()} · ${formatDuration(w.durationSeconds())}",
                    style = KickerStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            // Anillos de series, volumen y duración (propuesta 08)
            item { SummaryRings(s) }
            // «18 series · 8.420 kg» en verde (hecho) y los récords en ámbar
            item {
                Text(
                    pluralStringResource(R.plurals.sets_volume, w.completedSetCount, w.completedSetCount, unit.formatVolume(w.totalVolume)),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = Done,
                    textAlign = TextAlign.Center,
                )
            }
            if (s.records.isNotEmpty()) item { RecordCount(s.records.size) }
            item {
                androidx.wear.compose.material3.Button(
                    onClick = {
                        scope.launch {
                            if (com.bestrong.wear.data.PhoneLink.openWorkout(context, w.id)) {
                                openedOnPhone = true
                            } else {
                                android.widget.Toast.makeText(context, R.string.open_on_phone_failed, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = cardColors(),
                    border = CardBorder,
                    icon = { androidx.wear.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_phone), null) },
                    label = { Text(stringResource(R.string.open_on_phone)) },
                )
            }
            item { Text(w.name, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }
            item { Text(stringResource(R.string.summary_duration, formatDuration(w.durationSeconds()))) }
            item { Text(pluralStringResource(R.plurals.summary_volume, w.completedSetCount, unit.formatVolume(w.totalVolume), w.completedSetCount)) }
            w.avgHeartRate?.let { item { Text(stringResource(R.string.summary_hr, it, w.maxHeartRate?.toString() ?: "--"), color = HeartRed) } }
            w.calories?.let { item { Text(stringResource(R.string.summary_kcal, it)) } }
            // Solo los ejercicios que tienen con qué compararse (ComparisonKind.NONE no sale)
            fun kindOf(c: com.bestrong.core.stats.WorkoutStats.ExerciseComparison) =
                com.bestrong.core.util.ComparisonKind.of(w.exercises.firstOrNull { it.exercise.id == c.exerciseId }?.exercise?.tracking)
            val shown = s.comparisons.filter { kindOf(it) != com.bestrong.core.util.ComparisonKind.NONE }
            if (shown.isNotEmpty()) {
                item { ScreenTitle(stringResource(R.string.vs_last)) }
                items(shown.take(5)) { c ->
                    val name = ExerciseLibrary.byId(c.exerciseId)?.displayName() ?: c.exerciseName
                    // Según el ejercicio: volumen con peso, reps sin peso, tiempo en los de tiempo
                    val (delta, text) = when (kindOf(c)) {
                        com.bestrong.core.util.ComparisonKind.REPS -> c.repsDelta.toDouble() to stringResource(R.string.vs_reps, com.bestrong.core.util.signedCount(c.repsDelta))
                        com.bestrong.core.util.ComparisonKind.TIME -> c.durationDelta.toDouble() to com.bestrong.core.util.signedDuration(c.durationDelta)
                        com.bestrong.core.util.ComparisonKind.DISTANCE -> com.bestrong.core.util.distanceComparison(c)
                        else -> c.volumeDelta to signedVolume(c.volumeDelta, unit)
                    }
                    Text(
                        stringResource(R.string.vs_line, name, text),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (delta > 0) Done else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (s.records.isNotEmpty()) {
                item { ListHeader { Text(pluralStringResource(R.plurals.n_records, s.records.size, s.records.size)) } }
                items(s.records) { pr ->
                    Text(
                        "★ ${recordName(pr)}: ${pr.type.formatValue(pr.value, unit)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Record,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            // «La próxima vez»: el peso que toca subir (o mantener) en cada ejercicio
            if (s.nextTime.isNotEmpty()) {
                item { ScreenTitle(stringResource(R.string.next_time_title)) }
                items(s.nextTime.take(5)) { n ->
                    val name = ExerciseLibrary.byId(n.exerciseId)?.displayName() ?: n.exerciseName
                    val arrow = when {
                        n.direction > 0 -> "▲"
                        n.direction < 0 -> "▼"
                        else -> "="
                    }
                    val factor = w.exercises.firstOrNull { it.exercise.id == n.exerciseId }?.exercise?.let { session.settings.value.weightFactor(it) } ?: 1
                    Text(
                        "$arrow $name · ${unit.format(n.weightKg * factor, withUnit = true)} × ${n.reps}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (n.direction > 0) Done else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item { Text(stringResource(R.string.syncs_with_phone), style = MaterialTheme.typography.labelSmall) }
        }
    }
    val phoneText = stringResource(R.string.open_on_phone_dialog)
    val phoneStyle = androidx.wear.compose.material3.OpenOnPhoneDialogDefaults.curvedTextStyle
    androidx.wear.compose.material3.OpenOnPhoneDialog(
        visible = openedOnPhone,
        onDismissRequest = { openedOnPhone = false },
        curvedText = { openOnPhoneDialogCurvedText(phoneText, phoneStyle) },
    ) { androidx.wear.compose.material3.OpenOnPhoneDialogDefaults.Icon() }
}

/** Correcciones: quitar una serie pendiente, el RPE de la última serie y deshacer la última marcada. */
private fun ScalingLazyListScope.setCorrections(w: Workout, index: Int, session: WorkoutSession, onBack: () -> Unit) {
    if (w.exercises.getOrNull(index)?.sets?.any { !it.completed } == true) {
        item {
            PillButton(stringResource(R.string.remove_set), onClick = { if (session.removePendingSet()) onBack() })
        }
    }
    // RPE de la última serie normal hecha (de todo el entreno: tras la última de un ejercicio el actual ya es el
    // siguiente): cada toque pasa al siguiente (6…10 y «—»)
    com.bestrong.core.session.WorkoutEditor.lastCompletedNormal(w)?.second?.let { last ->
        item {
            Button(
                onClick = { session.cycleLastSetRpe() },
                label = { Text(stringResource(R.string.last_set_rpe, last.rpe?.let { com.bestrong.core.util.formatRpe(it) } ?: "—")) },
                colors = cardColors(),
                border = CardBorder,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (w.completedSetCount > 0) {
        item {
            PillButton(stringResource(R.string.undo_last_set), onClick = { if (session.undoLastSet()) onBack() })
        }
    }
}

/** Volumen con signo; menos de medio kilo es «±0». */
private fun signedVolume(v: Double, unit: com.bestrong.core.util.WeightUnit): String = when {
    kotlin.math.abs(v) < 0.5 -> "±0"
    v > 0 -> "+" + unit.formatVolume(v)
    else -> "−" + unit.formatVolume(-v)
}

/** Si no se pudo bajar más el peso, se dice (si no, el menú se cerraría sin hacer nada). */
private fun warnIfNotLighter(context: android.content.Context, added: Boolean, hasWeight: Boolean) {
    // Sin peso apuntado todavía no hay de dónde bajar: se dice eso
    if (!added) android.widget.Toast.makeText(context, if (hasWeight) R.string.cannot_go_lighter else R.string.enter_weight_first, android.widget.Toast.LENGTH_SHORT).show()
}

/** Nombre del ejercicio del récord en el idioma del reloj (el récord lo guarda en español). */
@Composable
private fun recordName(pr: com.bestrong.core.stats.PersonalRecord): String = ExerciseLibrary.byId(pr.exerciseId)?.displayName() ?: pr.exerciseName

/** Descartar: «toca otra vez» con vibración, y caduca a los 3 s (un toque mucho después no descarta el entreno). */
@Composable
private fun DiscardButton(session: WorkoutSession, onDiscarded: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.LaunchedEffect(confirm) {
        if (confirm) {
            kotlinx.coroutines.delay(CONFIRM_TIMEOUT_MS)
            confirm = false
        }
    }
    Button(
        onClick = {
            if (confirm) {
                session.discard()
                onDiscarded()
            } else {
                confirm = true
                view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            }
        },
        label = { Text(stringResource(if (confirm) R.string.tap_again_discard else R.string.discard_workout)) },
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Terminar: con series pendientes pide un segundo toque (un roce desde el «⋯» no cierra el entreno para siempre). */
@Composable
private fun FinishEdgeButton(session: WorkoutSession, pending: Boolean) {
    var confirm by remember { mutableStateOf(false) }
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.LaunchedEffect(confirm) {
        if (confirm) {
            kotlinx.coroutines.delay(CONFIRM_TIMEOUT_MS)
            confirm = false
        }
    }
    EdgeButton(
        onClick = {
            if (!pending || confirm) {
                session.finish()
            } else {
                confirm = true
                view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            }
        },
    ) { EdgeLabel(stringResource(if (confirm) R.string.finish_confirm else R.string.finish)) }
}

/** Cuánto espera un «toca otra vez» antes de volver a su estado normal. */
private const val CONFIRM_TIMEOUT_MS = 3_000L

/** «☆ 2 récords» en ámbar, bajo los anillos del resumen. */
@Composable
private fun RecordCount(count: Int) {
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.wear.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(R.drawable.ic_aur_star),
            contentDescription = null,
            tint = Record,
            modifier = Modifier.padding(end = 4.dp).size(13.dp),
        )
        Text(pluralStringResource(R.plurals.aur_wear_records, count, count), style = MaterialTheme.typography.labelMedium, color = Record)
    }
}

/** Aurora: el ejercicio actual en el violeta apagado, los terminados con borde, el resto en tarjeta oscura. */
@Composable
private fun exerciseColors(current: Boolean, finished: Boolean) = when {
    current -> ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    finished -> ButtonDefaults.outlinedButtonColors()
    else -> cardColors()
}
