package com.bestrong.wear.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TextButton
import androidx.wear.compose.material3.TextButtonDefaults
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.core.sync.SharedSettings
import com.bestrong.core.training.PlateCalculator
import com.bestrong.core.util.formatDuration
import com.bestrong.core.util.formatWeight
import com.bestrong.wear.R
import com.bestrong.wear.session.WorkoutSession
import kotlin.math.sqrt

/** Descanso a pantalla completa con anillo de progreso por el borde de la esfera. */
@Composable
fun RestScreen(session: WorkoutSession) {
    val rest by session.rest.collectAsStateWithLifecycle()
    val metrics by session.metrics.collectAsStateWithLifecycle()
    val workout by session.workout.collectAsStateWithLifecycle()
    val recovered by session.recovered.collectAsStateWithLifecycle()
    val record by session.record.collectAsStateWithLifecycle()

    val settings by session.settings.collectAsStateWithLifecycle()
    val unit = LocalWeightUnit.current
    val r = rest ?: return
    // Redondeado hacia arriba: 1:00 al empezar y 0:01 el último segundo (no 0:00 antes de acabar)
    // Una vez por segundo, justo cuando cambia el número (antes se redibujaba entera 5 veces por segundo)
    val remaining = rememberSecondsLeft(r.endsAtEpochMs)
    val progress = (remaining.toFloat() / r.totalSeconds).coerceIn(0f, 1f)
    val next = workout?.let { w -> WorkoutEditor.upcomingSet(w)?.let { (i, s) -> w.exercises[i] to s } }

    val view = androidx.compose.ui.platform.LocalView.current
    val focus = remember { FocusRequester() }
    val rotary = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    ScreenScaffold(timeText = {}) {
        Box(
            Modifier.fillMaxSize()
                .restInput(session, view, rotary)
                .focusRequester(focus)
                .focusable(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxSize().padding(RING_EDGE),
                // Aurora: anillo violeta sobre una pista apagada; los últimos 10 s, en blanco (a punto de volver a la barra)
                colors = ProgressIndicatorDefaults.colors(
                    indicatorColor = if (remaining <= WARN_SECONDS) MaterialTheme.colorScheme.onSurface else Brand,
                    trackColor = TrackColor,
                ),
                strokeWidth = ringWidth,
            )
            val transition = workout?.takeIf { settings.nextExerciseCard }?.let(::nextExerciseTransition)
            if (transition != null) {
                NextExerciseContent(transition.first, transition.second, remaining, settings, session)
                return@Box
            }
            InsideRing(session, stringResource(R.string.a11y_skip_rest), "⏭") {
                // Sin sitio de sobra, el anillo y la cuenta atrás ya dicen que es el descanso
                RoomyKicker(R.string.rest)
                RestCountdown(remaining)
                val zone = session.heartRateZone(metrics.heartRate)
                HeartRate("${metrics.heartRate ?: "--"}" + if (zone > 0) " · " + stringResource(R.string.hr_zone, zone) else "")
                // Un solo aviso (el récord manda, y va antes que lo que sigue)
                if (record) Text(stringResource(R.string.new_record_live), color = Record, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                next?.let { (we, s) -> NextLine(we, s, settings) }
                // Si no hay otro aviso: la serie recién hecha frente a la de la última vez («▲ Última vez: 80×7»)
                when {
                    record -> Unit
                    recovered -> Text(stringResource(R.string.recovered), color = Done, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                    else -> LastSetLine(session, workout, unit)
                }
            }
        }
    }
}

/**
 * Contenido dentro del anillo de la cuenta atrás, con −15 s, seguir ([symbol]) y +15 s fijos abajo, a la altura en la que
 * los tres caben enteros en la esfera. Lo que no cabe (letra grande, esfera pequeña) se ve deslizando y no pasa por
 * encima del anillo ni de los botones.
 */
@Composable
private fun InsideRing(session: WorkoutSession, action: String, symbol: String, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(RING_EDGE + ringWidth + 1.dp).clip(CircleShape)) {
        val radius = minOf(maxWidth, maxHeight).value / 2
        val halfRow = restButton.value * 1.5f + REST_GAP.value + 2f
        val below = (radius - sqrt((radius * radius - halfRow * halfRow).coerceAtLeast(0f))).dp
        RoundScreenColumn(top = 4.dp, bottom = below + restButton + 2.dp, edgeMargin = 2.dp, spacing = if (compactScreen) 0.dp else 2.dp, content = content)
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = below), horizontalArrangement = Arrangement.spacedBy(REST_GAP)) {
            val round = Modifier.size(restButton)
            TextButton(onClick = { session.adjustRest(-15) }, colors = restSideColors(), modifier = round.describedAs(stringResource(R.string.a11y_rest_minus))) { Text("-15", fontSize = fixedSp(13f), maxLines = 1) }
            TextButton(onClick = session::stopRest, colors = TextButtonDefaults.filledTextButtonColors(), modifier = round.describedAs(action)) { Text(symbol) }
            TextButton(onClick = { session.adjustRest(15) }, colors = restSideColors(), modifier = round.describedAs(stringResource(R.string.a11y_rest_plus))) { Text("+15", fontSize = fixedSp(13f), maxLines = 1) }
        }
    }
}

