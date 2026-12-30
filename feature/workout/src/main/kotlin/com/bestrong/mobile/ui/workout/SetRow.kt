package com.bestrong.mobile.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bestrong.core.model.SetType
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.training.SetComparison
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalSetColumns
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.theme.statusColors

/** Cabecera de la tabla de series: SERIE | ANTERIOR | KG | REPS | ✓ */
@Composable
fun SetHeader(tracking: TrackingType, dumbbell: Boolean = false, dumbbellTotal: Boolean = false) {
    val unit = LocalWeightUnit.current.label.uppercase() +
        (if (dumbbell) " " + stringResource(if (dumbbellTotal) R.string.col_total else R.string.col_each) else "")
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        val style = MaterialTheme.typography.labelSmall
        com.bestrong.mobile.ui.components.AutoSizeLabel(stringResource(R.string.set_col_set), Modifier.weight(0.6f), TextAlign.Center)
        if (LocalSetColumns.current.previous) {
            Text(stringResource(R.string.set_col_previous), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.4f), textAlign = TextAlign.Center)
        }
        when (tracking) {
            TrackingType.WEIGHT_REPS -> {
                Text(unit, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Text(stringResource(R.string.set_col_reps), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            }
            TrackingType.REPS_ONLY -> {
                Text("+$unit", style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Text(stringResource(R.string.set_col_reps), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            }
            TrackingType.DURATION -> Text(stringResource(R.string.set_col_seconds), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(2f), textAlign = TextAlign.Center)
            TrackingType.DISTANCE -> {
                Text(unit, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Text(stringResource(R.string.set_col_meters), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            }
            TrackingType.CARDIO -> {
                Text(stringResource(R.string.set_col_minutes), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Text(stringResource(R.string.set_col_km), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            }
        }
        Box(Modifier.size(48.dp))
    }
}

private val RPE_VALUES = listOf(6.0, 7.0, 7.5, 8.0, 8.5, 9.0, 9.5, 10.0)

@Composable
fun SetRow(
    index: Int,
    set: WorkoutSet,
    previous: WorkoutSet?,
    tracking: TrackingType,
    /** Medida del ritmo del cardio (min/km, /500 m, km/h). */
    pace: com.bestrong.core.util.PaceStyle = com.bestrong.core.util.PaceStyle.PER_KM,
    onWeightKg: (Double) -> Unit,
    onReps: (Int) -> Unit,
    onDuration: (Int) -> Unit,
    onToggle: () -> Unit,
    unilateral: Boolean = false,
    onRepsRight: (Int) -> Unit = {},
    onDistance: (Double) -> Unit = {},
    /** Cardio: arranca el cronómetro (se para al marcar la serie). */
    onStartTimer: () -> Unit = {},
    onNote: (String) -> Unit = {},
    onAssisted: (Boolean) -> Unit = {},
    /** Series pendientes posteriores del mismo tipo a las que se puede copiar esta (0 = no se ofrece). */
    followingCount: Int = 0,
    onCopyFollowing: () -> Unit = {},
    onDuplicate: () -> Unit = {},
    onStepWeight: (Int) -> Unit = {},
    onStepReps: (Int) -> Unit = {},
    /** 2 = se muestra y escribe el total de las dos mancuernas (se guarda por mancuerna). */
    weightFactor: Int = 1,
    /** Salto de peso de los botones ± (el propio del ejercicio); null = el de la unidad. */
    stepKg: Double? = null,
    /** Serie hecha que supera tu mejor marca (1RM estimado o peso máximo). */
    isRecord: Boolean = false,
    onType: (SetType) -> Unit,
    onRpe: (Double?) -> Unit,
    onDelete: () -> Unit,
) {
    val unit = LocalWeightUnit.current
    var timing by rememberSaveable(set.id) { mutableStateOf(false) }
    if (timing) {
        TimedSetDialog(
            seconds = set.durationSec,
            onDone = { held ->
                timing = false
                // Parada antes de tiempo: se guarda lo aguantado (no el objetivo); sin empezar, no cuenta
                if (held > 0 && !set.completed) {
                    if (held < set.durationSec) onDuration(held)
                    onToggle()
                }
            },
            onDismiss = { timing = false },
        )
    }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    // Marcar la serie: un toque físico de confirmación (manos sudadas, sin mirar) y fuera el teclado, que si no
    // tapa la barra del descanso que acaba de empezar
    val toggle = {
        focus.clearFocus()
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        onToggle()
    }
    val tips = com.bestrong.mobile.ui.help.LocalTips.current
    val dismissState = rememberSwipeToDismissBoxState(confirmValueChange = {
        // Deslizar a la izquierda borra; a la derecha completa (o desmarca) la serie. Quien ya desliza no necesita el
        // consejo de deslizar: se quita para siempre
        when (it) {
            SwipeToDismissBoxValue.EndToStart -> onDelete()
            SwipeToDismissBoxValue.StartToEnd -> toggle()
            else -> Unit
        }
        if (it != SwipeToDismissBoxValue.Settled && SWIPE_TIP_ID !in tips.dismissed) tips.onDismiss(SWIPE_TIP_ID)
        false
    })
    // Campo con el foco: muestra la barra de ajuste rápido (±) debajo de la fila
    var focusedField by remember { mutableStateOf<StepField?>(null) }
    // Un contador por campo: el ± de uno no deja pendiente la sincronización del otro
    var weightSync by remember { mutableIntStateOf(0) }
    var repsSync by remember { mutableIntStateOf(0) }
    val aurora = com.bestrong.mobile.ui.theme.isAurora
    // La serie que toca ahora: en Aurora, borde violeta y campos en recuadro
    val highlighted = LocalSetHighlighted.current
    val rowShape = RoundedCornerShape(14.dp)
    // Aurora: solo la serie que toca lleva los campos en recuadro (las demás, el número limpio hasta tocarlo)
    val boxed = !aurora || (highlighted && !set.completed)
    androidx.compose.runtime.CompositionLocalProvider(LocalFieldBoxed provides boxed) {
        Column {
            SwipeToDismissBox(
                state = dismissState,
                // Aurora: cada serie es una fila redondeada dentro de la tarjeta (la que toca, con borde violeta)
                modifier = if (aurora) {
                    Modifier.padding(horizontal = 8.dp, vertical = 2.dp).clip(rowShape)
                        .then(if (highlighted && !set.completed) Modifier.border(1.5.dp, com.bestrong.mobile.ui.theme.enfoque.action, rowShape) else Modifier)
                } else {
                    Modifier
                },
                backgroundContent = {
                    if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                        // En una serie hecha, deslizar la desmarca: se ve «deshacer», no otra vez el ✓
                        val undo = set.completed
                        Box(
                            Modifier.fillMaxSize().background(if (undo) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.tertiaryContainer).padding(start = 16.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Icon(
                                if (undo) Icons.AutoMirrored.Filled.Undo else Icons.Default.Check,
                                null,
                                tint = if (undo) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    } else {
                        Box(
                            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(end = 16.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) { Icon(Icons.Default.Delete, stringResource(R.string.set_delete), tint = MaterialTheme.colorScheme.onErrorContainer) }
                    }
                },
            ) {
                // Al marcar, el fondo se rellena suave (es la acción más repetida de la app)
                val pendingBg = when {
                    !aurora -> com.bestrong.mobile.ui.theme.LocalScreenColor.current
                    highlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = HIGHLIGHT_ALPHA).compositeOver(MaterialTheme.colorScheme.surfaceContainer)
                    else -> MaterialTheme.colorScheme.surfaceContainer
                }
                val bg by androidx.compose.animation.animateColorAsState(
                    if (set.completed) MaterialTheme.colorScheme.tertiaryContainer else pendingBg,
                    label = "setBg",
                )
                val label = if (set.type == SetType.NORMAL) "${index + 1}" else set.type.short
                Row(
                    Modifier.fillMaxWidth().background(bg).padding(horizontal = 4.dp, vertical = 2.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    var menu by remember { mutableStateOf(false) }
                    var editingNote by rememberSaveable(set.id) { mutableStateOf(false) }
                    if (editingNote) {
                        var text by rememberSaveable(set.id) { mutableStateOf(set.note) }
                        AlertDialog(
                            onDismissRequest = { editingNote = false },
                            title = { Text(stringResource(R.string.set_note)) },
                            text = { OutlinedTextField(text, { text = it }, placeholder = { Text(stringResource(R.string.set_note_hint)) }, minLines = 2) },
                            confirmButton = { TextButton(onClick = { onNote(text.trim()); editingNote = false }) { Text(stringResource(R.string.action_save)) } },
                            dismissButton = { TextButton(onClick = { editingNote = false }) { Text(stringResource(R.string.action_cancel)) } },
                        )
                    }
                    val typeDescription = stringResource(R.string.set_type_and_rpe, label) + if (isRecord) ", " + stringResource(R.string.set_new_record) else ""
                    val stateText = stringResource(if (set.completed) R.string.set_done else R.string.set_pending)
                    val labelColor = when {
                        // Aurora: el número de la serie hecha, en verde
                        aurora && set.completed && set.type == SetType.NORMAL -> com.bestrong.mobile.ui.theme.enfoque.done
                        set.type == SetType.WARMUP -> MaterialTheme.colorScheme.tertiary
                        set.type == SetType.DROP -> MaterialTheme.colorScheme.secondary
                        set.type == SetType.FAILURE -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Box(Modifier.weight(0.6f)) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable { menu = true }.padding(vertical = 6.dp)
                                .semantics { contentDescription = typeDescription },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(label + (if (set.note.isNotBlank()) " ✎" else "") + (if (set.assisted) " ⚑" else ""), fontWeight = FontWeight.Bold, color = labelColor, textAlign = TextAlign.Center)
                            // Récord en vivo, al momento de marcar la serie
                            if (isRecord) Icon(Icons.Default.EmojiEvents, stringResource(R.string.set_new_record), Modifier.size(14.dp), tint = com.bestrong.mobile.ui.theme.enfoque.record)
                            set.rpe?.let { Text("@${com.bestrong.core.util.formatRpe(it)}", style = MaterialTheme.typography.labelSmall) }
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            // Lo más usado arriba: la lista de tipos y RPE es larga
                            if (followingCount > 0) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.set_copy_following, followingCount)) }, onClick = { onCopyFollowing(); menu = false })
                            }
                            DropdownMenuItem(text = { Text(stringResource(R.string.set_duplicate)) }, onClick = { onDuplicate(); menu = false })
                            HorizontalDivider()
                            listOf(
                                SetType.NORMAL to stringResource(R.string.set_type_normal),
                                SetType.WARMUP to stringResource(R.string.set_type_warmup),
                                SetType.DROP to stringResource(R.string.set_type_drop),
                                SetType.FAILURE to stringResource(R.string.set_type_failure),
                                SetType.CLUSTER to stringResource(R.string.set_type_cluster),
                                SetType.PARTIAL to stringResource(R.string.set_type_partial),
                                SetType.NEGATIVE to stringResource(R.string.set_type_negative),
                            )
                                .forEach { (t, l) -> DropdownMenuItem(text = { Text(if (t == set.type) "✓ $l" else l) }, onClick = { onType(t); menu = false }) }
                            HorizontalDivider()
                            Text(stringResource(R.string.rpe), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                            RPE_VALUES.forEach { v ->
                                val t = com.bestrong.core.util.formatRpe(v)
                                DropdownMenuItem(text = { Text((if (set.rpe == v) "✓ " else "") + stringResource(R.string.rpe_value, t)) }, onClick = { onRpe(v); menu = false })
                            }
                            if (set.rpe != null) DropdownMenuItem(text = { Text(stringResource(R.string.rpe_remove)) }, onClick = { onRpe(null); menu = false })
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text((if (set.assisted) "✓ " else "") + stringResource(R.string.set_assisted)) },
                                onClick = { onAssisted(!set.assisted); menu = false },
                            )
                            DropdownMenuItem(text = { Text(stringResource(R.string.set_note)) }, onClick = { editingNote = true; menu = false })
                            // Borrar también desde el menú: el deslizamiento no llega a TalkBack
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.set_delete), color = MaterialTheme.colorScheme.error) },
                                onClick = { onDelete(); menu = false },
                            )
                        }
                    }
                    val columns = LocalSetColumns.current
                    if (columns.previous) {
                        Column(
                            Modifier.weight(1.4f).clickable(enabled = previous != null, onClickLabel = stringResource(R.string.set_copy_previous)) {
                                // Todo lo de la última vez: también la distancia y las reps del lado derecho
                                previous?.let { p ->
                                    onWeightKg(p.weightKg)
                                    onReps(p.reps)
                                    onDuration(p.durationSec)
                                    if (p.distanceM > 0) onDistance(p.distanceM)
                                    p.repsRight?.let(onRepsRight)
                                }
                            },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                previous?.let { describeSet(it, tracking, unit, weightFactor, pace = pace) } ?: "—",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            // Comparación en vivo con la misma serie de la vez anterior (+2,5 kg · +1)
                            val hasValues = set.weightKg > 0 || set.reps > 0 || set.durationSec > 0
                            val delta = if (hasValues && columns.comparison) SetComparison.delta(set, previous)?.takeIf { !it.isZero } else null
                            if (delta != null) {
                                val beats = SetComparison.beats(set, previous) == true
                                val text = buildList {
                                    if (delta.weightKg != 0.0) add((if (delta.weightKg > 0) "+" else "−") + unit.format(kotlin.math.abs(delta.weightKg) * weightFactor, withUnit = true))
                                    if (delta.reps != 0) add((if (delta.reps > 0) "+" else "−") + kotlin.math.abs(delta.reps))
                                    if (delta.durationSec != 0) add((if (delta.durationSec > 0) "+" else "−") + kotlin.math.abs(delta.durationSec) + " s")
                                }.joinToString(" · ")
                                Text(
                                    text,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (beats) statusColors.good else MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    modifier = Modifier.semantics { contentDescription = text },
                                )
                            }
                        }
                    }
                    when (tracking) {
                        TrackingType.WEIGHT_REPS, TrackingType.REPS_ONLY -> {
                            // Peso corporal: + lastre, − asistencia (dominadas con banda o máquina asistida)
                            val signed = tracking == TrackingType.REPS_ONLY
                            NumberField(
                                (if (set.weightKg < 0) "-" else "") + (unit.format(kotlin.math.abs(set.weightKg) * weightFactor).takeIf { set.weightKg != 0.0 } ?: ""),
                                stringResource(if (signed) R.string.set_weight_signed else R.string.set_weight_in, unit.label),
                                Modifier.weight(1f),
                                decimal = true,
                                signed = signed,
                                syncKey = weightSync,
                                onFocus = { f -> focusedField = if (f) StepField.WEIGHT else focusedField.takeIf { it != StepField.WEIGHT } },
                            ) {
                                when {
                                    it.isEmpty() || it == "-" -> onWeightKg(0.0)
                                    it.startsWith("-") -> unit.parseToKg(it.drop(1))?.let { kg -> onWeightKg(-kg / weightFactor) }
                                    else -> unit.parseToKg(it)?.let { kg -> onWeightKg(kg / weightFactor) }
                                }
                            }
                            if (unilateral) {
                                // Unilateral: izquierdo | derecho
                                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    NumberField(set.reps.takeIf { it > 0 }?.toString() ?: "", stringResource(R.string.set_reps_left), Modifier.weight(1f)) {
                                        if (it.isEmpty()) onReps(0) else it.toIntOrNull()?.let(onReps)
                                    }
                                    NumberField(set.repsRight?.takeIf { it > 0 }?.toString() ?: "", stringResource(R.string.set_reps_right), Modifier.weight(1f), last = true) {
                                        onRepsRight(it.toIntOrNull() ?: 0)
                                    }
                                }
                            } else {
                                NumberField(
                                    set.reps.takeIf { it > 0 }?.toString() ?: "",
                                    stringResource(R.string.set_reps),
                                    Modifier.weight(1f),
                                    syncKey = repsSync,
                                    onFocus = { f -> focusedField = if (f) StepField.REPS else focusedField.takeIf { it != StepField.REPS } },
                                    last = true,
                                ) {
                                    if (it.isEmpty()) onReps(0) else it.toIntOrNull()?.let(onReps)
                                }
                            }
                        }
                        TrackingType.DURATION -> NumberField(set.durationSec.takeIf { it > 0 }?.toString() ?: "", stringResource(R.string.set_seconds), Modifier.weight(2f), last = true) {
                            if (it.isEmpty()) onDuration(0) else it.toIntOrNull()?.let(onDuration)
                        }
                        TrackingType.DISTANCE -> {
                            NumberField(unit.format(set.weightKg).takeIf { set.weightKg > 0 } ?: "", stringResource(R.string.set_weight_in, unit.label), Modifier.weight(1f), decimal = true) {
                                if (it.isEmpty()) onWeightKg(0.0) else unit.parseToKg(it)?.let(onWeightKg)
                            }
                            NumberField(set.distanceM.takeIf { it > 0 }?.toInt()?.toString() ?: "", stringResource(R.string.set_meters), Modifier.weight(1f), last = true) {
                                onDistance(it.toDoubleOrNull() ?: 0.0)
                            }
                        }
                        TrackingType.CARDIO -> {
                            if (set.isRunning) {
                                CardioElapsed(set.startedAtEpochMs ?: 0L, Modifier.weight(1f))
                            } else {
                                NumberField((set.durationSec / 60).takeIf { it > 0 }?.toString() ?: "", stringResource(R.string.set_minutes), Modifier.weight(1f)) {
                                    onDuration((it.toIntOrNull() ?: 0) * 60)
                                }
                            }
                            NumberField(set.distanceM.takeIf { it > 0 }?.let { "%.2f".format(it / 1000) } ?: "", stringResource(R.string.set_km), Modifier.weight(1f), decimal = true, last = true) {
                                onDistance(it.replace(',', '.').toDoubleOrNull()?.times(1000) ?: 0.0)
                            }
                        }
                    }
                    if (tracking == TrackingType.CARDIO && !set.completed && !set.isRunning) {
                        IconButton(onClick = onStartTimer) { Icon(Icons.Default.PlayArrow, stringResource(R.string.cardio_start)) }
                    }
                    // Series por tiempo: cuenta atrás que marca la serie al acabar
                    if (tracking == TrackingType.DURATION && !set.completed && set.durationSec > 0) {
                        // También avisa al empezar (se acaba el descanso que quedara: sin «ya» ni aviso de descanso largo a mitad)
                        IconButton(onClick = {
                            onStartTimer()
                            timing = true
                        }) { Icon(Icons.Default.Timer, stringResource(R.string.timed_set_start)) }
                    }
                    // Al completarla, la marca da un pequeño salto (con «reducir animaciones» del sistema no se nota)
                    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
                    var seen by remember { mutableStateOf(set.completed) }
                    val reducedMotion = com.bestrong.mobile.ui.components.rememberReducedMotion()
                    LaunchedEffect(set.completed) {
                        if (set.completed && !seen && !reducedMotion) {
                            pop.animateTo(POP_SCALE, androidx.compose.animation.core.tween(POP_MS))
                            pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f))
                        }
                        seen = set.completed
                    }
                    FilledIconToggleButton(
                        checked = set.completed,
                        onCheckedChange = { toggle() },
                        // Aurora: recuadro verde con ✓ al hacerla; pendiente, recuadro apagado (violeta si es la que toca)
                        shape = if (aurora) RoundedCornerShape(12.dp) else androidx.compose.material3.IconButtonDefaults.filledShape,
                        colors = if (aurora) {
                            // El verde se rellena en un momento (a la vez que el salto), no de golpe
                            val pending = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
                            val fill by androidx.compose.animation.animateColorAsState(
                                if (set.completed) com.bestrong.mobile.ui.theme.enfoque.done else pending,
                                androidx.compose.animation.core.tween(if (reducedMotion) 0 else CHECK_FILL_MS),
                                label = "checkFill",
                            )
                            androidx.compose.material3.IconButtonDefaults.filledIconToggleButtonColors(
                                containerColor = fill,
                                contentColor = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                checkedContainerColor = fill,
                                checkedContentColor = MaterialTheme.colorScheme.onTertiary,
                            )
                        } else {
                            androidx.compose.material3.IconButtonDefaults.filledIconToggleButtonColors()
                        },
                        modifier = Modifier.semantics { stateDescription = stateText }.graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        },
                    ) {
                        Icon(Icons.Default.Check, stringResource(R.string.set_complete, label))
                    }
                }
            }
            // Lo que apuntaste en esta serie la última vez, mientras está pendiente
            previous?.note?.takeIf { it.isNotBlank() && !set.completed }?.let { note ->
                Text(
                    stringResource(R.string.previous_set_note, note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(start = 48.dp, bottom = 2.dp),
                )
            }
            focusedField?.let { field ->
                StepBar(
                    field = field,
                    stepLabel = if (field == StepField.WEIGHT) unit.formatStep((stepKg ?: unit.stepKg()) * weightFactor) else "1",
                    onStep = { sign ->
                        if (field == StepField.WEIGHT) {
                            onStepWeight(sign)
                            weightSync++
                        } else {
                            onStepReps(sign)
                            repsSync++
                        }
                    },
                )
            }
        }
    }
}

