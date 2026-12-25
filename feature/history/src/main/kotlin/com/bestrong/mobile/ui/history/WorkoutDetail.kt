package com.bestrong.mobile.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.core.stats.PersonalRecord
import com.bestrong.core.stats.RestStats
import com.bestrong.core.stats.WorkoutStats
import com.bestrong.mobile.share.WorkoutShareCard
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.formatShortDate
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.kickerCase
import com.bestrong.mobile.ui.workout.describeSet
import com.bestrong.mobile.ui.workout.setRemark

/** Qué diálogo del detalle está abierto. */
private enum class DetailDialog { NONE, INFO, COPY, COMPARE, TAGS }

/**
 * Un entreno pasado: barra con volver, editar, compartir y más opciones; la tarjeta principal (nombre, fecha y
 * cifras), los récords, los músculos, cada ejercicio con sus series en píldoras, las notas y, al final, repetirlo
 * o guardarlo como rutina. En modo edición cada serie es una fila que se toca para corregirla.
 */
@Composable
internal fun WorkoutDetail(w: Workout, vm: HistoryViewModel, onBack: (() -> Unit)?, onWorkoutStarted: () -> Unit) {
    var editing by remember(w.id) { mutableStateOf(false) }
    var dialog by rememberSaveable(w.id) { mutableStateOf(DetailDialog.NONE) }
    var editSet by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.Saver<Pair<String, String>?, List<String>>({ it?.toList().orEmpty() }, { l -> l.takeIf { it.size == 2 }?.let { it[0] to it[1] } })) {
        mutableStateOf(null)
    }
    DetailDialogs(w, vm, dialog) { dialog = DetailDialog.NONE }
    editSet?.let { (weId, setId) -> EditSetDialogFor(w, vm, weId, setId) { editSet = null } }
    val records by produceState(emptyList<PersonalRecord>(), w) { value = vm.recordsIn(w) }
    val context = LocalContext.current
    val unit = LocalWeightUnit.current
    Column(Modifier.fillMaxSize()) {
        DetailTopBar(
            date = formatShortDate(w.startedAtEpochMs),
            editing = editing,
            onBack = onBack,
            onToggleEdit = { editing = !editing },
            onShare = { WorkoutShareCard.share(context, w, records, unit, vm::weightFactor) },
        ) { close -> DetailMenuItems(w, vm, onBack, close) { dialog = it } }
        DetailBody(w, vm, records, editing, onEditSet = { editSet = it }, onEditTags = { dialog = DetailDialog.TAGS }, onWorkoutStarted = onWorkoutStarted)
    }
}

/** Los diálogos que se abren desde el menú: nombre y notas, copiar a otro día, comparar y etiquetas. */
@Composable
private fun DetailDialogs(w: Workout, vm: HistoryViewModel, dialog: DetailDialog, onDismiss: () -> Unit) {
    when (dialog) {
        DetailDialog.COMPARE -> CompareSessionsDialog(w, vm, onDismiss)
        DetailDialog.TAGS -> TagsDialog(w, vm, onDismiss)
        DetailDialog.COPY -> CopyToDayDialog(
            durationMin = w.durationSeconds() / 60,
            exercises = w.exercises.map { it.id to it.exercise.displayName() },
            onCopy = { s, e, ids ->
                onDismiss()
                vm.copyToDay(w, s, e, ids)
            },
            onDismiss = onDismiss,
        )
        DetailDialog.INFO -> EditPastWorkoutInfoDialog(
            w.name, w.notes, w.startedAtEpochMs, w.durationSeconds() / 60,
            onSave = { n, t, range ->
                if (range != null) vm.retime(w, range.first, range.second, n, t) else vm.editWorkout(w) { it.copy(name = n, notes = t) }
                onDismiss()
            },
            onDismiss = onDismiss,
        )
        DetailDialog.NONE -> Unit
    }
}

