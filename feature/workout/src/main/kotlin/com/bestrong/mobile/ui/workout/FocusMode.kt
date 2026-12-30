package com.bestrong.mobile.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.core.stats.OneRepMax
import com.bestrong.core.util.formatDuration
import com.bestrong.mobile.feature.workout.R as WR
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.sweepHighlight
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.isAurora
import com.bestrong.mobile.ui.theme.kickerCase
import com.bestrong.mobile.ui.theme.statusColors

/**
 * Modo gimnasio («Enfoque», rediseño Aurora): una sola serie a pantalla completa. Arriba «EJERCICIO 2 DE 5 · SERIE 3
 * DE 4», el ejercicio y sus pistas (la vez anterior, el récord, tempo, nota fija); en el centro una tarjeta con el peso
 * y las reps enormes, − y + a los lados; debajo las series del ejercicio y abajo el botón «Hecha», al alcance del
 * pulgar. Deslizar a los lados cambia de serie; «Todas las series» abre la lista completa.
 */
@Composable
internal fun FocusSetView(
    w: Workout,
    vm: ActiveWorkoutViewModel,
    inputs: GymInputs,
    onFinish: () -> Unit,
    onShowList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // La serie elegida a mano (tocando un chip o deslizando); si no, la que toca
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val flat = w.exercises.flatMapIndexed { i, we -> we.sets.map { i to it.id } }
    val target: Pair<Int, WorkoutSet>? = picked?.let { id ->
        w.exercises.withIndex().firstNotNullOfOrNull { (i, we) -> we.sets.firstOrNull { it.id == id }?.let { i to it } }
    } ?: WorkoutEditor.upcomingSet(w)

    if (target == null) {
        AllDone(onFinish, onShowList, modifier)
        return
    }
    val (exIndex, set) = target
    val we = w.exercises[exIndex]
    val flatIndex = flat.indexOfFirst { it.second == set.id }
    val factor = pairFactor(we.exercise, inputs.dumbbellTotal)

    Column(modifier) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .swipeBetweenSets(flat, flatIndex) { picked = it }
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SetHeader(w, exIndex, set, inputs, vm)
            SetValues(we, set, vm, factor)
            SetChips(we.sets, set.id, we.exercise, factor) { picked = it }
        }
        DoneFooter(we, set, vm, factor, onShowList) { picked = null }
    }
}

/** Deslizar a los lados pasa a la serie anterior o siguiente del entreno. */
private fun Modifier.swipeBetweenSets(flat: List<Pair<Int, String>>, index: Int, onPick: (String) -> Unit): Modifier =
    pointerInput(index, flat.size) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragEnd = {
                val step = when {
                    total < -SWIPE_PX -> 1
                    total > SWIPE_PX -> -1
                    else -> 0
                }
                flat.getOrNull(index + step)?.takeIf { step != 0 }?.let { onPick(it.second) }
                total = 0f
            },
            onDragCancel = { total = 0f },
        ) { _, dx -> total += dx }
    }

/** Factor del peso: con «suma de las dos mancuernas» se enseña el par. */
private fun pairFactor(exercise: Exercise, dumbbellTotal: Boolean): Int = if (dumbbellTotal && exercise.equipment == Equipment.DUMBBELL) 2 else 1

/** «EJERCICIO 2 DE 5 · SERIE 3 DE 4», el ejercicio en grande (con su imagen) y sus pistas como píldoras. */
@Composable
private fun SetHeader(w: Workout, exIndex: Int, set: WorkoutSet, inputs: GymInputs, vm: ActiveWorkoutViewModel) {
    val we = w.exercises[exIndex]
    val setIndex = we.sets.indexOfFirst { it.id == set.id }
    val aurora = isAurora
    // Los demás estilos llevan la imagen grande arriba; Aurora, una miniatura junto al nombre (más sitio a los números)
    if (!aurora) {
        com.bestrong.mobile.ui.components.ExerciseImage(
            we.exercise,
            Modifier.padding(top = 8.dp).fillMaxWidth().height(FOCUS_IMAGE_HEIGHT).clip(MaterialTheme.shapes.large),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.rd_focus_position, exIndex + 1, w.exercises.size, setIndex + 1, we.sets.size).kickerCase(),
                    style = KickerStyle,
                    color = woKickerColor(),
                )
                Text(
                    we.exercise.displayName(),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            }
            if (aurora) com.bestrong.mobile.ui.components.ExerciseThumb(we.exercise, THUMB_SIZE, Modifier.padding(start = 12.dp))
        }
        SetHints(we, set, inputs, vm)
    }
}

