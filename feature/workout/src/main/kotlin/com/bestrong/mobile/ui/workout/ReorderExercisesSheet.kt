package com.bestrong.mobile.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.displayName

/** Alto de cada fila y hueco entre filas: arrastrar una fila entera pasa un puesto. */
private val ROW_HEIGHT = 64.dp
private val ROW_GAP = 6.dp
private val SUPERSET_BAR = 4.dp
private val HANDLE_SIZE = 48.dp

/**
 * «Cambiar el orden» (propuesta 15): todos los ejercicios del entreno en filas pequeñas, del mismo alto, para
 * reordenarlos deslizando arriba o abajo (desde el asa, o manteniendo pulsada la fila). Con «Hacer ahora» un
 * ejercicio pendiente pasa delante del que toca (por si su máquina está ocupada). Nada cambia hasta «Guardar orden».
 */
/**
 * Orden local de la hoja y el arrastre en curso. Las filas miden todas lo mismo ([stepPx] con el hueco), así que la
 * fila bajo el dedo y cuándo cambia de puesto salen de una división.
 */
@Stable
private class ReorderState(initial: List<String>, private val stepPx: Float, private val gapPx: Float, private val haptic: HapticFeedback) {
    var order by mutableStateOf(initial)
    var dragging by mutableStateOf<String?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set

