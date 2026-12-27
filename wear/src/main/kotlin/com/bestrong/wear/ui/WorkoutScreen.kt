package com.bestrong.wear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TextButton
import androidx.wear.compose.material3.TextButtonDefaults
import com.bestrong.core.model.SetType
import com.bestrong.core.model.TrackingType
import com.bestrong.core.util.formatDuration
import com.bestrong.wear.R
import com.bestrong.wear.session.RotaryTarget
import com.bestrong.wear.session.WorkoutSession
import kotlinx.coroutines.delay

/**
 * Pantalla principal del entreno en el reloj (pensada para la esfera de 47 mm del Watch Ultra).
 * - Bisel/corona: ajusta el campo seleccionado (peso o reps). Toca el número para cambiar de campo.
 * - Botón inferior (EdgeButton) o botón rápido del Ultra: completar serie.
 */
@Composable
fun WorkoutScreen(
    session: WorkoutSession,
    onRest: () -> Unit,
    onMenu: () -> Unit,
    onAddExercise: () -> Unit,
    onNoWorkout: () -> Unit,
) {
    val workout by session.workout.collectAsStateWithLifecycle()
    val index by session.exerciseIndex.collectAsStateWithLifecycle()
    val metrics by session.metrics.collectAsStateWithLifecycle()
    val repCounting by session.repCounting.collectAsStateWithLifecycle()
    // Marcas del móvil: si llegan nuevas, la pista «N reps = récord» se recalcula
    val records by session.recordsVersion.collectAsStateWithLifecycle(initialValue = Unit to Unit)
    val countedReps by session.repCounter.reps.collectAsStateWithLifecycle()
    val repConfidence by session.repCounter.confidence.collectAsStateWithLifecycle()
    val sharedSettings = session.settings.collectAsStateWithLifecycle().value
    val pinnedNotes = sharedSettings.pinnedNotes
    val velocity by session.velocityInfo.collectAsStateWithLifecycle()
    val voice = rememberVoiceInput(stringResource(R.string.voice_prompt)) { session.applySpoken(it) }
    val unit = LocalWeightUnit.current
    val focus = remember { FocusRequester() }
    var accumulated by remember { mutableFloatStateOf(0f) }
    // Aurora: al girar el bisel, la cifra que cambia se enmarca en violeta un momento («ajuste con bisel»)
    var turnedAt by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    val adjusting by androidx.compose.runtime.produceState(false, turnedAt) {
        value = turnedAt > 0L
        if (value) {
            delay(ADJUST_HIGHLIGHT_MS)
            value = false
        }
    }
    val view = androidx.compose.ui.platform.LocalView.current
    // Sin entreno (notificación o tile antiguos) el foco no llega a engancharse: no debe cerrar la app
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    val w = workout
    if (w == null) {
        LaunchedEffect(Unit) { onNoWorkout() }
        return
    }
    val we = w.exercises.getOrNull(index)
    val factor = we?.let { sharedSettings.weightFactor(it.exercise) } ?: 1
    val set = we?.sets?.firstOrNull { !it.completed }
    val setNumber = we?.sets?.indexOf(set)?.plus(1) ?: 0
    val previous = we?.let { com.bestrong.core.session.WorkoutEditor.previousMatch(it.sets, setNumber - 1, session.previousFor(it.exercise.id)) }

    val completeDescription = stringResource(R.string.complete_set)
    // Con letra grande del sistema la hora de arriba se oculta (el tiempo del entreno ya está en pantalla)
    val hideTime = largeFont
    val scroll = rememberScrollState()
    // Cada serie se empieza a ver por arriba: el ejercicio, el peso y las reps
    LaunchedEffect(we?.id, set?.id) { scroll.scrollTo(0) }
    ScreenScaffold(scrollState = scroll, timeText = timeUnless(hideTime)) {
        Box(
            Modifier
                .fillMaxSize()
                .onRotaryScrollEvent { event ->
                    // Acumula el giro: un "clic" del bisel ≈ un paso
                    accumulated += event.verticalScrollPixels
                    val steps = (accumulated / ROTARY_STEP_PX).toInt()
                    if (steps != 0) {
                        accumulated -= steps * ROTARY_STEP_PX
                        turnedAt = System.currentTimeMillis()
                        // Un toque por paso: se ajusta sin mirar
                        repeat(kotlin.math.abs(steps)) {
                            session.rotaryStep(if (steps > 0) 1 else -1)
                            view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                        }
                    }
                    true
                }
                // Botón rápido / botones físicos del Galaxy Watch Ultra: completar serie
                .onPreviewKeyEvent { e ->
                    if (e.key.nativeKeyCode in STEM_KEYS) {
                        if (e.type == KeyEventType.KeyUp && session.onStemInWorkout()) onRest()
                        true
                    } else {
                        false
                    }
                }
                .focusRequester(focus)
                .focusable(),
        ) {
            // Aurora: lo hecho del entreno en un arco fino por el borde de la esfera
            val progress = if (w.totalSetCount > 0) w.completedSetCount.toFloat() / w.totalSetCount else 0f
            EdgeProgressArc(progress, width = if (compactScreen) 3.dp else 4.dp)
            // Lo que no cabe queda debajo, a un gesto del dedo: nada se corta ni pasa por debajo de HECHA
            RoundScreenColumn(scroll = scroll, top = topSpace(hideTime), bottom = if (set != null) edgeSpace else 14.dp, edgeMargin = ARC_CLEARANCE) {
                MetricsLine(w, metrics, session)
                if (we == null) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.add_first_exercise), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onMenu, colors = TextButtonDefaults.filledTonalTextButtonColors(), modifier = Modifier.describedAs(stringResource(R.string.a11y_menu))) { Text("⋯") }
                        TextButton(onClick = onAddExercise, colors = TextButtonDefaults.filledTextButtonColors(), modifier = Modifier.describedAs(stringResource(R.string.a11y_add_exercise))) { Text("＋") }
                    }
                    return@RoundScreenColumn
                }
                // La serie y el ejercicio en una etiqueta pequeña; lo grande es el peso. La serie va delante (en blanco)
                // para que se vea siempre, aunque el nombre sea larguísimo
                ExerciseLine(set?.let { "$setNumber/${we.sets.size}" }, we.exercise.displayName())
                if (set == null) {
                    Text(stringResource(R.string.exercise_done), color = Done, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = session::addSet, colors = TextButtonDefaults.filledTonalTextButtonColors(), modifier = Modifier.describedAs(stringResource(R.string.a11y_add_one_set))) { Text("+1") }
                        TextButton(onClick = onMenu, colors = TextButtonDefaults.filledTonalTextButtonColors(), modifier = Modifier.describedAs(stringResource(R.string.a11y_menu))) { Text("⋯") }
                        TextButton(onClick = session::nextExercise, enabled = index < w.exercises.lastIndex, modifier = Modifier.describedAs(stringResource(R.string.a11y_next_exercise))) { Text("▶") }
                    }
                    return@RoundScreenColumn
                }
                // La cifra que mueve la corona, con el menú ⋯ y el ejercicio siguiente a los lados
                val round = Modifier.size(sideButtonSize)
                val figures = we.exercise.tracking == TrackingType.DURATION || we.exercise.tracking == TrackingType.CARDIO
                SideButtonsRow(
                    height = if (figures) {
                        62.dp
                    } else if (compactScreen) {
                        47.dp
                    } else {
                        53.dp
                    },
                    start = { TextButton(onClick = onMenu, colors = TextButtonDefaults.filledTonalTextButtonColors(), modifier = round.describedAs(stringResource(R.string.a11y_menu))) { Text("⋯") } },
                    end = {
                        TextButton(
                            onClick = session::nextExercise,
                            enabled = index < w.exercises.lastIndex,
                            colors = TextButtonDefaults.filledTonalTextButtonColors(),
                            modifier = round.describedAs(stringResource(R.string.a11y_next_exercise)),
                        ) { Text("▶") }
                    },
                ) {
                    when (we.exercise.tracking) {
                        TrackingType.DURATION -> BigValue("${set.durationSec}", "s", selected = true, onClick = null)
                        TrackingType.CARDIO -> if (set.isRunning) {
                            CardioStopwatch(set.startedAtEpochMs ?: 0L, w.pausedAtEpochMs)
                        } else {
                            BigValue("${set.durationSec / 60}", "min", selected = true, onClick = null)
                        }
                        else -> MainValue(we, set, unit, factor, session, adjusting)
                    }
                }
                // Con letra grande o en esferas pequeñas, dictar la serie está en el menú ⋯
                SecondValue(we, set, session, voice.takeIf { !compactScreen }, adjusting)
                if (repCounting) {
                    CountedRepsLine(countedReps, repConfidence, onAdjust = session::adjustCountedReps)
                    velocity?.let { v ->
                        Text(
                            stringResource(R.string.velocity_info, "%.2f".format(v.lastVelocity), v.rir?.toString() ?: "?"),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                // Avisos, de más a menos útil mientras se entrena: los que no caben se ven deslizando
                previous?.let {
                    Text(
                        stringResource(R.string.previous_any, setText(it, we.exercise.tracking, unit, stringResource(R.string.unit_reps), factor)),
                        // «La última vez» bien visible: es lo que hay que batir; tocarla la copia en esta serie
                        style = MaterialTheme.typography.labelMedium,
                        color = KickerTint,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.clickable(onClickLabel = stringResource(R.string.copy_previous)) { session.copyPrevious(it) },
                    )
                }
                // Reps que batirían tu récord con este peso (solo series que cuentan)
                if (we.exercise.tracking == TrackingType.WEIGHT_REPS && set.countsForRecords) {
                    // Solo cambia con las series hechas (no a cada giro de la corona)
                    val doneSignature = w.exercises.sumOf { e -> e.completedSets.sumOf { it.estimatedOneRepMax } }
                    val best = remember(we.exercise.id, doneSignature, records) { session.bestOneRepMax(we.exercise.id) }
                    best?.let { com.bestrong.core.stats.OneRepMax.repsToBeat(it, set.weightKg) }?.let { reps ->
                        RecordChip(pluralStringResource(R.plurals.aur_wear_record_with, reps, reps))
                    }
                }
                // Las reps que planea la rutina para esta serie, si difieren de lo que pone
                set?.targetReps?.takeIf { it != set.reps && we.exercise.tracking == TrackingType.WEIGHT_REPS }?.let { planned ->
                    Text(stringResource(R.string.planned_reps, planned), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val typeLabel = when (set.type) {
                    SetType.WARMUP -> stringResource(R.string.type_warmup)
                    SetType.DROP -> stringResource(R.string.type_drop)
                    SetType.FAILURE -> stringResource(R.string.type_failure)
                    else -> ""
                }
                if (typeLabel.isNotBlank()) Text(typeLabel, style = MaterialTheme.typography.labelSmall, color = KickerTint)
                we.targetRpe?.takeIf { we.exercise.tracking == TrackingType.WEIGHT_REPS && set.type == SetType.NORMAL }?.let { rpe ->
                    // Con historial, el peso orientativo para las reps de esta serie a ese RPE
                    val load = remember(we.exercise.id, set.reps, rpe, records) { session.targetRpeLoadKg(we.exercise, set.reps, rpe) }
                    Text(
                        stringResource(R.string.target_rpe_short, com.bestrong.core.util.formatRpe(rpe)) + load?.let { " · ≈" + unit.format(it * factor) }.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = KickerTint,
                        // Tocar pone ese peso en la serie actual
                        modifier = if (load != null) Modifier.clickable(onClickLabel = stringResource(R.string.use_this_weight)) { session.setCurrentWeight(load) } else Modifier,
                    )
                }
                // Rango de la doble progresión (lo elige el móvil)
                if (we.exercise.tracking == TrackingType.WEIGHT_REPS) {
                    session.settings.collectAsStateWithLifecycle().value.repRangeFor(we.exercise.id)?.let { r ->
                        Text(stringResource(R.string.rep_range_short, r.first, r.last), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (we.supersetId != null) Text(stringResource(R.string.superset), style = MaterialTheme.typography.labelSmall, color = KickerTint)
                // Nota fija del móvil (asiento, agarre…), en una línea
                pinnedNotes[we.exercise.id]?.let {
                    Text("📌 $it", style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
            if (set != null) {
                val startsTimer = we?.exercise?.tracking == TrackingType.CARDIO && !set.isRunning
                val edgeDescription = if (startsTimer) stringResource(R.string.cardio_start) else completeDescription
                EdgeButton(
                    onClick = { if (session.completeSet()) onRest() },
                    buttonSize = edgeSize,
                    // «Enfoque»: HECHA en el borde inferior, en el color de acción
                    colors = edgeActionColors(),
                    modifier = Modifier.align(Alignment.BottomCenter).semantics { contentDescription = edgeDescription },
                ) {
                    // Cardio: ▶ arranca el cronómetro (y el reloj pasa al modo de esa máquina); HECHA lo para
                    if (startsTimer) {
                        Text("▶", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    } else {
                        DoneLabel()
                    }
                }
            }
        }
    }
}

@Composable
private fun BigValue(value: String, unit: String, selected: Boolean, onClick: (() -> Unit)?) {
    // Zona táctil de 48 dp: es lo que elige qué ajusta la corona. Como opción seleccionable (TalkBack dice cuál
    // está marcada); sin [onClick] (duración, cronómetro) no se anuncia como un botón que no hace nada
    val choose = onClick?.let { Modifier.selectable(selected = selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = it) } ?: Modifier
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).then(choose).padding(horizontal = 4.dp),
    ) {
        // Un bloque de más de una hora («1:05:33») encoge lo justo para caber entre los botones
        FigureText(value, 30f, Modifier.height(34.dp).wrapContentHeight(), color = if (selected) Brand else MaterialTheme.colorScheme.onSurface)
        Text(unit, style = MaterialTheme.typography.labelSmall)
        Box(Modifier.size(width = 24.dp, height = 2.dp).background(if (selected) Brand else Color.Transparent))
    }
}

/** Repeticiones de la serie (o metros), con su unidad. */
@Composable
private fun countOf(we: com.bestrong.core.model.WorkoutExercise, set: com.bestrong.core.model.WorkoutSet): Pair<String, String> =
    if (we.exercise.tracking == TrackingType.DISTANCE) "${set.distanceM.toInt()}" to "m" else "${set.reps}" to stringResource(R.string.unit_reps)

/** El peso, enorme (o las reps, o los metros, si no hay peso). Lo marcado es lo que mueve el bisel. */
@Composable
private fun MainValue(
    we: com.bestrong.core.model.WorkoutExercise,
    set: com.bestrong.core.model.WorkoutSet,
    unit: com.bestrong.core.util.WeightUnit,
    factor: Int,
    session: WorkoutSession,
    adjusting: Boolean,
) {
    if (com.bestrong.wear.session.showsWeight(we, set)) {
        val selected = session.effectiveTarget(we, set) == RotaryTarget.WEIGHT
        HeroValue(unit.format(set.weightKg * factor), unit.label, selected = selected, adjusting = adjusting) { session.setRotaryTarget(RotaryTarget.WEIGHT) }
    } else {
        val (value, label) = countOf(we, set)
        HeroValue(value, label, selected = true, adjusting = adjusting) { session.setRotaryTarget(RotaryTarget.REPS) }
    }
}

/** «kg × 5 reps» debajo del peso (tocar las reps les pasa el bisel) y, si cabe, el botón para dictar la serie. */
@Composable
private fun SecondValue(
    we: com.bestrong.core.model.WorkoutExercise,
    set: com.bestrong.core.model.WorkoutSet,
    session: WorkoutSession,
    onVoice: (() -> Unit)?,
    adjusting: Boolean,
) {
    val strength = we.exercise.tracking != TrackingType.DURATION && we.exercise.tracking != TrackingType.CARDIO
    val withCount = strength && com.bestrong.wear.session.showsWeight(we, set)
    if (!withCount && onVoice == null) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (withCount) {
            Text(LocalWeightUnit.current.label, fontSize = fixedSp(13f), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            val (value, label) = countOf(we, set)
            CountValue(value, label, selected = session.effectiveTarget(we, set) == RotaryTarget.REPS, adjusting = adjusting) { session.setRotaryTarget(RotaryTarget.REPS) }
        }
        onVoice?.let { launch ->
            TextButton(onClick = launch, colors = TextButtonDefaults.filledTonalTextButtonColors(), modifier = Modifier.size(36.dp).describedAs(stringResource(R.string.a11y_voice))) { Text("🎤", fontSize = fixedSp(13f)) }
        }
    }
}

/** Tamaño de la cifra grande de la serie: algo menor con letra grande o en esferas pequeñas. */
private val heroSize: Float
    @Composable @androidx.compose.runtime.ReadOnlyComposable
    get() = if (compactScreen) 42f else 48f

/**
 * La cifra grande de la serie. Tocarla hace que el bisel la ajuste; la raya de acento debajo dice cuál manda y, al girar
 * el bisel, se enmarca en violeta (Aurora).
 */
@Composable
private fun HeroValue(value: String, unit: String, selected: Boolean, adjusting: Boolean, onClick: () -> Unit) {
    val boxed = selected && adjusting
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "$value $unit" },
    ) {
        Box(
            Modifier
                .clip(shape)
                .background(if (boxed) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .border(2.dp, if (boxed) Brand else Color.Transparent, shape)
                .padding(horizontal = 8.dp),
        ) {
            FigureText(value, heroSize, Modifier.height((heroSize + 2).dp).wrapContentHeight())
        }
        Box(Modifier.size(width = 28.dp, height = 2.dp).background(if (selected && !boxed) Brand else Color.Transparent))
    }
}

/** «× 5 reps» bajo el peso: tocarlo pasa el bisel a las reps (en el color de acción mientras manda). */
@Composable
private fun CountValue(value: String, label: String, selected: Boolean, adjusting: Boolean, onClick: () -> Unit) {
    val text = androidx.compose.ui.text.buildAnnotatedString {
        append("× $value")
        pushStyle(androidx.compose.ui.text.SpanStyle(fontSize = fixedSp(12f), fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant))
        append(" $label")
        pop()
    }
    Text(
        text,
        style = FigureStyle,
        fontWeight = FontWeight.Bold,
        // Parte de la cifra grande de la serie: tamaño fijo para que la pantalla quepa con letra grande
        fontSize = fixedSp(18f),
        color = if (selected) Brand else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = if (compactScreen) 22.dp else 28.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(if (selected && adjusting) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        textAlign = TextAlign.Center,
    )
}

/** «1/4 · Press banca»: la serie en blanco y el ejercicio apagado. */
@Composable
private fun ExerciseLine(position: String?, name: String) {
    val strong = androidx.compose.ui.text.SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
    val text = androidx.compose.ui.text.buildAnnotatedString {
        position?.let {
            pushStyle(strong)
            append(it)
            pop()
            append("\u00A0· ")
        }
        append(name)
    }
    val style = fittedKicker.let { if (compactScreen) it.copy(letterSpacing = 0.2.sp) else it.copy(letterSpacing = 0.2.sp, fontSize = 12.sp) }
    Text(text, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
}

/** «✓ HECHA» en el borde inferior (sin el ✓ si hace falta el sitio). */
@Composable
private fun DoneLabel() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!compactScreen) {
            androidx.wear.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_aur_check), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
        }
        EdgeLabel(stringResource(R.string.enf_done), fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
    }
}

private const val ADJUST_HIGHLIGHT_MS = 1_500L

/** Margen del texto con el borde: deja libre el arco de progreso. */
private val ARC_CLEARANCE = 7.dp

private const val ROTARY_STEP_PX = 48f

/** Botones físicos: en el Watch Ultra el botón rápido se puede asignar a la app en Ajustes › Funciones avanzadas. */
internal val STEM_KEYS = setOf(
    android.view.KeyEvent.KEYCODE_STEM_PRIMARY,
    android.view.KeyEvent.KEYCODE_STEM_1,
    android.view.KeyEvent.KEYCODE_STEM_2,
    android.view.KeyEvent.KEYCODE_STEM_3,
)

/** Cronómetro del bloque de cardio en marcha (mm:ss), actualizado cada segundo; parado con el entreno en pausa. */
@Composable
private fun CardioStopwatch(startedAtEpochMs: Long, pausedAt: Long?) {
    val elapsed by androidx.compose.runtime.produceState(0L, startedAtEpochMs, pausedAt) {
        while (true) {
            value = (((pausedAt ?: System.currentTimeMillis()) - startedAtEpochMs) / 1000).coerceAtLeast(0)
            kotlinx.coroutines.delay(1000)
        }
    }
    BigValue(com.bestrong.core.util.formatDuration(elapsed), "", selected = true, onClick = null)
}

/** Tiempo del entreno: el reloj de cada segundo solo redibuja esta etiqueta, no toda la pantalla del entreno. */
@Composable
private fun ElapsedText(w: com.bestrong.core.model.Workout) {
    val now = rememberVisibleNow(1_000)
    Text(formatDuration(w.durationSeconds(now)), style = metricStyle)
}

/**
 * «Contadas: 8 · fiable» con «−» y «+» para corregir de un toque antes de marcar la serie (lo que se guarda es este
 * número). La confianza dice si conviene revisarlo.
 */
@Composable
internal fun CountedRepsLine(reps: Int, confidence: com.bestrong.core.sensors.RepConfidence, onAdjust: (Int) -> Unit) {
    val conf = stringResource(
        when (confidence) {
            com.bestrong.core.sensors.RepConfidence.HIGH -> R.string.rep_conf_high
            com.bestrong.core.sensors.RepConfidence.MEDIUM -> R.string.rep_conf_medium
            com.bestrong.core.sensors.RepConfidence.LOW -> R.string.rep_conf_low
        },
    )
    val color = when (confidence) {
        com.bestrong.core.sensors.RepConfidence.HIGH -> Done
        com.bestrong.core.sensors.RepConfidence.MEDIUM -> MaterialTheme.colorScheme.secondary
        com.bestrong.core.sensors.RepConfidence.LOW -> MaterialTheme.colorScheme.error
    }
    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
        CountStep("−", stringResource(R.string.count_minus)) { onAdjust(-1) }
        // Con letra grande se parte en dos líneas entre «−» y «+» en vez de salirse de la esfera
        Text(
            stringResource(R.string.counted_reps_conf, reps, conf),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false),
        )
        CountStep("+", stringResource(R.string.count_plus)) { onAdjust(1) }
    }
}

/** Botón pequeño de texto (48 dp de zona táctil) para corregir el recuento. */
@Composable
private fun CountStep(symbol: String, description: String, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        Modifier.size(36.dp)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = MaterialTheme.typography.titleMedium, fontSize = fixedSp(16f), color = Brand)
    }
}

/** Tiempo, pulso y zona (o kcal), en una línea: arriba de la esfera hay poco ancho y lo que no cabe entero no sale. */
@Composable
private fun MetricsLine(w: com.bestrong.core.model.Workout, metrics: com.bestrong.wear.session.HealthMetrics, session: WorkoutSession) {
    FitRow(spacing = if (compactScreen) 6.dp else 8.dp) {
        ElapsedText(w)
        HeartRate("${metrics.heartRate ?: "--"}")
        // Una sola línea en pantallas redondas pequeñas: con zona no caben también las kcal (siguen en el menú)
        val zone = session.heartRateZone(metrics.heartRate)
        if (zone > 0) {
            Text(stringResource(R.string.hr_zone, zone), style = metricStyle, color = KickerTint, maxLines = 1, softWrap = false)
        } else {
            metrics.calories?.let { Text(stringResource(R.string.kcal, it), style = metricStyle, maxLines = 1, softWrap = false) }
        }
    }
}