/** Si los campos de la fila llevan su recuadro de fondo (en Aurora, solo los de la serie que toca). */
private val LocalFieldBoxed = androidx.compose.runtime.compositionLocalOf { true }

/** Fondo violeta suave de la serie que toca (Aurora), sobre la tarjeta. */
private const val HIGHLIGHT_ALPHA = 0.55f

private enum class StepField { WEIGHT, REPS }

/** Teclado de ajuste rápido: ±2,5 kg (o el incremento de la unidad) y ±1 rep sin abrir el teclado. */
@Composable
private fun StepBar(field: StepField, stepLabel: String, onStep: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(if (field == StepField.WEIGHT) R.string.step_weight else R.string.step_reps),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.weight(1f),
        )
        val minus = stringResource(R.string.step_decrease, stepLabel)
        val plus = stringResource(R.string.step_increase, stepLabel)
        // Un toque físico por paso: se pulsan seguidos sin mirar
        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
        fun step(d: Int) {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
            onStep(d)
        }
        FilledTonalButton(onClick = { step(-1) }, modifier = Modifier.semantics { contentDescription = minus }) { Text("−$stepLabel") }
        FilledTonalButton(onClick = { step(1) }, modifier = Modifier.semantics { contentDescription = plus }) { Text("+$stepLabel") }
    }
}