/** Píldoras bajo el nombre: la serie de la vez anterior (tocarla la copia), el récord a batir, tempo y nota fija. */
@Composable
private fun SetHints(we: WorkoutExercise, set: WorkoutSet, inputs: GymInputs, vm: ActiveWorkoutViewModel) {
    val factor = pairFactor(we.exercise, inputs.dumbbellTotal)
    val counted = we.exercise.tracking == TrackingType.WEIGHT_REPS || we.exercise.tracking == TrackingType.REPS_ONLY
    val prev = if (counted) WorkoutEditor.previousMatch(we.sets, we.sets.indexOfFirst { it.id == set.id }, inputs.previous(we.exercise.id)) else null
    val best = inputs.bestOneRepMax(we.exercise.id)?.takeIf { we.exercise.tracking == TrackingType.WEIGHT_REPS }
    val tempo = we.tempo?.takeIf { it.isNotBlank() }
    val note = inputs.pinnedNote(we.exercise.id)?.takeIf { it.isNotBlank() }
    if (listOf(prev, best, tempo, note).all { it == null }) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        prev?.let { p -> PreviousPill(p, set, we, factor) { vm.updateSet(we.id, set.id, weightKg = p.weightKg, reps = p.reps) } }
        best?.let { RecordPill(set, it) }
        tempo?.let { WoPill("Tempo $it") }
        note?.let { WoPill(it, icon = Icons.Default.PushPin) }
    }
}

/** «Anterior · 80 kg × 5 · ▲ +2,5»: tocarla copia esa serie en la de ahora. */
@Composable
private fun PreviousPill(prev: WorkoutSet, set: WorkoutSet, we: WorkoutExercise, factor: Int, onCopy: () -> Unit) {
    val unit = LocalWeightUnit.current
    val delta = (set.weightKg - prev.weightKg) * factor
    val deltaText = when {
        we.exercise.tracking != TrackingType.WEIGHT_REPS || kotlin.math.abs(delta) < 1e-6 -> ""
        delta > 0 -> " · ▲ +" + unit.format(delta)
        else -> " · ▼ −" + unit.format(-delta)
    }
    WoPill(
        stringResource(R.string.rd_focus_previous) + " · " + describeSet(prev, we.exercise, unit, factor) + deltaText,
        Modifier.clip(CircleShape).clickable(onClickLabel = stringResource(R.string.rd_focus_copy_previous), onClick = onCopy),
    )
}

/** Ámbar: «¡Récord si haces N reps!» si con N reps se bate el 1RM estimado; relleno («★ récord») si ya se alcanza. */
@Composable
private fun RecordPill(set: WorkoutSet, bestOneRepMax: Double) {
    val reps = OneRepMax.repsToBeat(bestOneRepMax, set.weightKg) ?: return
    val hit = set.reps >= reps
    val record = enfoque.record
    // Al llegar al récord, un destello ámbar cruza la píldora una sola vez
    val sweep = com.bestrong.mobile.ui.components.rememberSweepOnce(hit, key = set.id)
    WoPill(
        if (hit) stringResource(R.string.enf_wo_record_hit) else pluralStringResource(R.plurals.rd_pr_if_reps, reps, reps),
        Modifier.clip(CircleShape).sweepHighlight(sweep, Color.White.copy(alpha = SWEEP_ALPHA)),
        container = if (hit) record else record.copy(alpha = RECORD_TINT),
        content = if (hit) enfoque.onRecord else record,
        bold = true,
    )
}

/** Peso y reps enormes con − y +, en una tarjeta. */
@Composable
private fun SetValues(we: WorkoutExercise, set: WorkoutSet, vm: ActiveWorkoutViewModel, factor: Int) {
    val unit = LocalWeightUnit.current
    // Tocar el número abre el teclado numérico para escribirlo de golpe (los ± siguen para ajustes pequeños)
    var typing by remember(set.id) { mutableStateOf<TypedField?>(null) }
    typing?.let { field ->
        val weight = field == TypedField.WEIGHT
        ValueInputDialog(
            label = if (weight) unit.label else stringResource(R.string.rd_reps),
            initial = if (weight) unit.format(set.weightKg * factor) else "${set.reps}",
            decimal = weight,
            onSave = { text ->
                if (weight) {
                    unit.parseToKg(text)?.let { kg -> vm.updateSet(we.id, set.id, weightKg = (kg / factor).coerceAtLeast(0.0)) }
                } else {
                    text.trim().toIntOrNull()?.let { r -> vm.updateSet(we.id, set.id, reps = r.coerceAtLeast(0)) }
                }
                typing = null
            },
            onDismiss = { typing = null },
        )
    }
    when (we.exercise.tracking) {
        TrackingType.WEIGHT_REPS, TrackingType.REPS_ONLY -> WoCard(padding = 8.dp, spacing = 0.dp) {
            if (we.exercise.tracking == TrackingType.WEIGHT_REPS) {
                BigValue(unit.format(set.weightKg * factor), unit.label, { vm.stepWeight(we.id, set.id, -1) }, { vm.stepWeight(we.id, set.id, 1) }) { typing = TypedField.WEIGHT }
                GymDivider()
            }
            BigValue("${set.reps}", stringResource(R.string.rd_reps), { vm.stepReps(we.id, set.id, -1) }, { vm.stepReps(we.id, set.id, 1) }) { typing = TypedField.REPS }
        }
        else -> Text(stringResource(R.string.rd_focus_use_list), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp))
    }
}