    fun move(from: Int, to: Int) {
        if (from == to || from !in order.indices || to !in order.indices) return
        order = order.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Qué fila hay a esa altura de la columna. */
    fun idAt(y: Float): String? {
        val index = (y / stepPx).toInt()
        return order.getOrNull(index)?.takeIf { y >= 0f && y - index * stepPx <= stepPx - gapPx }
    }

    fun start(id: String) {
        dragging = id
        offset = 0f
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    /** Al pasar media fila, el ejercicio cambia de puesto y la fila sigue bajo el dedo. */
    fun dragBy(dy: Float) {
        val id = dragging ?: return
        offset += dy
        var index = order.indexOf(id)
        while (offset > stepPx / 2 && index < order.lastIndex) {
            move(index, ++index)
            offset -= stepPx
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        while (offset < -stepPx / 2 && index > 0) {
            move(index, --index)
            offset += stepPx
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun stop() {
        dragging = null
        offset = 0f
    }
}

/** Arrastre desde el asa (a la izquierda de cada fila): empieza sin esperar, basta con deslizar. */
private suspend fun PointerInputScope.handleDrags(state: ReorderState) {
    val handleEnd = (SUPERSET_BAR + HANDLE_SIZE).toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val id = state.idAt(down.position.y)?.takeIf { down.position.x <= handleEnd } ?: return@awaitEachGesture
        var overSlop = 0f
        val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
            change.consume()
            overSlop = over
        } ?: return@awaitEachGesture
        state.start(id)
        state.dragBy(overSlop)
        verticalDrag(drag.id) { change ->
            state.dragBy(change.positionChange().y)
            change.consume()
        }
        state.stop()
    }
}

/** Arrastre manteniendo pulsada cualquier parte de la fila. */
private suspend fun PointerInputScope.longPressDrags(state: ReorderState) {
    detectDragGesturesAfterLongPress(
        onDragStart = { pos -> state.idAt(pos.y)?.let(state::start) },
        onDrag = { change, amount ->
            if (state.dragging != null) {
                change.consume()
                state.dragBy(amount.y)
            }
        },
        onDragEnd = state::stop,
        onDragCancel = state::stop,
    )
}

/**
 * «Cambiar el orden» (propuesta 15): todos los ejercicios del entreno en filas pequeñas, del mismo alto, para
 * reordenarlos deslizando arriba o abajo (desde el asa, o manteniendo pulsada la fila). Con «Hacer ahora» un
 * ejercicio pendiente pasa delante del que toca (por si su máquina está ocupada). Nada cambia hasta «Guardar orden».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReorderExercisesSheet(w: Workout, onApply: (List<String>) -> Unit, onDismiss: () -> Unit) {
    val byId = w.exercises.associateBy { it.id }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val state = remember {
        with(density) { ReorderState(w.exercises.map { it.id }, (ROW_HEIGHT + ROW_GAP).toPx(), ROW_GAP.toPx(), haptic) }
    }
    // Si el entreno cambia con la hoja abierta (desde el reloj), se quitan los que ya no están y se añaden los nuevos
    val ids = w.exercises.map { it.id }
    LaunchedEffect(ids) { state.order = state.order.filter { it in ids } + ids.filterNot { it in state.order } }
    val order = state.order
    val groups = w.exercises.mapNotNull { it.supersetId }.distinct()
    val local = w.copy(exercises = order.mapNotNull { byId[it] })
    val currentId = local.exercises.firstOrNull { we -> we.sets.isEmpty() || we.sets.any { !it.completed } }?.id
    val moveUp = stringResource(R.string.action_move_up)
    val moveDown = stringResource(R.string.action_move_down)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.propuesta15_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(stringResource(R.string.propuesta15_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Los gestos van en la columna (que no se mueve), no en cada fila: así el dedo y la fila no se desfasan
            // al cambiar de puesto. La fila que se arrastra solo se desplaza al dibujarse
            Column(
                Modifier.weight(1f, fill = false)
                    .verticalScroll(rememberScrollState(), enabled = state.dragging == null)
                    .pointerInput(state) { longPressDrags(state) }
                    .pointerInput(state) { handleDrags(state) },
                verticalArrangement = Arrangement.spacedBy(ROW_GAP),
            ) {
                order.forEach { id ->
                    val we = byId[id] ?: return@forEach
                    key(id) {
                        val index = order.indexOf(id)
                        val groupIndex = we.supersetId?.let { groups.indexOf(it) }
                        val canDoNow = WorkoutEditor.doNowTarget(local, id) != null
                        ReorderRow(
                            we = we,
                            current = id == currentId,
                            dragging = id == state.dragging,
                            offset = { if (id == state.dragging) state.offset else 0f },
                            supersetColor = groupIndex?.let { supersetColors[it % supersetColors.size] },
                            supersetLabel = groupIndex?.let { stringResource(R.string.superset_label, ('A' + it).toString()) },
                            onDoNow = if (canDoNow) ({ state.order = WorkoutEditor.doNow(local, id).exercises.map { it.id } }) else null,
                            modifier = Modifier.semantics {
                                customActions = listOfNotNull(
                                    CustomAccessibilityAction(moveUp) { state.move(index, index - 1); true }.takeIf { index > 0 },
                                    CustomAccessibilityAction(moveDown) { state.move(index, index + 1); true }.takeIf { index < order.lastIndex },
                                )
                            },
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(onClick = {
                    onApply(state.order)
                    onDismiss()
                }) { Text(stringResource(R.string.propuesta15_apply)) }
            }
        }
    }
}

@Composable
private fun ReorderRow(
    we: WorkoutExercise,
    current: Boolean,
    dragging: Boolean,
    offset: () -> Float,
    supersetColor: Color?,
    supersetLabel: String?,
    onDoNow: (() -> Unit)?,
    modifier: Modifier,
) {
    val done = we.sets.isNotEmpty() && we.sets.all { it.completed }
    Row(
        modifier
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                translationY = offset()
                if (dragging) shadowElevation = 8.dp.toPx()
            }
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .clip(MaterialTheme.shapes.large)
            .background(if (dragging) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Barra lateral de color para las superseries, como en la lista del entreno
        Box(Modifier.width(SUPERSET_BAR).fillMaxHeight().background(supersetColor ?: Color.Transparent))
        Box(Modifier.size(HANDLE_SIZE), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.DragIndicator, stringResource(R.string.propuesta15_drag, we.exercise.displayName()), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        com.bestrong.mobile.ui.components.ExerciseThumb(we.exercise, 40.dp, Modifier.padding(end = 10.dp), enlargeOnTap = false)
        Column(Modifier.weight(1f)) {
            Text(
                we.exercise.displayName(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            val status = when {
                done -> stringResource(R.string.propuesta15_status_done)
                current -> stringResource(R.string.propuesta15_status_now)
                else -> stringResource(R.string.propuesta15_status_sets, we.sets.count { !it.completed })
            }
            Text(
                listOfNotNull(status, supersetLabel).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                // El color marca la acción: solo el que toca ahora va en el color principal
                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onDoNow != null) {
            TextButton(onClick = onDoNow, modifier = Modifier.heightIn(min = 48.dp).padding(end = 4.dp)) {
                Text(stringResource(R.string.propuesta15_do_now), maxLines = 1)
            }
        } else {
            Box(Modifier.width(12.dp))
        }
    }
}