/**
 * Campo numérico compacto. Mantiene su propio texto para no perder el cursor mientras
 * el valor viaja a la base de datos y vuelve.
 */
@Composable
private fun NumberField(
    value: String,
    description: String,
    modifier: Modifier,
    decimal: Boolean = false,
    signed: Boolean = false,
    syncKey: Int = 0,
    onFocus: (Boolean) -> Unit = {},
    /** Último campo de la fila: «Hecho» cierra el teclado (si no, «Siguiente» lo dejaba tapando la pantalla). */
    last: Boolean = false,
    onChange: (String) -> Unit,
) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val aurora = com.bestrong.mobile.ui.theme.isAurora
    val boxed = LocalFieldBoxed.current
    var text by remember { mutableStateOf(value) }
    var focused by remember { mutableStateOf(false) }
    // Tras pulsar ± el valor llega de vuelta aunque el campo tenga el foco
    val initialSync = remember { syncKey }
    var pending by remember { mutableStateOf(false) }
    LaunchedEffect(syncKey) { if (syncKey != initialSync) pending = true }
    LaunchedEffect(value) {
        if (!focused || pending) {
            text = value
            pending = false
        }
    }
    BasicTextField(
        value = text,
        onValueChange = { new ->
            val filtered = new.filterIndexed { i, c -> c.isDigit() || (decimal && (c == '.' || c == ',')) || (signed && c == '-' && i == 0) }.take(6)
            text = filtered
            // "82," aún no es un número completo: se guarda al escribir el decimal
            if (!filtered.endsWith(',') && !filtered.endsWith('.')) onChange(filtered)
        },
        singleLine = true,
        textStyle = TextStyle(
            textAlign = TextAlign.Center,
            fontWeight = if (aurora) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = if (aurora) MaterialTheme.typography.titleMedium.fontSize else MaterialTheme.typography.bodyLarge.fontSize,
            fontFamily = if (aurora) com.bestrong.mobile.ui.theme.FigureFont else null,
            color = MaterialTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(if (aurora) 12.dp else 8.dp))
            // Con el foco siempre en recuadro: se ve qué número se está escribiendo
            .background(if (boxed || focused) MaterialTheme.colorScheme.surfaceContainerHighest else androidx.compose.ui.graphics.Color.Transparent)
            .padding(vertical = 10.dp)
            .onFocusChanged {
                if (focused != it.isFocused) onFocus(it.isFocused)
                // Al salir del campo se ve lo guardado («82,» → «82», «-» → «0»)
                if (focused && !it.isFocused) text = value
                focused = it.isFocused
            }
            .semantics { contentDescription = description },
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center) {
                // Mismo estilo que el número escrito (si no, el campo vacío sale más alto) y un gris legible
                if (text.isEmpty()) {
                    Text(
                        "0",
                        style = TextStyle(
                            fontSize = if (aurora) MaterialTheme.typography.titleMedium.fontSize else MaterialTheme.typography.bodyLarge.fontSize,
                            fontFamily = if (aurora) com.bestrong.mobile.ui.theme.FigureFont else null,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                inner()
            }
        },
    )
}