/** ±15 s: píldoras oscuras de Aurora. */
@Composable
private fun restSideColors() = TextButtonDefaults.filledTonalTextButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    contentColor = MaterialTheme.colorScheme.onSurface,
)

/** Título pequeño en violeta claro («DESCANSO», «SIGUIENTE»), solo donde sobra sitio. */
@Composable
private fun RoomyKicker(text: Int) {
    if (!compactScreen) Text(stringResource(text).uppercase(), style = KickerStyle, color = KickerTint)
}

@Composable
private fun RestCountdown(remaining: Long) {
    val size = if (compactScreen) 38f else 46f
    FigureText(formatDuration(remaining), size, Modifier.height((size + 3).dp).wrapContentHeight())
}

/** Anillo fino de Aurora; aún más fino si hace falta el sitio. */
private val ringWidth: Dp
    @Composable get() = if (compactScreen) 5.dp else 7.dp

/** Los tres botones de abajo: cuanto menores, más abajo caben y más sitio queda para lo demás. */
private val restButton: Dp
    @Composable get() = if (compactScreen) 36.dp else 40.dp

private val RING_EDGE = 4.dp
private val REST_GAP = 4.dp

/** Botón rápido del Ultra (saltar el descanso) y corona o bisel (±15 s por paso, como los botones). */
private fun Modifier.restInput(session: WorkoutSession, view: android.view.View, rotary: androidx.compose.runtime.MutableFloatState): Modifier =
    onPreviewKeyEvent { e ->
        val stem = e.key.nativeKeyCode in STEM_KEYS
        if (stem && e.type == KeyEventType.KeyUp) session.onStemInRest()
        stem
    }.onRotaryScrollEvent { e ->
        rotary.floatValue += e.verticalScrollPixels
        val steps = (rotary.floatValue / ROTARY_STEP_PX).toInt()
        if (steps != 0) {
            rotary.floatValue -= steps * ROTARY_STEP_PX
            view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
            session.adjustRest(steps * REST_STEP_S)
        }
        true
    }

/**
 * «SIGUE · REMO 90 × 8» y, si va con barra, los discos por lado («20 + 10 + 5»): lo que hay que cargar.
 */
@Composable
private fun NextLine(we: WorkoutExercise, set: WorkoutSet, settings: SharedSettings) {
    val unit = LocalWeightUnit.current
    val what = we.exercise.displayName().uppercase() + " " + setText(set, we.exercise.tracking, unit, stringResource(R.string.unit_reps), settings.weightFactor(we.exercise))
    Text(
        stringResource(R.string.enf_next, what),
        style = fittedKicker,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
    )
    if (loadsBar(we.exercise, set)) {
        val load = PlateCalculator.calculate(unit.fromKg(set.weightKg), unit, unit.fromKg(settings.barKgFor(we.exercise.id)))
        if (load.perSide.isNotEmpty()) {
            Text(load.perSide.joinToString(" + ") { formatWeight(it) }, style = KickerStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, textAlign = TextAlign.Center)
        }
    }
}

private const val WARN_SECONDS = 10L
private const val ROTARY_STEP_PX = 60f
private const val REST_STEP_S = 15

/**
 * El ejercicio que viene tras el descanso si es otro (no la siguiente serie del mismo ni el compañero de superserie),
 * con su primera serie pendiente.
 */