/** Etiquetas del diario de esta sesión (propuesta 07). */
@Composable
private fun TagsDialog(w: Workout, vm: HistoryViewModel, onDismiss: () -> Unit) {
    val counts by vm.tagCounts.collectAsStateWithLifecycle()
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.diary_edit_tags)) },
        text = {
            com.bestrong.mobile.ui.components.TagEditor(
                w.tags,
                counts.map { it.first } + com.bestrong.mobile.ui.components.defaultTagSuggestions(),
                { t -> vm.editWorkout(w) { it.copy(tags = t) } },
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_done)) } },
    )
}

/** Corregir o borrar una serie (si ya no existe, se cierra solo). */
@Composable
private fun EditSetDialogFor(w: Workout, vm: HistoryViewModel, weId: String, setId: String, onDone: () -> Unit) {
    val we = w.exercises.firstOrNull { it.id == weId }
    val set = we?.sets?.firstOrNull { it.id == setId }
    if (we == null || set == null) {
        onDone()
        return
    }
    EditPastSetDialog(
        set = set,
        tracking = we.exercise.tracking,
        weightFactor = vm.weightFactor(we.exercise),
        onSave = { s -> vm.editWorkout(w) { WorkoutEditor.updateSet(it, weId, setId) { s } }; onDone() },
        onDelete = { vm.removePastSet(w, weId, setId); onDone() },
        onDismiss = onDone,
    )
}

/** Las opciones del menú «⋮» (repetir y guardar como rutina están abajo, a la vista). */
@Composable
private fun DetailMenuItems(w: Workout, vm: HistoryViewModel, onBack: (() -> Unit)?, close: () -> Unit, open: (DetailDialog) -> Unit) {
    val context = LocalContext.current
    DropdownMenuItem(text = { Text(stringResource(R.string.history_edit_info)) }, onClick = { close(); open(DetailDialog.INFO) })
    DropdownMenuItem(text = { Text(stringResource(R.string.cmp_action)) }, onClick = { close(); open(DetailDialog.COMPARE) })
    DropdownMenuItem(text = { Text(stringResource(R.string.diary_edit_tags)) }, onClick = { close(); open(DetailDialog.TAGS) })
    DropdownMenuItem(text = { Text(stringResource(R.string.copy_to_day)) }, onClick = { close(); open(DetailDialog.COPY) })
    DropdownMenuItem(
        text = { Text(stringResource(R.string.share_as_text)) },
        onClick = {
            close()
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, vm.shareText(w))
            context.startActivity(android.content.Intent.createChooser(send, null))
        },
    )
    DropdownMenuItem(text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }, onClick = { close(); vm.delete(w.id); onBack?.invoke() })
}

/** Barra superior: botones cuadrados (volver, editar, compartir, más) y la fecha en el centro. */
@Composable
private fun DetailTopBar(
    date: String,
    editing: Boolean,
    onBack: (() -> Unit)?,
    onToggleEdit: () -> Unit,
    onShare: () -> Unit,
    menuItems: @Composable (close: () -> Unit) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        onBack?.let { SquareButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back), it) }
        Text(
            date,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Corregir series es a lo que más se entra en un entreno pasado: a la vista, no en el menú
        if (editing) {
            SquareButton(Icons.Default.Check, stringResource(R.string.history_edit_done), onToggleEdit, active = true)
        } else {
            SquareButton(Icons.Default.Edit, stringResource(R.string.history_edit), onToggleEdit)
        }
        SquareButton(Icons.Default.Share, stringResource(R.string.share_workout), onShare)
        Box {
            SquareButton(Icons.Default.MoreVert, stringResource(R.string.options), { menu = true })
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { menuItems { menu = false } }
        }
    }
}

/** Botón de icono cuadrado con esquinas redondeadas y borde fino (zona táctil de 48 dp). */
@Composable
private fun SquareButton(icon: ImageVector, description: String, onClick: () -> Unit, active: Boolean = false) {
    val shape = RoundedCornerShape(14.dp)
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.minimumInteractiveComponentSize().size(44.dp).clip(shape)
            .background(if (active) enfoque.action else scheme.surfaceContainer)
            .border(1.dp, if (active) enfoque.action else scheme.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, Modifier.size(20.dp), tint = if (active) enfoque.onAction else scheme.onSurface)
    }
}

