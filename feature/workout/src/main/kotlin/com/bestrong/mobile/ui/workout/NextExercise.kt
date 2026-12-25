package com.bestrong.mobile.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.core.training.PlateCalculator
import com.bestrong.core.util.formatWeight
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.RestState
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.rememberNow

/**
 * El ejercicio que viene tras este descanso si es otro distinto (no la siguiente serie del mismo ni el compañero de
 * superserie): su índice y su primera serie pendiente. null si el descanso no lleva a un cambio de ejercicio.
 */
internal fun nextExerciseAfterRest(w: Workout, rest: RestState?): Pair<Int, WorkoutSet>? {
    if (rest == null || (rest.workoutId != null && rest.workoutId != w.id)) return null
    val next = WorkoutEditor.upcomingSet(w) ?: return null
    val lastDone = w.exercises.withIndex()
        .mapNotNull { (i, we) -> we.sets.filter { it.completed }.maxOfOrNull { it.completedAtEpochMs ?: 0L }?.let { i to it } }
        .maxByOrNull { it.second }?.first ?: return null
    if (next.first == lastDone) return null
    val from = w.exercises[lastDone]
    val to = w.exercises[next.first]
    // En una superseries se alterna sin cambiar de puesto: no es «siguiente ejercicio»
    if (from.supersetId != null && from.supersetId == to.supersetId) return null
    return next
}

/**
 * «Siguiente ejercicio» (propuesta 09): durante el descanso antes de cambiar de ejercicio, en lugar de la barra de
 * descanso. Imagen, peso y series, discos por lado, nota fija y la cuenta atrás de preparación, con «Empezar ya»
 * (salta el descanso), «Cambiar» (sustituir el ejercicio) y «¿Máquina ocupada?» (hacer otro antes, propuesta 15).
 */
@Composable
internal fun NextExercisePanel(
    w: Workout,
    next: Pair<Int, WorkoutSet>,
    rest: RestState,
    vm: ActiveWorkoutViewModel,
    pinnedNote: String?,
    barKg: Double?,
    dumbbellTotal: Boolean,
    modifier: Modifier = Modifier,
    onReorder: () -> Unit = {},
) {
    val unit = LocalWeightUnit.current
    val we: WorkoutExercise = w.exercises[next.first]
    val set = next.second
    val now = rememberNow()
    val left = ((rest.endsAtEpochMs - now) / 1000).coerceAtLeast(0)
    var substituting by remember { mutableStateOf(false) }
    if (substituting) SubstituteDialog(vm, we.id) { substituting = false }
    val factor = if (dumbbellTotal && we.exercise.equipment == Equipment.DUMBBELL) 2 else 1
    Column(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(
                if (com.bestrong.mobile.ui.theme.isAurora) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                } else {
                    Modifier
                },
            )
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.next_exercise_title).uppercase(),
                style = com.bestrong.mobile.ui.theme.KickerStyle,
                color = woKickerColor(),
                modifier = Modifier.weight(1f),
            )
            Text(
                "%d:%02d".format(left / 60, left % 60),
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                fontFamily = com.bestrong.mobile.ui.theme.FigureFont,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            com.bestrong.mobile.ui.components.ExerciseThumb(we.exercise, 64.dp)
            Column(Modifier.weight(1f)) {
                Text(we.exercise.displayName(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val pending = we.sets.count { !it.completed }
                Text(
                    "$pending × " + describeSet(set, we.exercise, unit, factor),
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = com.bestrong.mobile.ui.theme.FigureFont,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // Discos por lado (barra) y la nota fija (asiento, agarre…): lo que se prepara antes de empezar
        if (loadsBar(we.exercise, set)) {
            val bar = barKg?.let { unit.fromKg(it) } ?: PlateCalculator.defaultBar(unit)
            val load = PlateCalculator.calculate(unit.fromKg(set.weightKg), unit, bar)
            if (load.perSide.isNotEmpty()) {
                val plates = stringResource(R.string.next_exercise_plates, load.perSide.joinToString(" + ") { formatWeight(it) } + " ${unit.label}")
                // Los discos de un lado dibujados, y el texto (lo que lee TalkBack)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BarbellDrawing(load.perSide, Modifier.padding(end = 12.dp).size(width = 84.dp, height = 40.dp).clearAndSetSemantics { })
                    Text(plates, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                }
            }
        }
        pinnedNote?.takeIf { it.isNotBlank() }?.let { note ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.PushPin, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(note, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val tonal = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
            val chip = RoundedCornerShape(16.dp)
            androidx.compose.material3.FilledTonalButton(onClick = { vm.adjustRest(-15) }, shape = chip, colors = tonal, modifier = Modifier.heightIn(min = 48.dp)) { Text("−15 s", fontFamily = com.bestrong.mobile.ui.theme.FigureFont) }
            androidx.compose.material3.FilledTonalButton(onClick = { vm.adjustRest(15) }, shape = chip, colors = tonal, modifier = Modifier.heightIn(min = 48.dp)) { Text("+15 s", fontFamily = com.bestrong.mobile.ui.theme.FigureFont) }
            OutlinedButton(onClick = { substituting = true }, shape = chip, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Icon(Icons.Default.SwapHoriz, null, Modifier.size(18.dp))
                Text(stringResource(R.string.next_exercise_change), Modifier.padding(start = 6.dp), maxLines = 1)
            }
        }
        // Propuesta 15: si la máquina está ocupada, hacer antes otro ejercicio (sin cambiar este por otro)
        if (w.exercises.count { e -> e.sets.isEmpty() || e.sets.any { !it.completed } } > 1) {
            TextButton(onClick = onReorder, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.propuesta15_busy), maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        // El principal, a todo el ancho (con letra grande o en otros idiomas no se corta)
        Button(
            onClick = vm::skipRest,
            shape = RoundedCornerShape(20.dp),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = com.bestrong.mobile.ui.theme.enfoque.action, contentColor = com.bestrong.mobile.ui.theme.enfoque.onAction),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text(stringResource(R.string.next_exercise_start), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

/** Serie con peso en barra (o multipower): se enseñan los discos por lado. */
private fun loadsBar(exercise: com.bestrong.core.model.Exercise, set: com.bestrong.core.model.WorkoutSet): Boolean {
    val barbell = exercise.equipment == com.bestrong.core.model.Equipment.BARBELL || exercise.equipment == com.bestrong.core.model.Equipment.SMITH
    return barbell && exercise.tracking == com.bestrong.core.model.TrackingType.WEIGHT_REPS && set.weightKg > 0
}