internal fun nextExerciseTransition(w: Workout): Pair<WorkoutExercise, WorkoutSet>? {
    val next = WorkoutEditor.upcomingSet(w) ?: return null
    val lastDone = w.exercises.withIndex()
        .mapNotNull { (i, we) -> we.sets.filter { it.completed }.maxOfOrNull { it.completedAtEpochMs ?: 0L }?.let { i to it } }
        .maxByOrNull { it.second }?.first ?: return null
    if (next.first == lastDone) return null
    val from = w.exercises[lastDone]
    val to = w.exercises[next.first]
    if (from.supersetId != null && from.supersetId == to.supersetId) return null
    return to to next.second
}

/**
 * «Siguiente ejercicio» en el reloj (propuesta 09): nombre, peso, discos por lado, nota fija y la cuenta atrás de
 * preparación, con «Empezar» (salta el descanso) y ±15 s.
 */
@Composable
private fun NextExerciseContent(we: WorkoutExercise, set: WorkoutSet, remaining: Long, settings: SharedSettings, session: WorkoutSession) {
    val unit = LocalWeightUnit.current
    InsideRing(session, stringResource(R.string.next_exercise_start), "▶") {
        FigureText(formatDuration(remaining), if (compactScreen) 24f else 34f, Modifier.height(if (compactScreen) 28.dp else 38.dp).wrapContentHeight())
        RoomyKicker(R.string.next_exercise_title)
        Text(
            we.exercise.displayName(),
            style = if (compactScreen) MaterialTheme.typography.labelMedium.copy(fontSize = cappedSp(14f, 16f)) else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            setText(set, we.exercise.tracking, unit, stringResource(R.string.unit_reps), settings.weightFactor(we.exercise)),
            style = if (compactScreen) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (loadsBar(we.exercise, set)) {
            val load = PlateCalculator.calculate(unit.fromKg(set.weightKg), unit, unit.fromKg(settings.barKgFor(we.exercise.id)))
            if (load.perSide.isNotEmpty()) {
                if (!compactScreen) PlateBar(load.perSide)
                Text(
                    stringResource(R.string.next_exercise_plates, load.perSide.joinToString(" + ") { formatWeight(it) }),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                )
            }
        }
        settings.pinnedNotes[we.exercise.id]?.takeIf { it.isNotBlank() }?.let { note ->
            Text(note, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}

/** Serie con peso en barra (o multipower): se enseñan los discos por lado. */
private fun loadsBar(exercise: com.bestrong.core.model.Exercise, set: com.bestrong.core.model.WorkoutSet): Boolean {
    val barbell = exercise.equipment == com.bestrong.core.model.Equipment.BARBELL || exercise.equipment == com.bestrong.core.model.Equipment.SMITH
    return barbell && exercise.tracking == com.bestrong.core.model.TrackingType.WEIGHT_REPS && set.weightKg > 0
}

/** Dibujo de la barra cargada: los discos de un lado (más altos cuanto más pesan), reflejados en el otro. */
@Composable
private fun PlateBar(perSide: List<Double>) {
    val plate = MaterialTheme.colorScheme.onSurfaceVariant
    val bar = MaterialTheme.colorScheme.onSurface.copy(alpha = BAR_ALPHA)
    androidx.compose.foundation.Canvas(Modifier.padding(vertical = 3.dp).size(width = 112.dp, height = 18.dp)) {
        val mid = size.height / 2
        drawLine(bar, androidx.compose.ui.geometry.Offset(0f, mid), androidx.compose.ui.geometry.Offset(size.width, mid), strokeWidth = 3.dp.toPx())
        val heaviest = perSide.maxOrNull()?.takeIf { it > 0 } ?: return@Canvas
        val w = 5.dp.toPx()
        val gap = 2.dp.toPx()
        // Del collarín hacia fuera: el disco más pesado, pegado a él
        val collar = size.width * COLLAR
        perSide.take(MAX_PLATES).forEachIndexed { i, kg ->
            val h = size.height * (MIN_PLATE + (1 - MIN_PLATE) * (kg / heaviest).toFloat())
            val corner = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx())
            val plateSize = androidx.compose.ui.geometry.Size(w, h)
            val left = collar - (i + 1) * (w + gap)
            drawRoundRect(plate, androidx.compose.ui.geometry.Offset(left, mid - h / 2), plateSize, corner)
            drawRoundRect(plate, androidx.compose.ui.geometry.Offset(size.width - left - w, mid - h / 2), plateSize, corner)
        }
    }
}

private const val BAR_ALPHA = 0.35f
private const val COLLAR = 0.4f
private const val MIN_PLATE = 0.45f
private const val MAX_PLATES = 6