/** El contenido desplazable del detalle. */
@Composable
private fun DetailBody(
    w: Workout,
    vm: HistoryViewModel,
    records: List<PersonalRecord>,
    editing: Boolean,
    onEditSet: (Pair<String, String>) -> Unit,
    onEditTags: () -> Unit,
    onWorkoutStarted: () -> Unit,
) {
    val comparisons by produceState(emptyMap<String, WorkoutStats.ExerciseComparison>(), w) { value = vm.comparisonsFor(w) }
    val restByExercise = remember(w) { RestStats.byExercise(w) }
    val routinesById by vm.routinesById.collectAsStateWithLifecycle()
    val recordExercises = records.map { it.exerciseId }.toSet()
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { DetailHero(w, records.size, vm) }
        if (editing) item { Text(stringResource(R.string.history_edit_hint), color = MaterialTheme.colorScheme.primary) }
        if (w.avgHeartRate != null || w.calories != null) item { HeartFigures(w) }
        if (records.isNotEmpty()) item { DetailRecords(w, records, vm) }
        item { MusclesWorkedCard(w) }
        item { RestSummaryLine(w) }
        if (w.exercises.isNotEmpty()) item { ExercisesHeader(w.exercises.size) }
        itemsIndexed(w.exercises, key = { _, ex -> ex.id }) { i, we ->
            ExerciseCard(i, we, vm, editing, we.exercise.id in recordExercises, onEditSet) {
                restByExercise[we.id]?.let { r -> ExerciseRestLine(w, we, r, routinesById, vm) }
                // Una vez por ejercicio (en su primer bloque) y solo con peso
                val firstBlock = w.exercises.firstOrNull { it.exercise.id == we.exercise.id }?.id == we.id
                if (firstBlock) comparisons[we.exercise.id]?.let { ComparisonLine(it, we.exercise.tracking) }
                if (editing) TextButton(onClick = { vm.addPastSet(w, we.id) }) { Text(stringResource(R.string.add_set)) }
            }
        }
        if (w.notes.isNotBlank() || w.tags.isNotEmpty()) item { NotesCard(w, onEditTags) }
        item { DetailActions(w, vm, onWorkoutStarted) }
    }
}