@Composable
private fun GymDivider() {
    Box(Modifier.padding(horizontal = 14.dp).fillMaxWidth().heightIn(min = 1.dp, max = 1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/** Número enorme en el centro con − y + a los lados. */
@Composable
private fun BigValue(value: String, label: String, onMinus: () -> Unit, onPlus: () -> Unit, onType: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        StepButton(Icons.Default.Remove, stringResource(R.string.rd_focus_less, label), onMinus)
        val typeLabel = stringResource(R.string.focus_type_value, label)
        Column(
            Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClickLabel = typeLabel, onClick = onType),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(
                value,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = LocalContentColor.current,
                    textAlign = TextAlign.Center,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 36.sp, maxFontSize = 72.sp),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "$value $label" },
            )
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StepButton(Icons.Default.Add, stringResource(R.string.rd_focus_more, label), onPlus)
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    val shape = if (isAurora) RoundedCornerShape(20.dp) else CircleShape
    Box(
        Modifier.size(56.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(26.dp)) }
}

/** El botón enorme «Hecha» y, debajo, el descanso que viene y el acceso a todas las series. */
@Composable
private fun DoneFooter(we: WorkoutExercise, set: WorkoutSet, vm: ActiveWorkoutViewModel, factor: Int, onShowList: () -> Unit, onDone: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val doneLabel = stringResource(if (set.completed) R.string.enf_wo_undo else R.string.enf_wo_done)
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val bg = if (set.completed) MaterialTheme.colorScheme.surfaceContainerHighest else enfoque.action
        val fg = if (set.completed) MaterialTheme.colorScheme.onSurface else enfoque.onAction
        val shape = RoundedCornerShape(22.dp)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .then(if (!set.completed && isAurora) Modifier.shadow(DONE_GLOW, shape, ambientColor = bg, spotColor = bg) else Modifier)
                .clip(shape).background(bg)
                .clickable(role = Role.Button, onClickLabel = doneLabel) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val wasDone = set.completed
                    vm.toggleSet(we.id, set.id)
                    // Hecha: se pasa sola a la siguiente que toca
                    if (!wasDone) onDone()
                }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!set.completed) Icon(Icons.Default.Check, null, tint = fg, modifier = Modifier.size(26.dp))
            Text(doneLabel, color = fg, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            // Lo que se va a apuntar, para confirmarlo de un vistazo antes del toque
            if (!set.completed && we.exercise.tracking == TrackingType.WEIGHT_REPS) {
                Text(
                    "· ${LocalWeightUnit.current.format(set.weightKg * factor, withUnit = true)} × ${set.reps}",
                    color = fg.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FigureFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (we.restSeconds > 0) stringResource(WR.string.aur_wo_rest_after, formatDuration(we.restSeconds.toLong())) else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            TextButton(onClick = onShowList) {
                Text("↔ " + stringResource(R.string.enf_wo_all_sets).kickerCase(), style = KickerStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Las series del ejercicio: hechas en verde, la elegida con borde violeta («Ahora»); tocar una la abre. */
@Composable
private fun SetChips(sets: List<WorkoutSet>, selectedId: String, exercise: Exercise, factor: Int, onPick: (String) -> Unit) {
    val unit = LocalWeightUnit.current
    // Hasta cinco series caben a lo ancho en columnas iguales; con más, se desliza
    val fits = sets.size <= MAX_EVEN_CHIPS
    Row(
        Modifier.fillMaxWidth().then(if (fits) Modifier else Modifier.horizontalScroll(rememberScrollState())),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        sets.forEachIndexed { i, s ->
            val text = when (exercise.tracking) {
                TrackingType.WEIGHT_REPS -> "${unit.format(s.weightKg * factor)}×${s.reps}"
                TrackingType.REPS_ONLY -> "${s.reps}"
                else -> "${i + 1}"
            }
            SetChip(i + 1, text, s.completed, s.id == selectedId, if (fits) Modifier.weight(1f) else Modifier.width(CHIP_WIDTH)) { onPick(s.id) }
        }
    }
}

@Composable
private fun SetChip(number: Int, value: String, done: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val reduced = com.bestrong.mobile.ui.components.rememberReducedMotion()
    // Al hacerla, el chip se rellena de verde con un pequeño rebote
    val bg = rememberChipFill(done, selected, reduced)
    val pop = rememberDonePop(done, reduced)
    val numberColor = when {
        done -> enfoque.done
        selected -> woKickerColor()
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier.graphicsLayer {
            scaleX = pop
            scaleY = pop
        }.clip(shape).background(bg)
            .then(if (selected) Modifier.border(1.5.dp, enfoque.action, shape) else Modifier)
            .clickable(role = Role.Tab, onClickLabel = stringResource(R.string.rd_focus_open_set, number), onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text((if (done) "✓ " else "") + number, style = MaterialTheme.typography.labelSmall, color = numberColor, fontFamily = FigureFont)
        Text(
            if (selected && !done) stringResource(WR.string.aur_wo_now) else value,
            fontFamily = FigureFont,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = when {
                done -> enfoque.done
                selected -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Fondo del chip: verde si está hecha (se rellena en un momento), transparente la elegida y apagado el resto. */
@Composable
private fun rememberChipFill(done: Boolean, selected: Boolean, reduced: Boolean): Color {
    val target = when {
        done -> MaterialTheme.colorScheme.tertiaryContainer
        selected -> Color.Transparent
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val fill by androidx.compose.animation.animateColorAsState(target, androidx.compose.animation.core.tween(if (reduced) 0 else CHIP_FILL_MS), label = "chipBg")
    return fill
}

/** Escala del chip: un pequeño rebote al pasar a hecha (no al aparecer ya hecha ni con las animaciones quitadas). */
@Composable
private fun rememberDonePop(done: Boolean, reduced: Boolean): Float {
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    var seen by remember { mutableStateOf(done) }
    LaunchedEffect(done) {
        if (done && !seen && !reduced) {
            pop.animateTo(CHIP_POP, androidx.compose.animation.core.tween(CHIP_POP_MS))
            pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy))
        }
        seen = done
    }
    return pop.value
}

/** Todo hecho: un gran ✓ verde, «Terminar» en violeta y el acceso a la lista. */
@Composable
private fun AllDone(onFinish: () -> Unit, onShowList: () -> Unit, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.size(ALL_DONE_BADGE).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.Check, null, Modifier.size(48.dp), tint = statusColors.good) }
        Text(stringResource(R.string.rd_focus_all_done), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(stringResource(R.string.rd_focus_all_done_body), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Button(
            onClick = onFinish,
            shape = RoundedCornerShape(22.dp),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = enfoque.action, contentColor = enfoque.onAction),
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
        ) { Text(stringResource(R.string.workout_finish), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        OutlinedButton(onClick = onShowList, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.enf_wo_all_sets))
        }
    }
}

/** Hasta cuántas series se reparten a lo ancho; con más, chips de ancho fijo que se deslizan. */
private const val MAX_EVEN_CHIPS = 5
private val CHIP_WIDTH = 76.dp
private val THUMB_SIZE = 60.dp
private val ALL_DONE_BADGE = 96.dp
private val DONE_GLOW = 18.dp
private const val RECORD_TINT = 0.16f
private const val SWEEP_ALPHA = 0.55f
private const val CHIP_FILL_MS = 220
private const val CHIP_POP = 1.08f
private const val CHIP_POP_MS = 120

/** Lo que hay que arrastrar para pasar de serie. */
private const val SWIPE_PX = 120f

/** Alto de la imagen del ejercicio en el modo enfoque. */
private val FOCUS_IMAGE_HEIGHT = 140.dp

/** El número que se está escribiendo en el modo enfoque. */
private enum class TypedField { WEIGHT, REPS }

/** Escribir el peso o las reps con el teclado numérico (se abre con el foco puesto). */
@Composable
private fun ValueInputDialog(label: String, initial: String, decimal: Boolean, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(initial, androidx.compose.ui.text.TextRange(0, initial.length))) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(label) },
        text = {
            androidx.compose.material3.OutlinedTextField(
                text,
                { text = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineMedium.copy(fontFamily = FigureFont, fontWeight = FontWeight.Bold),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = if (decimal) androidx.compose.ui.text.input.KeyboardType.Decimal else androidx.compose.ui.text.input.KeyboardType.Number,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onSave(text.text) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = { androidx.compose.material3.Button(onClick = { onSave(text.text) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