/** Si la fila es la serie que toca ahora (Aurora la marca con borde violeta y campos en recuadro). */
val LocalSetHighlighted = androidx.compose.runtime.compositionLocalOf { false }

/** Cuándo se pausó el entreno que se está viendo (null si no está en pausa). */
val LocalPausedAt = androidx.compose.runtime.compositionLocalOf<Long?> { null }

/** Tiempo del cronómetro de cardio en marcha, actualizado cada segundo (parado mientras el entreno está en pausa). */
@Composable
private fun CardioElapsed(startedAtEpochMs: Long, modifier: Modifier) {
    val pausedAt = LocalPausedAt.current
    val elapsed by produceState(0L, startedAtEpochMs, pausedAt) {
        while (true) {
            value = (((pausedAt ?: System.currentTimeMillis()) - startedAtEpochMs) / 1000).coerceAtLeast(0)
            kotlinx.coroutines.delay(1000)
        }
    }
    val text = com.bestrong.core.util.formatDuration(elapsed)
    Text(
        text,
        modifier = modifier.semantics { contentDescription = text },
        textAlign = TextAlign.Center,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleMedium,
    )
}

/** El salto de la marca al completar una serie: cuánto crece y cuánto tarda en crecer. */
private const val POP_SCALE = 1.25f
private const val POP_MS = 110
private const val CHECK_FILL_MS = 220

/** El consejo de deslizar las series (se quita solo en cuanto se usa el gesto o tras unas series). */
internal const val SWIPE_TIP_ID = "swipe_sets"