/** «Ejercicios · 5». */
@Composable
private fun ExercisesHeader(count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.aur_progreso_exercises),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text("$count", style = MaterialTheme.typography.bodyMedium, fontFamily = FigureFont, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Un ejercicio: su número, imagen y nombre, el mejor 1RM estimado y las series en píldoras (la mejor, en ámbar si
 * hubo récord). Editando, las series son filas que se tocan para corregirlas.
 */
@Composable
private fun ExerciseCard(
    index: Int,
    we: WorkoutExercise,
    vm: HistoryViewModel,
    editing: Boolean,
    hasRecord: Boolean,
    onEditSet: (Pair<String, String>) -> Unit,
    extras: @Composable () -> Unit,
) {
    val unit = LocalWeightUnit.current
    val factor = vm.weightFactor(we.exercise)
    val weighted = we.exercise.tracking == TrackingType.WEIGHT_REPS
    val best = we.sets.filter { it.completed && it.estimatedOneRepMax > 0 }.maxByOrNull { it.estimatedOneRepMax }
    ProgressCard(contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${index + 1}", Modifier.padding(end = 10.dp), style = MaterialTheme.typography.titleSmall, fontFamily = FigureFont, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            com.bestrong.mobile.ui.components.ExerciseThumb(we.exercise, 40.dp, Modifier.padding(end = 12.dp))
            Text(we.exercise.displayName(), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (weighted && best != null) {
                Text(
                    stringResource(R.string.one_rm_value, unit.format(best.estimatedOneRepMax * factor)),
                    Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FigureFont,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (editing) {
            we.sets.forEachIndexed { i, set -> EditableSetRow(i, set, we, factor) { onEditSet(we.id to set.id) } }
        } else {
            SetChips(we, factor, if (hasRecord) best else null)
        }
        extras()
    }
}

/** Las series en píldoras («80 kg × 8», «C · 40 kg × 10») y, debajo, sus notas. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetChips(we: WorkoutExercise, factor: Int, recordSet: WorkoutSet?) {
    val unit = LocalWeightUnit.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        we.sets.forEach { set ->
            val prefix = if (set.type.short.isEmpty()) "" else set.type.short + " · "
            SetChip(prefix + describeSet(set, we.exercise, unit, factor), record = set.id == recordSet?.id)
        }
    }
    we.sets.forEachIndexed { i, set ->
        setRemark(set)?.let { Text("${i + 1}. $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun SetChip(text: String, record: Boolean) {
    val shape = MaterialTheme.shapes.extraSmall
    val recordColor = enfoque.record
    Text(
        if (record) "★ $text" else text,
        Modifier.clip(shape)
            .background(if (record) recordColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (record) Modifier.border(1.dp, recordColor.copy(alpha = 0.4f), shape) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        fontFamily = FigureFont,
        fontWeight = if (record) FontWeight.SemiBold else FontWeight.Medium,
        color = if (record) recordColor else MaterialTheme.colorScheme.onSurface,
    )
}

/** Una serie en modo edición: toda la fila se toca para corregirla; con su 1RM estimado y su nota. */
@Composable
private fun EditableSetRow(i: Int, set: WorkoutSet, we: WorkoutExercise, factor: Int, onClick: () -> Unit) {
    val unit = LocalWeightUnit.current
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.extraSmall)
                .clickable(onClickLabel = stringResource(R.string.history_edit_set), role = Role.Button, onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (set.type.short.isEmpty()) "${i + 1}" else set.type.short, Modifier.padding(end = 12.dp), fontWeight = FontWeight.Bold, fontFamily = FigureFont)
            Text(describeSet(set, we.exercise, unit, factor), Modifier.weight(1f), fontFamily = FigureFont)
            if (set.estimatedOneRepMax > 0 && we.exercise.tracking == TrackingType.WEIGHT_REPS) {
                Text(stringResource(R.string.one_rm_value, unit.format(set.estimatedOneRepMax * factor)), style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Default.Edit, null, Modifier.padding(start = 8.dp).size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        setRemark(set)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 24.dp)) }
    }
}

/** «Notas»: la nota de la sesión y sus etiquetas (tocarlas las edita). */
@Composable
private fun NotesCard(w: Workout, onEditTags: () -> Unit) {
    ProgressCard(contentPadding = 16.dp) {
        Text(stringResource(R.string.notes).kickerCase(), style = com.bestrong.mobile.ui.theme.KickerStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (w.notes.isNotBlank()) Text(w.notes, style = MaterialTheme.typography.bodyMedium)
        if (w.tags.isNotEmpty()) com.bestrong.mobile.ui.components.TagChips(w.tags) { onEditTags() }
    }
}

/** Repetir el entreno (el botón principal) y guardarlo como rutina. */
@Composable
private fun DetailActions(w: Workout, vm: HistoryViewModel, onWorkoutStarted: () -> Unit) {
    val context = LocalContext.current
    val saved = stringResource(R.string.saved_as_routine)
    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = { vm.repeat(w, onWorkoutStarted) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = MaterialTheme.shapes.medium) {
            Icon(Icons.Default.Refresh, null, Modifier.size(20.dp))
            Text(stringResource(R.string.repeat_workout), Modifier.padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
            onClick = {
                vm.saveAsRoutine(w)
                android.widget.Toast.makeText(context, saved, android.widget.Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text(stringResource(R.string.save_as_routine), fontWeight = FontWeight.SemiBold) }
    }
}
