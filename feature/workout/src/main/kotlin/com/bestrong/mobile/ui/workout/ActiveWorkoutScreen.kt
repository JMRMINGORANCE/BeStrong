package com.bestrong.mobile.ui.workout

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowWidthSizeClass
import com.bestrong.core.library.ExerciseInfo
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.SetType
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.core.stats.WorkoutStats
import com.bestrong.core.sync.LiveMetrics
import com.bestrong.core.training.ProgressionSuggestion
import com.bestrong.core.training.SuggestionKind
import com.bestrong.core.training.Tempo
import com.bestrong.core.util.formatDuration
import com.bestrong.core.util.formatWeight
import com.bestrong.mobile.feature.workout.R as WR
import com.bestrong.mobile.share.WorkoutShareCard
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.FoldPosture
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.REST_PRESETS
import com.bestrong.mobile.ui.components.RestStepper
import com.bestrong.mobile.ui.components.RestTimerBar
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.components.reasonText
import com.bestrong.mobile.ui.components.rememberNow
import com.bestrong.mobile.ui.components.spokenAs
import com.bestrong.mobile.ui.components.uiLanguage
import com.bestrong.mobile.ui.help.TipCard
import com.bestrong.mobile.ui.rememberFoldPosture
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.kickerCase
import com.bestrong.mobile.ui.theme.statusColors
import kotlinx.coroutines.launch

/**
 * Entrenamiento en curso.
 * - Fold plegado: una columna, temporizador de descanso abajo.
 * - Fold desplegado: panel lateral con resumen y descanso grande + lista de ejercicios.
 * - Modo mesa: resumen y descanso en la mitad superior, series en la inferior.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(
    vm: ActiveWorkoutViewModel,
    onAddExercises: () -> Unit,
    onBack: () -> Unit,
    onFinished: () -> Unit,
    /** Tras descartar: a Inicio, donde se ofrece deshacerlo. */
    onDiscarded: () -> Unit = onFinished,
) {
    val workout by vm.workout.collectAsStateWithLifecycle()
    val previous by vm.previousSets.collectAsStateWithLifecycle()
    val rest by vm.rest.collectAsStateWithLifecycle()
    val restEndedAt by vm.restEndedAt.collectAsStateWithLifecycle()
    val summary by vm.summary.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    val metrics by vm.watchMetrics.collectAsStateWithLifecycle()
    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    // Propuesta 15: «Cambiar el orden» (desde el menú, la lista, cada ejercicio o «Siguiente ejercicio»)
    var reordering by rememberSaveable { mutableStateOf(false) }
    var editingNotes by rememberSaveable { mutableStateOf(false) }
    // Modo gimnasio («Enfoque»): una serie a pantalla completa en vez de la tabla (activado de serie)
    var focusMode by rememberSaveable { mutableStateOf(settings.focusByDefault) }
    // Sin ejercicios no hay serie que enseñar: la lista (con «Añadir ejercicios») hasta que se añada alguno
    val gymMode = focusMode && workout?.exercises?.isNotEmpty() == true
    val pinnedNotes by vm.pinnedNotes.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val dumbbellTotal = vm.settings.collectAsStateWithLifecycle().value.dumbbellTotal

    KeepScreenOn(settings.keepScreenOn)
    LaunchedEffect(Unit) { vm.focusExercise.collect { listState.animateScrollToItem(it) } }

    val context = LocalContext.current
    val unitForShare = LocalWeightUnit.current
    summary?.let { s ->
        WorkoutSummaryDialog(
            onShare = {
                val total = vm.settings.value.dumbbellTotal
                WorkoutShareCard.share(context, s.workout, s.records, unitForShare) { e ->
                    if (total && e.equipment == Equipment.DUMBBELL && e.tracking == TrackingType.WEIGHT_REPS) 2 else 1
                }
            },
            onShareRankUp = { up -> com.bestrong.mobile.share.RankUpShareCard.share(context, up, s.rank, unitForShare) },
            onRate = vm::rateWorkout,
            onTags = vm::setWorkoutTags,
            tagSuggestions = vm.tagSuggestions.collectAsStateWithLifecycle().value,
            summary = s,
            onSaveRoutine = { vm.saveSummaryAsRoutine(); vm.dismissSummary(); onFinished() },
            onUpdateRoutine = { vm.updateRoutineFromSummary(); vm.dismissSummary(); onFinished() },
            onDone = { vm.dismissSummary(); onFinished() },
            onShareText = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, vm.shareText(s.workout))
                context.startActivity(android.content.Intent.createChooser(send, null))
            },
            dumbbellTotal = dumbbellTotal,
        )
        return
    }
    val w = workout ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.workout_none)) }
        return
    }
    val liveMetrics = metrics?.takeIf { it.workoutId == w.id && System.currentTimeMillis() - it.timestampEpochMs < 30_000 }

    val widthClass = currentWindowAdaptiveInfo().windowSizeClass.windowWidthSizeClass
    val posture = rememberFoldPosture()
    val expanded = widthClass != WindowWidthSizeClass.COMPACT && posture != FoldPosture.TABLETOP
    // Avisos con acción: deshacer un borrado y ajustar por RPE
    val snackbar = remember { SnackbarHostState() }
    val undoSet = stringResource(R.string.undo_set_deleted)
    val undoExercise = stringResource(R.string.undo_exercise_deleted)
    val undoCopy = stringResource(R.string.undo_copied_sets)
    val undoComplete = stringResource(R.string.undo_completed_sets)
    val undoRpeLoad = stringResource(R.string.undo_rpe_loads)
    val undoGym = stringResource(R.string.undo_gym_loads)
    val goalMsg = stringResource(R.string.goal_reached_live)
    val undoLabel = stringResource(R.string.action_undo)
    val applyLabel = stringResource(R.string.action_apply)
    val rpeDown = stringResource(R.string.rpe_suggest_down)
    val rpeUp = stringResource(R.string.rpe_suggest_up)
    val appContext = LocalContext.current
    val conflictMsg = stringResource(R.string.sync_conflict)
    LaunchedEffect(Unit) {
        vm.syncConflicts.collect { list ->
            val c = list.first()
            snackbar.showSnackbar(conflictMsg.format(c.setIndex + 1, c.exerciseName, list.size), duration = SnackbarDuration.Long)
        }
    }
    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                is ActiveWorkoutViewModel.WorkoutEvent.Undoable -> {
                    val msg = when (e.kind) {
                        ActiveWorkoutViewModel.UndoKind.SET -> undoSet
                        ActiveWorkoutViewModel.UndoKind.EXERCISE -> undoExercise
                        ActiveWorkoutViewModel.UndoKind.COPY -> undoCopy
                        ActiveWorkoutViewModel.UndoKind.COMPLETE -> undoComplete
                        ActiveWorkoutViewModel.UndoKind.RPE_LOAD -> undoRpeLoad
                        ActiveWorkoutViewModel.UndoKind.GYM -> undoGym
                    }
                    if (snackbar.showSnackbar(msg, undoLabel, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                        vm.undo(e)
                    } else {
                        // Lo que venía detrás (objetivo conseguido) solo si no se ha deshecho
                        (e.followUp as? ActiveWorkoutViewModel.WorkoutEvent.GoalReached)?.let {
                            snackbar.showSnackbar(goalMsg.format(it.exercise.displayName(appContext), it.goal), duration = SnackbarDuration.Short)
                        }
                    }
                }
                is ActiveWorkoutViewModel.WorkoutEvent.GoalReached -> {
                    snackbar.showSnackbar(goalMsg.format(e.exercise.displayName(appContext), e.goal), duration = SnackbarDuration.Short)
                }
                is ActiveWorkoutViewModel.WorkoutEvent.RpeSuggestion -> {
                    val template = if (e.adjustment.direction < 0) rpeDown else rpeUp
                    // Con «suma de las dos mancuernas», el total del par (como las filas)
                    val pair = if (vm.settings.value.dumbbellTotal && e.exercise.equipment == Equipment.DUMBBELL) 2 else 1
                    // Cuánto se mueven las que quedan (cada una lo mismo: una pirámide sigue siéndolo)
                    val delta = kotlin.math.abs(e.adjustment.newWeightKg - e.adjustment.fromWeightKg) * pair
                    val msg = template.format(e.exercise.displayName(appContext), unitForShare.format(delta, withUnit = true))
                    if (snackbar.showSnackbar(msg, applyLabel, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                        vm.applyRpeAdjustment(e.weId, e.adjustment)
                    }
                }
            }
        }
    }

    val listContent: @Composable (Modifier) -> Unit = { m ->
        ExerciseList(w, previous, suggestions, vm, onAddExercises, { reordering = true }, listState, m)
    }

    Scaffold(
        topBar = {
            val openGyms = gymSwitch(vm)
            WorkoutTopBar(
                w = w,
                heartRate = liveMetrics?.heartRate,
                onBack = onBack,
                onRename = { renaming = true },
                onTogglePause = vm::togglePause,
                onFinish = { confirmFinish = true },
                // Modo foco solo en una columna (desplegado ya se ve todo a la vez)
                viewToggle = if (!expanded && posture != FoldPosture.TABLETOP) {
                    {
                        IconButton(onClick = { focusMode = !focusMode }) {
                            Icon(
                                if (focusMode) Icons.AutoMirrored.Filled.ViewList else Icons.Default.CenterFocusStrong,
                                stringResource(if (focusMode) R.string.rd_focus_show_list else R.string.rd_focus_mode),
                            )
                        }
                    }
                } else {
                    null
                },
            ) { close ->
                DropdownMenuItem(text = { Text(stringResource(R.string.action_rename)) }, onClick = { close(); renaming = true })
                DropdownMenuItem(text = { Text(stringResource(R.string.workout_notes)) }, onClick = { close(); editingNotes = true })
                if (w.exercises.size > 1) DropdownMenuItem(text = { Text(stringResource(R.string.propuesta15_title)) }, onClick = { close(); reordering = true })
                DropdownMenuItem(text = { Text(stringResource(R.string.gym_switch_title)) }, onClick = { close(); openGyms() })
                DropdownMenuItem(text = { Text(stringResource(R.string.workout_discard)) }, onClick = { close(); confirmDiscard = true })
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column {
                // Entra y sale deslizándose (la lista no salta al marcar una serie o saltar el descanso)
                var shownRest by remember { mutableStateOf(rest) }
                if (rest != null) shownRest = rest
                androidx.compose.animation.AnimatedVisibility(
                    // En modo gimnasio el descanso ocupa la pantalla (el anillo), no hace falta la barra
                    visible = rest != null && !expanded && posture != FoldPosture.TABLETOP && !gymMode,
                    enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
                ) {
                    shownRest?.let { r ->
                        // Antes de cambiar de ejercicio, la tarjeta «Siguiente ejercicio» (propuesta 09) en vez de la barra
                        val nextExercise = nextExerciseAfterRest(w, r).takeIf { settings.nextExerciseCard }
                        if (nextExercise != null) {
                            NextExercisePanel(
                                w,
                                nextExercise,
                                r,
                                vm,
                                pinnedNotes[w.exercises[nextExercise.first].exercise.id],
                                settings.exerciseBarKg[w.exercises[nextExercise.first].exercise.id],
                                dumbbellTotal,
                                onReorder = { reordering = true },
                            )
                        } else {
                            RestTimerBar(r, vm::adjustRest, vm::skipRest, next = nextSetLabel(w, dumbbellTotal).takeIf { _ -> r.workoutId == null || r.workoutId == w.id })
                        }
                    }
                }
                // Un toque y al alcance del pulgar (también desplegado): completar la serie que toca sin buscarla
                val upcoming = WorkoutEditor.upcomingSet(w)
                val upcomingExercise = upcoming?.let { w.exercises.getOrNull(it.first) }
                // Con la lista a la vista: plegado sin modo gimnasio, o desplegado (que siempre enseña la lista)
                val listMode = rest == null && (!gymMode || expanded) && posture != FoldPosture.TABLETOP
                if (listMode && upcomingExercise != null && upcomingExercise.exercise.tracking in ONE_TAP_TRACKING) {
                    NextSetBar(nextSetLabel(w, dumbbellTotal).orEmpty()) { vm.toggleSet(upcomingExercise.id, upcoming.second.id) }
                }
            }
        },
    ) { padding ->
        // Con el teclado abierto la lista se encoge y deja a la vista la serie que se escribe (la app va de borde a borde)
        val content = Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()
        val eta = EtaInputs(rest?.endsAtEpochMs, settings.warmupRestSeconds)
        when {
            posture == FoldPosture.TABLETOP -> Column(content) {
                // En pausa también se avisa en modo mesa y desplegado (antes solo plegado)
                if (w.isPaused) PausedBanner(vm::togglePause)
                RestOverrunBanner(restEndedAt, vm::dismissOverrun)
                // Mitad superior: lo que se mira desde el banco
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    rest?.let { RestTimerBar(it, vm::adjustRest, vm::skipRest, large = true, giant = true, next = nextSetLabel(w, dumbbellTotal).takeIf { _ -> it.workoutId == null || it.workoutId == w.id }) }
                        ?: SummaryPanel(w, previous, liveMetrics, Modifier.padding(16.dp), eta, dumbbellTotal)
                }
                HorizontalDivider()
                listContent(Modifier.weight(1f))
            }
            // «Centro de mando» (propuesta 5): las series a la izquierda; a la derecha, descanso, pulso del reloj,
            // discos y 1RM de la serie que toca, todo a la vista sin cambiar de pantalla
            expanded -> Row(content) {
                listContent(Modifier.weight(0.58f))
                val bests by vm.bests.collectAsStateWithLifecycle()
                Column(
                    Modifier.weight(0.42f).fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (w.isPaused) PausedBanner(vm::togglePause)
                    rest?.let { RestTimerBar(it, vm::adjustRest, vm::skipRest, large = true, next = nextSetLabel(w, dumbbellTotal).takeIf { _ -> it.workoutId == null || it.workoutId == w.id }) }
                    RestOverrunBanner(restEndedAt, vm::dismissOverrun)
                    HeartRateCard(w.id, liveMetrics)
                    UpcomingLoadCards(w, vm, bests, barKgFor = { settings.exerciseBarKg[it] })
                    SummaryPanel(w, previous, liveMetrics, eta = eta, dumbbellTotal = dumbbellTotal)
                }
            }
            else -> Column(content) {
                if (w.isPaused) PausedBanner(vm::togglePause)
                RestOverrunBanner(restEndedAt, vm::dismissOverrun)
                if (gymMode) {
                    val bests by vm.bests.collectAsStateWithLifecycle()
                    val inputs = GymInputs(
                        previous = previous,
                        dumbbellTotal = dumbbellTotal,
                        barKgFor = { settings.exerciseBarKg[it] },
                        pinnedNote = { pinnedNotes[it] },
                        bestOneRepMax = { id -> bests[id]?.first?.takeIf { it > 0 } },
                        heartRate = liveMetrics?.heartRate,
                    )
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        GymRestOrSet(w, rest, vm, inputs, onFinish = { confirmFinish = true }, onShowList = { focusMode = false })
                    }
                } else {
                    StatsRow(w, liveMetrics, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), eta)
                    listContent(Modifier.weight(1f))
                }
            }
        }
    }

    if (confirmFinish) {
        val pending = w.totalSetCount - w.completedSetCount
        // Un cardio con el cronómetro en marcha cuenta como hecho al terminar (se cierra y guarda)
        val nothingDone = w.completedSetCount == 0 && com.bestrong.core.session.WorkoutEditor.runningCardio(w) == null
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text(stringResource(R.string.workout_finish_q)) },
            text = {
                Column {
                    Text(
                        when {
                            nothingDone -> stringResource(R.string.workout_finish_empty)
                            pending > 0 -> pluralStringResource(R.plurals.workout_finish_pending, pending, pending)
                            else -> stringResource(R.string.workout_finish_ok)
                        },
                    )
                    // Cuáles son: lo normal es una serie hecha sin marcar; tocar lleva a ella
                    if (pending > 0 && w.completedSetCount > 0) {
                        PendingExercises(w) { i ->
                            confirmFinish = false
                            scope.launch { listState.animateScrollToItem(i) }
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { confirmFinish = false; vm.finish(); if (nothingDone) onFinished() }) { Text(stringResource(R.string.workout_finish)) } },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text(stringResource(R.string.action_keep_going)) } },
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.workout_discard_q)) },
            text = { Text(stringResource(R.string.workout_discard_body)) },
            confirmButton = { Button(onClick = { confirmDiscard = false; vm.discard(); onDiscarded() }) { Text(stringResource(R.string.action_discard)) } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (reordering) ReorderExercisesSheet(w, { vm.reorderExercises(it) }) { reordering = false }
    if (renaming) {
        var name by rememberSaveable { mutableStateOf(w.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(stringResource(R.string.workout_name)) },
            text = { OutlinedTextField(name, { name = it }, singleLine = true) },
            confirmButton = { Button(onClick = { vm.rename(name); renaming = false }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (editingNotes) {
        var notes by rememberSaveable { mutableStateOf(w.notes) }
        AlertDialog(
            onDismissRequest = { editingNotes = false },
            title = { Text(stringResource(R.string.workout_notes)) },
            text = { OutlinedTextField(notes, { notes = it }, minLines = 3, placeholder = { Text(stringResource(R.string.workout_notes_hint)) }) },
            confirmButton = { Button(onClick = { vm.setWorkoutNotes(notes); editingNotes = false }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { editingNotes = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun KeepScreenOn(enabled: Boolean) {
    val activity = LocalActivity.current ?: return
    DisposableEffect(enabled) {
        if (enabled) activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

/** «⚠ «Casa» no tiene Mancuernas · Sustituir»: el gimnasio activo no tiene el material del ejercicio. */
@Composable
private fun MissingEquipmentLine(vm: ActiveWorkoutViewModel, we: WorkoutExercise, onSubstitute: () -> Unit) {
    val gym = vm.settings.collectAsStateWithLifecycle().value.activeGym
    val equipment = we.exercise.equipment
    // Sin material o ya hecho: no hace falta avisar
    // Correr, bici, comba… («otro»/cardio) no dependen del material del gimnasio
    val needsNothing = equipment == Equipment.BODYWEIGHT || equipment == Equipment.OTHER || we.exercise.tracking == TrackingType.CARDIO
    if (needsNothing || equipment in gym.equipment || we.sets.all { it.completed }) return
    Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.gym_missing_equipment, gym.name, equipment.label()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onSubstitute) { Text(stringResource(R.string.substitute_title)) }
    }
}

/**
 * «Rango 8–12 · 10/12 → al llegar a 12 en todas, +2,5 kg»: el rango de la doble progresión con lo que
 * llevas en la siguiente serie. Tocarlo abre el selector de rango.
 */
@Composable
private fun RepRangeLine(vm: ActiveWorkoutViewModel, we: WorkoutExercise) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val range = settings.repRangeFor(we.exercise.id)?.takeIf { we.exercise.tracking == TrackingType.WEIGHT_REPS } ?: return
    val unit = LocalWeightUnit.current
    var editing by remember { mutableStateOf(false) }
    if (editing) RepRangeDialog(vm, we.exercise.id) { editing = false }
    val current = we.sets.firstOrNull { !it.completed && it.type != SetType.WARMUP }?.reps
    val factor = if (we.exercise.equipment == Equipment.DUMBBELL && settings.dumbbellTotal) 2 else 1
    Text(
        stringResource(
            R.string.rep_range_line,
            range.first, range.last,
            current?.let { "$it/${range.last}" } ?: "✓",
            // Salto exacto (1,25 no «1,3») y, con «suma de las dos mancuernas», como en las filas
            unit.formatStep(settings.stepKgFor(we.exercise.id) * factor),
        ),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
            .clickable(onClickLabel = stringResource(R.string.rep_range)) { editing = true }.padding(horizontal = 12.dp),
    )
}

/** «🏆 6 reps con 100 kg = récord»: lo que hace falta en esta serie para superar tu mejor 1RM estimado. */
@Composable
private fun RecordHint(set: WorkoutSet, bestOneRepMaxKg: Double, weightFactor: Int) {
    val reps = com.bestrong.core.stats.OneRepMax.repsToBeat(bestOneRepMaxKg, set.weightKg) ?: return
    val unit = LocalWeightUnit.current
    Text(
        pluralStringResource(R.plurals.record_hint, reps, reps, unit.format(set.weightKg * weightFactor, withUnit = true)),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.padding(start = 48.dp, bottom = 4.dp),
    )
}

@Composable
private fun StatsRow(w: Workout, metrics: LiveMetrics?, modifier: Modifier = Modifier, eta: EtaInputs = EtaInputs()) {
    val now = rememberNow()
    val unit = LocalWeightUnit.current
    // Tiempo aproximado para terminar (series pendientes + descansos) y a qué hora
    val remaining = WorkoutEditor.estimatedRemainingSeconds(w, nowEpochMs = now, warmupRestSeconds = eta.warmupRestSeconds, restEndsAtEpochMs = eta.restEndsAtEpochMs)
    val is24 = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
    // Rediseño Aurora: una tarjeta con las cifras en columnas y la barra de progreso debajo (el tiempo va arriba)
    WoCard(modifier, padding = 16.dp, spacing = 12.dp) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            LiveStat(stringResource(R.string.stat_volume), unit.formatVolume(w.totalVolume), Modifier.weight(1f))
            StatDivider()
            LiveStat(
                stringResource(R.string.stat_sets),
                "${w.completedSetCount}/${w.totalSetCount}",
                Modifier.weight(1f),
                spoken = stringResource(R.string.achievements_count, w.completedSetCount, w.totalSetCount),
            )
            if (remaining > 0) {
                StatDivider()
                LiveStat(
                    stringResource(WR.string.aur_wo_remaining),
                    stringResource(R.string.routine_estimated, (remaining + 59) / 60),
                    Modifier.weight(1f),
                    sub = com.bestrong.mobile.ui.components.formatClock(now + remaining * 1000L, is24),
                )
            }
            metrics?.heartRate?.let {
                StatDivider()
                LiveStat(stringResource(R.string.stat_watch_hr), "$it", Modifier.weight(0.8f))
            }
        }
        // Barra de progreso del entreno: las series hechas en verde y la que toca en violeta, animada
        if (w.totalSetCount > 0) WorkoutProgressBar(w)
    }
}

/** Una cifra del resumen en vivo: etiqueta, valor grande y, si hay, una línea debajo (la hora de fin). */
@Composable
private fun LiveStat(label: String, value: String, modifier: Modifier = Modifier, spoken: String = value, sub: String? = null) {
    Column(
        modifier.padding(horizontal = 6.dp).clearAndSetSemantics { contentDescription = listOfNotNull("$label: $spoken", sub).joinToString(", ") },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        androidx.compose.foundation.text.BasicText(
            value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = com.bestrong.mobile.ui.theme.FigureFont,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = MaterialTheme.typography.titleLarge.fontSize),
        )
        sub?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
    }
}

@Composable
private fun StatDivider() {
    Box(Modifier.padding(horizontal = 4.dp).width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
}

/** Progreso del entreno: verde lo hecho, un tramo violeta para la serie que toca y el resto apagado. */
@Composable
private fun WorkoutProgressBar(w: Workout) {
    val total = w.totalSetCount.toFloat()
    val done by androidx.compose.animation.core.animateFloatAsState(w.completedSetCount / total, label = "progress")
    val current = if (w.completedSetCount < w.totalSetCount) 1f / total else 0f
    Row(
        Modifier.fillMaxWidth().height(6.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (done > 0f) Box(Modifier.weight(done).fillMaxHeight().clip(androidx.compose.foundation.shape.CircleShape).background(enfoque.done))
        if (current > 0f) Box(Modifier.weight(current).fillMaxHeight().clip(androidx.compose.foundation.shape.CircleShape).background(enfoque.action))
        val rest = 1f - done - current
        if (rest > 0.001f) Spacer(Modifier.weight(rest))
    }
}

@Composable
private fun SummaryPanel(w: Workout, previous: (String) -> List<WorkoutSet>, metrics: LiveMetrics?, modifier: Modifier = Modifier, eta: EtaInputs = EtaInputs(), dumbbellTotal: Boolean = false) {
    val unit = LocalWeightUnit.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StatsRow(w, metrics, eta = eta)
        metrics?.let { m ->
            Text(
                stringResource(R.string.watch_metrics, m.heartRate?.toString() ?: "--", m.avgHeartRate?.toString() ?: "--", m.calories?.toString() ?: "--"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val muscles = WorkoutStats.setsPerMuscle(listOf(w.copy(finishedAtEpochMs = 1)), 0)
        if (muscles.isNotEmpty()) {
            com.bestrong.mobile.ui.components.Panel(contentPadding = 0.dp) {
                Column(Modifier.padding(12.dp)) {
                    Text(stringResource(R.string.muscles_worked), fontWeight = FontWeight.SemiBold)
                    muscles.entries.take(6).forEach { (m, sets) ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(m.label(), Modifier.weight(1f))
                            Text(stringResource(R.string.n_sets, formatWeight(sets)))
                        }
                    }
                }
            }
        }
        // Índice del entreno: cada ejercicio con sus series hechas (el panel izquierdo del Fold desplegado no se queda vacío)
        if (w.exercises.size > 1) {
            com.bestrong.mobile.ui.components.Panel(contentPadding = 12.dp) {
                Text(stringResource(R.string.workout_outline), fontWeight = FontWeight.SemiBold)
                w.exercises.forEach { we ->
                    val done = we.sets.count { it.completed }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        com.bestrong.mobile.ui.components.ExerciseThumb(we.exercise, 36.dp, Modifier.padding(end = 10.dp), enlargeOnTap = false)
                        Text(we.exercise.displayName(), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "$done/${we.sets.size}",
                            fontWeight = FontWeight.Bold,
                            color = if (done == we.sets.size) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        // La serie que toca, en el bloque de acción (rediseño Bento): imagen grande del ejercicio, la serie, lo que se
        // hizo la vez anterior serie a serie y el ejercicio de después. Así el panel del Fold desplegado no queda vacío
        WorkoutEditor.upcomingSet(w)?.let { (i, set) ->
            val we = w.exercises[i]
            val history = previous(we.exercise.id)
            val prev = WorkoutEditor.previousMatch(we.sets, we.sets.indexOf(set), history)
            val factor = pairFactor(we.exercise, dumbbellTotal)
            com.bestrong.mobile.ui.components.HeroBlock {
                com.bestrong.mobile.ui.components.ExerciseImage(
                    we.exercise,
                    Modifier.fillMaxWidth().height(PANEL_IMAGE_HEIGHT).clip(MaterialTheme.shapes.large),
                )
                Text(stringResource(R.string.current_set_label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(we.exercise.displayName(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(describeSet(set, we.exercise, unit, factor), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                prev?.let { Text(stringResource(R.string.previous_value, describeSet(it, we.exercise, unit, factor)), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (history.isNotEmpty()) {
                com.bestrong.mobile.ui.components.Panel(contentPadding = 16.dp) {
                    Text(stringResource(R.string.panel_last_time), fontWeight = FontWeight.SemiBold)
                    history.filter { it.completed }.take(PANEL_HISTORY_SETS).forEachIndexed { n, s ->
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                            Text("${n + 1}", Modifier.width(28.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = com.bestrong.mobile.ui.theme.FigureFont)
                            Text(describeSet(s, we.exercise, unit, factor), fontFamily = com.bestrong.mobile.ui.theme.FigureFont)
                        }
                    }
                }
            }
            w.exercises.drop(i + 1).firstOrNull { next -> next.sets.any { !it.completed } }?.let { next ->
                com.bestrong.mobile.ui.components.Panel(contentPadding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        com.bestrong.mobile.ui.components.ExerciseThumb(next.exercise, 48.dp, Modifier.padding(end = 12.dp), enlargeOnTap = false)
                        Text(stringResource(R.string.pip_next, next.exercise.displayName()), Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Alto de la imagen del ejercicio en el panel del Fold desplegado, y series de la vez anterior que se enseñan. */
private val PANEL_IMAGE_HEIGHT = 180.dp
private const val PANEL_HISTORY_SETS = 6

/** Colores para distinguir superseries (A, B, C…). */
internal val supersetColors = listOf(Color(0xFF7C4DFF), Color(0xFF00BFA5), Color(0xFFFFAB00), Color(0xFFFF4081))

@Composable
private fun ExerciseList(
    w: Workout,
    previous: (String) -> List<WorkoutSet>,
    suggestions: Map<String, ProgressionSuggestion>,
    vm: ActiveWorkoutViewModel,
    onAddExercises: () -> Unit,
    onReorder: () -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val groups = w.exercises.mapNotNull { it.supersetId }.distinct()
    // Los ejercicios terminados se pliegan (menos el último hecho: su RPE y «añadir serie» siguen a mano)
    var reopened by rememberSaveable { mutableStateOf(setOf<String>()) }
    val lastDoneId = w.exercises.maxByOrNull { we -> we.sets.maxOfOrNull { it.completedAtEpochMs ?: 0L } ?: 0L }?.id
    // El ejercicio en curso (el primero con series por hacer) lleva su imagen en grande
    val currentId = w.exercises.firstOrNull { we -> we.sets.isEmpty() || we.sets.any { !it.completed } }?.id
    // Tras unas cuantas series ya se sabe cómo va: el consejo de deslizar no vuelve a salir
    val tips = com.bestrong.mobile.ui.help.LocalTips.current
    LaunchedEffect(w.completedSetCount >= SWIPE_TIP_SETS) { if (w.completedSetCount >= SWIPE_TIP_SETS && SWIPE_TIP_ID !in tips.dismissed) tips.onDismiss(SWIPE_TIP_ID) }
    LazyColumn(modifier.fillMaxWidth(), state = listState, contentPadding = PaddingValues(bottom = 24.dp)) {
        // Entreno vacío: en vez de un botón pequeño, cómo se registra un entreno (sobre todo la primera vez)
        if (w.exercises.isEmpty()) {
            item {
                com.bestrong.mobile.ui.components.EmptyState(
                    Icons.Default.FitnessCenter,
                    stringResource(R.string.workout_empty_title),
                    stringResource(R.string.workout_empty_body),
                    Modifier.fillMaxWidth().heightIn(min = 420.dp),
                    action = stringResource(R.string.add_exercises) to onAddExercises,
                )
            }
            return@LazyColumn
        }
        itemsIndexed(w.exercises, key = { _, we -> we.id }) { index, we ->
            val groupIndex = we.supersetId?.let { groups.indexOf(it) }
            val folded = we.supersetId == null && we.sets.isNotEmpty() && we.sets.all { it.completed } && we.id != lastDoneId && we.id !in reopened
            // Al saltar, mover o plegar, la tarjeta se desliza a su sitio en vez de aparecer de golpe (no se pierde de vista)
            androidx.compose.foundation.layout.Box(Modifier.animateItem()) {
                if (folded) DoneExerciseRow(we) { reopened = reopened + we.id } else ExerciseItem(w, we, index, groupIndex, previous, suggestions, vm, current = we.id == currentId, onReorder = onReorder)
            }
        }
        item {
            Button(
                onClick = onAddExercises,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 52.dp),
            ) {
                Icon(Icons.Default.Add, null)
                Text(stringResource(R.string.add_exercises), Modifier.padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
            }
        }
        // Propuesta 15: reordenar deslizando, en una hoja con todos los ejercicios del mismo tamaño
        if (w.exercises.size > 1) {
            item {
                androidx.compose.material3.OutlinedButton(
                    onClick = onReorder,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp).heightIn(min = 52.dp),
                ) {
                    Icon(Icons.Default.SwapVert, null)
                    Text(stringResource(R.string.propuesta15_title), Modifier.padding(start = 8.dp))
                }
            }
        }
        item { TipCard(SWIPE_TIP_ID, R.string.tip_swipe, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) }
    }
}

@Composable
private fun ExerciseItem(
    w: Workout,
    we: WorkoutExercise,
    index: Int,
    groupIndex: Int?,
    previous: (String) -> List<WorkoutSet>,
    suggestions: Map<String, ProgressionSuggestion>,
    vm: ActiveWorkoutViewModel,
    current: Boolean,
    onReorder: () -> Unit,
) {
    ExerciseCard(
        we = we,
        index = index,
        count = w.exercises.size,
        previous = previous(we.exercise.id),
        // Solo en el primer bloque del ejercicio (la sugerencia es de ese): en el de descarga pisaba sus series
        suggestion = suggestions[we.exercise.id].takeIf { w.exercises.first { it.exercise.id == we.exercise.id }.id == we.id },
        supersetLabel = groupIndex?.let { stringResource(R.string.superset_label, ('A' + it).toString()) },
        supersetColor = groupIndex?.let { supersetColors[it % supersetColors.size] },
        nextInSuperset = w.exercises.getOrNull(index + 1)?.supersetId?.let { it == we.supersetId } == true,
        vm = vm,
        current = current,
        onReorder = onReorder,
        // «Hacer ahora» solo si pasaría delante del que toca
        canDoNow = WorkoutEditor.doNowTarget(w, we.id) != null,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseCard(
    we: WorkoutExercise,
    index: Int,
    count: Int,
    previous: List<WorkoutSet>,
    suggestion: ProgressionSuggestion?,
    supersetLabel: String?,
    supersetColor: Color?,
    nextInSuperset: Boolean,
    vm: ActiveWorkoutViewModel,
    current: Boolean = false,
    onReorder: () -> Unit = {},
    canDoNow: Boolean = false,
) {
    val unit = LocalWeightUnit.current
    var menu by remember { mutableStateOf(false) }
    var editRest by remember { mutableStateOf(false) }
    var editNotes by rememberSaveable { mutableStateOf(false) }
    var editPinned by rememberSaveable { mutableStateOf(false) }
    var editIncrement by remember { mutableStateOf(false) }
    val stepKg = vm.settings.collectAsStateWithLifecycle().value.stepKgFor(we.exercise.id)
    val pinnedNote = vm.pinnedNotes.collectAsStateWithLifecycle().value[we.exercise.id].orEmpty()
    var editTempo by rememberSaveable { mutableStateOf(false) }
    var substituting by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var editBar by remember { mutableStateOf(false) }
    var editRange by remember { mutableStateOf(false) }
    if (editRange) RepRangeDialog(vm, we.exercise.id) { editRange = false }
    if (editBar) ExerciseBarDialog(vm, we.exercise.id) { editBar = false }
    if (showHistory) {
        val factor = if (we.exercise.equipment == Equipment.DUMBBELL && vm.settings.collectAsStateWithLifecycle().value.dumbbellTotal) 2 else 1
        ExerciseHistorySheet(vm, we.exercise, factor) { showHistory = false }
    }
    if (substituting) SubstituteDialog(vm, we.id) { substituting = false }
    var showInfo by remember { mutableStateOf(false) }
    var showPlates by remember { mutableStateOf(false) }
    val recordVideo = rememberSetVideoRecorder(we)
    // Propuesta 15: mantener pulsado el nombre abre «Cambiar el orden», donde se arrastra cómodo (todas las filas
    // del mismo alto). Antes se arrastraba la tarjeta entera, que con la imagen grande saltaba de más o de menos
    val dragHint = stringResource(R.string.propuesta15_long_press_hint)
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    // Cada ejercicio en su bloque redondeado (las superseries, juntas y con su barra de color). Aurora: borde fino
    // y, el que toca, borde violeta con «AHORA · 2 DE 5»
    val aurora = com.bestrong.mobile.ui.theme.isAurora
    val cardShape = MaterialTheme.shapes.large
    val cardBorder = when {
        !aurora -> null
        current -> enfoque.action.copy(alpha = CURRENT_BORDER_ALPHA)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Row(
        Modifier.fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = if (nextInSuperset) 0.dp else 6.dp)
            .height(IntrinsicSize.Min)
            .clip(cardShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (cardBorder != null) Modifier.border(1.dp, cardBorder, cardShape) else Modifier),
    ) {
        // Barra lateral de color para las superseries
        Box(Modifier.width(4.dp).fillMaxHeight().background(supersetColor ?: Color.Transparent))
        Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
            // Rediseño Bento: el ejercicio en curso enseña su imagen en grande para ver la técnica de un vistazo
            // (Aurora: una miniatura en su recuadro, como los demás)
            if (current && !aurora) {
                com.bestrong.mobile.ui.components.ExerciseImage(
                    we.exercise,
                    Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp).fillMaxWidth().height(EXERCISE_BANNER_HEIGHT).clip(MaterialTheme.shapes.large),
                )
            }
            Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!current || aurora) com.bestrong.mobile.ui.components.ExerciseThumb(we.exercise, 56.dp, Modifier.padding(end = 12.dp))
                Column(Modifier.weight(1f)) {
                    // El color solo en la barra lateral: el ámbar o el turquesa como texto no se leen sobre fondo claro
                    val kicker = listOfNotNull(
                        stringResource(WR.string.aur_wo_current_kicker, index + 1, count).takeIf { current && aurora },
                        supersetLabel,
                    ).joinToString(" · ")
                    if (kicker.isNotEmpty()) {
                        Text(
                            if (aurora) kicker.kickerCase() else kicker,
                            style = if (aurora) KickerStyle else MaterialTheme.typography.labelSmall,
                            color = if (aurora) woKickerColor() else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        we.exercise.displayName(),
                        style = if (aurora) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                        fontWeight = if (aurora) FontWeight.Bold else FontWeight.ExtraBold,
                        modifier = Modifier
                            .semantics { heading(); stateDescription = dragHint }
                            .pointerInput(count) {
                                detectTapGestures(
                                    onLongPress = {
                                        if (count > 1) {
                                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                            onReorder()
                                        }
                                    },
                                )
                            },
                    )
                    Text(
                        stringResource(R.string.exercise_subtitle_rest, we.exercise.primaryMuscle.label(), we.exercise.equipment.label(), formatDuration(we.restSeconds.toLong())) +
                            lastDoneSuffix(previous),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (ExerciseInfo.instructions(we.exercise.id) != null) {
                    IconButton(onClick = { showInfo = true }) { Icon(Icons.Default.Info, stringResource(R.string.exercise_how_to, we.exercise.displayName())) }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.exercise_options, we.exercise.displayName())) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        // Propuesta 15: lo primero, por si la máquina del que toca está ocupada
                        if (canDoNow) DropdownMenuItem(text = { Text(stringResource(R.string.propuesta15_do_now)) }, onClick = { menu = false; vm.doNow(we.id) })
                        if (count > 1) DropdownMenuItem(text = { Text(stringResource(R.string.propuesta15_title)) }, onClick = { menu = false; onReorder() })
                        if (we.exercise.tracking == TrackingType.WEIGHT_REPS) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.add_warmup)) }, onClick = { menu = false; vm.addWarmup(we.id) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.plates_title)) }, onClick = { menu = false; showPlates = true })
                            if (we.exercise.equipment == Equipment.BARBELL) DropdownMenuItem(text = { Text(stringResource(R.string.exercise_bar)) }, onClick = { menu = false; editBar = true })
                        }
                        if (index < count - 1) DropdownMenuItem(text = { Text(stringResource(R.string.superset_with_next)) }, onClick = { menu = false; vm.linkWithNext(we.id) })
                        if (we.supersetId != null) DropdownMenuItem(text = { Text(stringResource(R.string.superset_remove)) }, onClick = { menu = false; vm.unlinkSuperset(we.id) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.rest_time)) }, onClick = { menu = false; editRest = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.notes)) }, onClick = { menu = false; editNotes = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.pinned_note)) }, onClick = { menu = false; editPinned = true })
                        if (we.exercise.tracking == TrackingType.WEIGHT_REPS) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.weight_increment)) }, onClick = { menu = false; editIncrement = true })
                            DropdownMenuItem(text = { Text(stringResource(R.string.rep_range)) }, onClick = { menu = false; editRange = true })
                            DropdownMenuItem(text = { Text(stringResource(R.string.add_drop_set)) }, onClick = { menu = false; vm.addDropSet(we.id) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.add_back_off)) }, onClick = { menu = false; vm.addBackOff(we.id) })
                        }
                        DropdownMenuItem(text = { Text(stringResource(R.string.tempo)) }, onClick = { menu = false; editTempo = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.exercise_history)) }, onClick = { menu = false; showHistory = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.set_video_record)) }, onClick = { menu = false; recordVideo() })
                        DropdownMenuItem(text = { Text(stringResource(R.string.substitute_title)) }, onClick = { menu = false; substituting = true })
                        val completable = WorkoutEditor.completableCount(we)
                        if (completable > 0) DropdownMenuItem(text = { Text(stringResource(R.string.complete_remaining, completable)) }, onClick = { menu = false; vm.completeRemaining(we.id) })
                        if (index < count - 1) DropdownMenuItem(text = { Text(stringResource(R.string.skip_exercise)) }, onClick = { menu = false; vm.skipExercise(we.id) })
                        if (index > 0) DropdownMenuItem(text = { Text(stringResource(R.string.action_move_up)) }, onClick = { menu = false; vm.moveExercise(index, index - 1) })
                        if (index < count - 1) DropdownMenuItem(text = { Text(stringResource(R.string.action_move_down)) }, onClick = { menu = false; vm.moveExercise(index, index + 1) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.remove_exercise)) }, onClick = { menu = false; vm.removeExercise(we.id) })
                    }
                }
            }
            Tempo.parse(we.tempo)?.let { t ->
                val reps = we.sets.firstOrNull { it.type != SetType.WARMUP }?.reps ?: 10
                Text(
                    stringResource(R.string.tempo_line, t.toString(), t.timeUnderTension(reps)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
            // Barra: discos por lado de la siguiente serie, sin abrir la calculadora
            if (we.exercise.equipment == Equipment.BARBELL && we.exercise.tracking == TrackingType.WEIGHT_REPS) {
                val next = we.sets.firstOrNull { !it.completed }?.weightKg ?: 0.0
                val gym = vm.settings.collectAsStateWithLifecycle().value.gymFor(we.exercise.id)
                if (next > 0) {
                    val load = remember(next, gym, unit) { gym.plateLoad(next, unit) }
                    // Por debajo de la barra no hay «solo la barra» que valga: se avisa en otro color
                    // La barra como la usa la calculadora (en libras, la de 45 lb, no 20 kg = 44,1 lb)
                    val barKg = unit.toKg(com.bestrong.core.training.GymProfile.barIn(unit, gym.barKg) + unit.fromKg(gym.collarKg))
                    val belowBar = next < barKg - 0.01
                    Text(
                        if (belowBar) {
                            stringResource(R.string.plates_below_bar, unit.format(barKg, withUnit = true))
                        } else if (load.perSide.isEmpty()) {
                            stringResource(R.string.plates_inline_bar)
                        } else {
                            stringResource(R.string.plates_inline, load.perSide.joinToString(" + ") { formatWeight(it) }) + if (load.remainder > 0.01) " ≈" else ""
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (belowBar) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        // Alineado con el nombre del ejercicio (a la derecha de su imagen)
                        modifier = Modifier.padding(start = 78.dp, end = 12.dp).minimumInteractiveComponentSize().clickable { showPlates = true },
                    )
                }
            }
            // Mancuernas: si el peso no existe en el gimnasio activo, las más cercanas (por debajo y por encima)
            if (we.exercise.equipment == Equipment.DUMBBELL && we.exercise.tracking == TrackingType.WEIGHT_REPS) {
                val next = we.sets.firstOrNull { !it.completed }?.weightKg ?: 0.0
                val prefsNow = vm.settings.collectAsStateWithLifecycle().value
                val available = prefsNow.activeGym.dumbbellsKg
                // Con «suma de las dos» se muestran como en la fila (el peso se guarda por mancuerna)
                val factor = if (prefsNow.dumbbellTotal) 2 else 1
                if (next > 0 && available.isNotEmpty() && available.none { kotlin.math.abs(it - next) < 0.01 }) {
                    val near = listOfNotNull(available.filter { it < next }.maxOrNull(), available.filter { it > next }.minOrNull())
                    Text(
                        stringResource(R.string.dumbbells_nearest, near.joinToString(" · ") { unit.format(it * factor, withUnit = true) }),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
            MissingEquipmentLine(vm, we) { substituting = true }
            TargetRpeLine(vm, we)
            RepRangeLine(vm, we)
            PlannedRepsLine(we)
            // Nota fija del ejercicio (se guarda para siempre, no solo en este entreno)
            if (pinnedNote.isNotBlank()) {
                Text(
                    "◆ $pinnedNote",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(horizontal = 12.dp).minimumInteractiveComponentSize().clickable { editPinned = true }.spokenAs(pinnedNote),
                )
            }
            if (we.notes.isNotBlank()) {
                Text(we.notes, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp))
            }
            // Sugerencia de sobrecarga progresiva (solo si difiere de lo que hay)
            suggestion?.let { s ->
                val pending = we.sets.filter { !it.completed && it.type != SetType.WARMUP }
                val differs = pending.zip(s.sets).any { (a, b) -> a.weightKg != b.weightKg || a.reps != b.reps || a.durationSec != b.durationSec }
                if (pending.isNotEmpty()) {
                    val first = s.sets.first()
                    val icon = when (s.kind) {
                        SuggestionKind.INCREASE_WEIGHT -> "▲"
                        SuggestionKind.DELOAD -> "▼"
                        else -> "→"
                    }
                    // Con «suma de las dos mancuernas», igual que en las filas
                    val chipFactor = if (we.exercise.equipment == Equipment.DUMBBELL && vm.settings.collectAsStateWithLifecycle().value.dumbbellTotal) 2 else 1
                    AssistChip(
                        onClick = { vm.applySuggestion(we.id, s) },
                        enabled = differs,
                        label = { Text(stringResource(if (differs) R.string.suggestion_apply else R.string.suggestion_applied, icon, describeSet(first, we.exercise, unit, chipFactor), s.reasonText()), maxLines = 3) },
                        // Ya aplicada es un aviso, no un botón apagado: gris legible (el 38 % de serie no llega a 4,5:1)
                        colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val prefs by vm.settings.collectAsStateWithLifecycle()
            val dumbbell = we.exercise.equipment == Equipment.DUMBBELL && we.exercise.tracking == TrackingType.WEIGHT_REPS
            val weightFactor = if (dumbbell && prefs.dumbbellTotal) 2 else 1
            SetHeader(we.exercise.tracking, dumbbell, prefs.dumbbellTotal)
            var normalIndex = 0
            // Mejor 1RM estimado y peso máximo hasta hoy (sin historial no hay récord que batir)
            val bestBefore = vm.bests.collectAsStateWithLifecycle().value[we.exercise.id]?.takeIf { we.exercise.tracking == TrackingType.WEIGHT_REPS }
            // Para la pista «N reps = récord»: lo que ya batiste hoy también cuenta
            val doneToday = vm.workout.collectAsStateWithLifecycle().value?.exercises.orEmpty().filter { it.exercise.id == we.exercise.id }.flatMap { it.completedSets }
            val bestNow = bestBefore?.let { b -> maxOf(b.first, doneToday.filter { it.countsForRecords }.maxOfOrNull { it.estimatedOneRepMax } ?: 0.0) }
            val firstPendingId = we.sets.firstOrNull { !it.completed && it.countsForRecords }?.id
            // La serie que toca en el ejercicio en curso (Aurora la marca con borde violeta)
            val nextPendingId = we.sets.firstOrNull { !it.completed }?.id
            val pausedAt = vm.workout.collectAsStateWithLifecycle().value?.pausedAtEpochMs
            we.sets.forEachIndexed { i, set ->
                val displayIndex = if (set.type == SetType.NORMAL) normalIndex++ else -1
                key(set.id) {
                    // En pausa, el cronómetro del cardio se queda parado donde se paró
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalPausedAt provides pausedAt,
                        LocalSetHighlighted provides (current && set.id == nextPendingId),
                    ) {
                        SetRow(
                            index = displayIndex,
                            set = set,
                            previous = WorkoutEditor.previousMatch(we.sets, i, previous),
                            tracking = we.exercise.tracking,
                            pace = com.bestrong.core.util.PaceStyle.of(we.exercise.id),
                            onWeightKg = { vm.updateSet(we.id, set.id, weightKg = it) },
                            onReps = { vm.updateSet(we.id, set.id, reps = it) },
                            onDuration = { vm.updateSet(we.id, set.id, duration = it) },
                            onToggle = { vm.toggleSet(we.id, set.id) },
                            onType = { vm.setType(we.id, set.id, it) },
                            onRpe = { vm.setRpe(we.id, set.id, it) },
                            onDelete = { vm.removeSet(we.id, set.id) },
                            unilateral = we.exercise.unilateral,
                            onRepsRight = { vm.updateSetFields(we.id, set.id) { s -> s.copy(repsRight = it) } },
                            onDistance = { vm.updateSetFields(we.id, set.id) { s -> s.copy(distanceM = it) } },
                            onStartTimer = { if (we.exercise.tracking == TrackingType.CARDIO) vm.startCardio(we.id, set.id) else vm.startTimedSet() },
                            onNote = { vm.updateSetFields(we.id, set.id) { s -> s.copy(note = it) } },
                            onAssisted = { vm.updateSetFields(we.id, set.id) { s -> s.copy(assisted = it) } },
                            followingCount = WorkoutEditor.followingCount(we, set.id),
                            onCopyFollowing = { vm.copyToFollowing(we.id, set.id) },
                            onDuplicate = { vm.duplicateSet(we.id, set.id) },
                            onStepWeight = { vm.stepWeight(we.id, set.id, it) },
                            onStepReps = { vm.stepReps(we.id, set.id, it) },
                            weightFactor = weightFactor,
                            stepKg = stepKg,
                            isRecord = bestBefore != null && set.completed && set.countsForRecords &&
                                (set.estimatedOneRepMax > bestBefore.first + 1e-6 || set.weightKg > bestBefore.second + 1e-6),
                        )
                    }
                    // En la siguiente serie: cuántas reps con ese peso serían récord
                    if (set.id == firstPendingId && bestNow != null) RecordHint(set, bestNow, weightFactor)
                }
            }
            AddSetButton(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) { vm.addSet(we.id) }
        }
    }

    if (editRest) {
        var restPick by remember(we.id) { mutableIntStateOf(we.restSeconds) }
        AlertDialog(
            onDismissRequest = { editRest = false },
            title = { Text(stringResource(R.string.rest)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    // Ajuste fino de 15 en 15 s (p. ej. 1:45); los atajos se aplican con un toque
                    RestStepper(restPick, { restPick = it })
                    // Opciones excluyentes: TalkBack dice cuál está elegida y «3 de 10»
                    Column(Modifier.selectableGroup()) {
                        REST_PRESETS.forEach { s ->
                            ListItem(
                                headlineContent = { Text(if (s == 0) stringResource(R.string.no_rest) else formatDuration(s.toLong())) },
                                modifier = Modifier.selectable(selected = s == restPick, role = Role.RadioButton) { vm.setRestSeconds(we.id, s); editRest = false },
                                trailingContent = { if (s == restPick) Icon(Icons.Default.Check, null) },
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { vm.setRestSeconds(we.id, restPick); editRest = false }) { Text(stringResource(R.string.action_apply)) } },
            dismissButton = { TextButton(onClick = { editRest = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (editTempo) {
        var tempo by rememberSaveable { mutableStateOf(we.tempo.orEmpty()) }
        val valid = tempo.isBlank() || Tempo.parse(tempo) != null
        AlertDialog(
            onDismissRequest = { editTempo = false },
            title = { Text(stringResource(R.string.tempo)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.tempo_help), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        tempo,
                        { tempo = it },
                        singleLine = true,
                        isError = !valid,
                        placeholder = { Text("3-1-1-0") },
                        supportingText = { if (!valid) Text(stringResource(R.string.tempo_invalid)) },
                    )
                }
            },
            confirmButton = { Button(onClick = { vm.setTempo(we.id, tempo); editTempo = false }, enabled = valid) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { editTempo = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (editNotes) {
        var notes by rememberSaveable { mutableStateOf(we.notes) }
        AlertDialog(
            onDismissRequest = { editNotes = false },
            title = { Text(stringResource(R.string.notes)) },
            text = { OutlinedTextField(notes, { notes = it }, minLines = 3) },
            confirmButton = { Button(onClick = { vm.setExerciseNotes(we.id, notes); editNotes = false }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { editNotes = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (editIncrement) {
        val custom = vm.settings.collectAsStateWithLifecycle().value.exerciseIncrementKg[we.exercise.id]
        AlertDialog(
            onDismissRequest = { editIncrement = false },
            title = { Text(stringResource(R.string.weight_increment)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.weight_increment_hint), style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = custom == null,
                            onClick = { vm.setIncrement(we.exercise.id, null); editIncrement = false },
                            label = { Text(stringResource(R.string.weight_increment_default, unit.formatStep(unit.stepKg()))) },
                        )
                        unit.incrementChoices().forEach { value ->
                            val kg = unit.toKg(value)
                            FilterChip(
                                selected = custom != null && kotlin.math.abs(custom - kg) < 1e-6,
                                onClick = { vm.setIncrement(we.exercise.id, kg); editIncrement = false },
                                label = { Text(unit.formatStep(kg)) },
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { editIncrement = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
    if (editPinned) {
        var note by rememberSaveable { mutableStateOf(pinnedNote) }
        AlertDialog(
            onDismissRequest = { editPinned = false },
            title = { Text(stringResource(R.string.pinned_note)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.pinned_note_hint), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(note, { note = it }, minLines = 2)
                }
            },
            confirmButton = { Button(onClick = { vm.savePinnedNote(we.exercise.id, note); editPinned = false }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { editPinned = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(we.exercise.displayName()) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ExerciseInfo.instructions(we.exercise.id, uiLanguage()).orEmpty())
                    Text(
                        stringResource(R.string.primary_muscle, we.exercise.primaryMuscle.label()) +
                            (we.exercise.secondaryMuscles.takeIf { it.isNotEmpty() }?.map { it.label() }?.joinToString()?.let { stringResource(R.string.secondary_muscles, it) } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
    if (showPlates) {
        val target = we.sets.firstOrNull { !it.completed }?.weightKg ?: we.sets.lastOrNull()?.weightKg ?: 0.0
        // «Usar este peso» lo pone en la siguiente serie pendiente (y en las siguientes iguales)
        val pending = we.sets.firstOrNull { !it.completed }
        PlateCalculatorDialog(
            initialKg = target,
            gym = vm.settings.collectAsStateWithLifecycle().value.gymFor(we.exercise.id),
            onApply = pending?.let { set -> { kg: Double -> vm.updateSet(we.id, set.id, weightKg = kg) } },
            onDismiss = { showPlates = false },
        )
    }
}

/** «🎯 RPE objetivo 8 en las series efectivas · ≈ 72,5 kg para 8 reps» (el peso, con historial; tocarlo lo aplica a las series pendientes, cada una con sus reps). */
@Composable
private fun TargetRpeLine(vm: ActiveWorkoutViewModel, we: com.bestrong.core.model.WorkoutExercise) {
    val rpe = we.targetRpe?.takeIf { we.exercise.tracking == com.bestrong.core.model.TrackingType.WEIGHT_REPS } ?: return
    val unit = LocalWeightUnit.current
    val e1rms by vm.recentOneRepMax.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val e1rm = e1rms[we.exercise.id]
    val load = remember(we.sets, rpe, e1rm, settings) { targetRpeLoad(we, e1rm, settings) }
    // Solo se puede aplicar si queda alguna serie normal por hacer
    val pending = we.sets.any { !it.completed && it.type == SetType.NORMAL }
    // Con «suma de las dos mancuernas», igual que en las filas
    val factor = if (we.exercise.equipment == Equipment.DUMBBELL && settings.dumbbellTotal) 2 else 1
    val hint = load?.let { (kg, reps) -> " · " + stringResource(R.string.target_rpe_hint, unit.format(kg * factor, withUnit = true), reps) }.orEmpty()
    Text(
        // Como el RPE de las series («@8.5»)
        stringResource(R.string.target_rpe_line, com.bestrong.core.util.formatRpe(rpe)) + hint,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
        // Tocar pone ese peso en las series pendientes
        modifier = Modifier.padding(horizontal = 12.dp)
            .then(if (load != null && pending) Modifier.minimumInteractiveComponentSize().clickable(onClickLabel = stringResource(R.string.plates_use_weight)) { vm.applyRpeLoads(we.id) } else Modifier),
    )
}

/** «Plan de la rutina: 5 reps» (o «5-8» si cambian por serie): lo que «la próxima vez» compara con lo hecho. */
@Composable
private fun PlannedRepsLine(we: com.bestrong.core.model.WorkoutExercise) {
    val planned = we.sets.filter { it.type != SetType.WARMUP }.mapNotNull { it.targetReps }
    if (planned.isEmpty() || we.exercise.tracking != com.bestrong.core.model.TrackingType.WEIGHT_REPS) return
    val text = if (planned.min() == planned.max()) "${planned.min()}" else "${planned.min()}-${planned.max()}"
    Text(
        stringResource(R.string.planned_reps_line, text),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp),
    )
}

/** Diálogo para cambiar de gimnasio a mitad de entreno (de hotel, de casa…); devuelve cómo abrirlo. */
@Composable
private fun gymSwitch(vm: ActiveWorkoutViewModel): () -> Unit {
    var open by remember { mutableStateOf(false) }
    if (open) {
        val settings by vm.settings.collectAsStateWithLifecycle()
        com.bestrong.mobile.ui.components.GymPickerDialog(settings.gyms, settings.activeGym.id, vm::setActiveGym) { open = false }
    }
    return { open = true }
}

/** «Press banca: RPE 8.5 de media (objetivo 8)»: más duro en rojo, en el objetivo en verde. */
@Composable
internal fun RpeVsTargetLines(w: com.bestrong.core.model.Workout) {
    val items = remember(w) { com.bestrong.core.stats.RpeTarget.vsTarget(w) }
    if (items.isEmpty()) return
    Text(stringResource(R.string.summary_rpe_title), fontWeight = FontWeight.Bold)
    items.forEach { r ->
        Text(
            stringResource(
                R.string.summary_rpe_line,
                ExerciseLibrary.byId(r.exerciseId)?.displayName() ?: r.exerciseName,
                com.bestrong.core.util.formatRpe(Math.round(r.averageRpe * 10) / 10.0),
                com.bestrong.core.util.formatRpe(r.targetRpe),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = when (r.direction) {
                1 -> MaterialTheme.colorScheme.error
                0 -> statusColors.good
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/** «Frente a la última vez»: volumen con peso, reps sin peso y tiempo en los de tiempo (como el historial y el reloj). */
@Composable
internal fun SummaryComparisons(summary: FinishedSummary, withTitle: Boolean = true) {
    val unit = LocalWeightUnit.current
    val kinds = summary.workout.exercises.associate { it.exercise.id to com.bestrong.core.util.ComparisonKind.of(it.exercise.tracking) }
    val shown = summary.comparisons.filter { kinds[it.exerciseId] != com.bestrong.core.util.ComparisonKind.NONE }
    if (shown.isEmpty()) return
    if (withTitle) Text(stringResource(R.string.summary_vs_last), fontWeight = FontWeight.Bold)
    shown.take(5).forEach { c ->
        val (up, text) = when (kinds[c.exerciseId]) {
            com.bestrong.core.util.ComparisonKind.REPS -> (c.repsDelta > 0) to stringResource(R.string.history_vs_previous_reps_short, com.bestrong.core.util.signedCount(c.repsDelta))
            com.bestrong.core.util.ComparisonKind.TIME -> (c.durationDelta > 0) to com.bestrong.core.util.signedDuration(c.durationDelta)
            com.bestrong.core.util.ComparisonKind.DISTANCE -> com.bestrong.core.util.distanceComparison(c).let { (d, t) -> (d > 0) to t }
            else -> (c.best1rmDelta > 0.01 || (c.best1rmDelta >= -0.01 && c.volumeDelta > 0)) to
                (if (c.volumeDelta >= 0) "+" else "−") + unit.formatVolume(kotlin.math.abs(c.volumeDelta))
        }
        Text(
            stringResource(R.string.summary_vs_line, ExerciseLibrary.byId(c.exerciseId)?.displayName() ?: c.exerciseName, text),
            style = MaterialTheme.typography.bodySmall,
            color = if (up) statusColors.good else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** «Press banca · 80 kg × 8»: la siguiente serie por hacer, para la barra de descanso. */
@Composable
private fun nextSetLabel(w: com.bestrong.core.model.Workout, dumbbellTotal: Boolean): String? {
    val unit = LocalWeightUnit.current
    val next = WorkoutEditor.upcomingSet(w)
    val ex = next?.let { (i, _) -> w.exercises.getOrNull(i)?.exercise }
    // Con «suma de las dos mancuernas», el peso del par (como en la fila de la serie)
    val factor = if (dumbbellTotal && ex?.equipment == Equipment.DUMBBELL) 2 else 1
    return if (next == null || ex == null) null else ex.displayName() + " · " + describeSet(next.second, ex, unit, factor)
}

/** « · hace 12 d»: cuánto hace de la última vez (tras un parón se empieza más ligero); vacío si fue hoy o no consta. */
@Composable
private fun lastDoneSuffix(previous: List<WorkoutSet>): String {
    val days = remember(previous) {
        previous.firstNotNullOfOrNull { it.completedAtEpochMs }?.let { ms ->
            val zone = java.time.ZoneId.systemDefault()
            java.time.temporal.ChronoUnit.DAYS.between(java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate(), java.time.LocalDate.now(zone))
        }
    }
    return if (days != null && days > 0) " · " + stringResource(R.string.muscle_days_ago, days.toInt()) else ""
}

/** Ejercicios con series sin marcar («Press banca · 2/3»), para ir a ellos antes de terminar. */
@Composable
private fun PendingExercises(w: Workout, onJump: (Int) -> Unit) {
    w.exercises.withIndex().filter { (_, we) -> we.sets.any { !it.completed } }.take(MAX_PENDING_SHOWN).forEach { (i, we) ->
        TextButton(onClick = { onJump(i) }) {
            Text("${we.exercise.displayName()} · ${we.sets.count { it.completed }}/${we.sets.size}", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private const val MAX_PENDING_SHOWN = 5

/** Ejercicio terminado, plegado en una línea (en verde): ✓, nombre, la mejor serie y cuántas; tocar lo despliega. */
@Composable
private fun DoneExerciseRow(we: WorkoutExercise, onOpen: () -> Unit) {
    val unit = LocalWeightUnit.current
    val best = we.completedSets.maxByOrNull { it.estimatedOneRepMax }
    val aurora = com.bestrong.mobile.ui.theme.isAurora
    val shape = MaterialTheme.shapes.large
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(shape)
            .background(if (aurora) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer)
            .then(if (aurora) Modifier.border(1.dp, enfoque.done.copy(alpha = DONE_BORDER_ALPHA), shape) else Modifier)
            .clickable(onClickLabel = stringResource(R.string.exercise_show_sets), onClick = onOpen)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (aurora) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(enfoque.done), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onTertiary)
            }
        } else {
            com.bestrong.mobile.ui.components.ExerciseThumb(we.exercise, 40.dp, enlargeOnTap = false)
        }
        Column(Modifier.weight(1f)) {
            Text(we.exercise.displayName(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            best?.let {
                Text(
                    describeSet(it, we.exercise, unit, com.bestrong.mobile.ui.components.pairFactor(we.exercise)),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (aurora) enfoque.done else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        com.bestrong.mobile.ui.components.MetaPill("✓ ${we.sets.size}/${we.sets.size}", Modifier.spokenAs(stringResource(R.string.achievements_count, we.sets.size, we.sets.size)))
        if (aurora) Icon(Icons.Default.KeyboardArrowDown, null, tint = enfoque.done)
    }
}

/** Opacidad del borde verde de un ejercicio terminado (Aurora). */
private const val DONE_BORDER_ALPHA = 0.35f

/** 2 con «suma de las dos mancuernas» en un ejercicio con mancuernas (como en las filas); si no, 1. */
private fun pairFactor(exercise: com.bestrong.core.model.Exercise?, dumbbellTotal: Boolean): Int =
    if (dumbbellTotal && exercise?.equipment == Equipment.DUMBBELL) 2 else 1

/** Alto de la imagen grande del ejercicio en curso. */
private val EXERCISE_BANNER_HEIGHT = 168.dp

/** Opacidad del borde violeta del ejercicio en curso (Aurora). */
private const val CURRENT_BORDER_ALPHA = 0.7f

/** «+ Añadir serie»: recuadro discontinuo a todo el ancho, bajo las series. */
@Composable
private fun AddSetButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
            .dashedBorder(MaterialTheme.colorScheme.outline, 16.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.add_set), color = woKickerColor(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** Series que se apuntan con un toque desde la barra de abajo (las de tiempo llevan su cronómetro). */
private val ONE_TAP_TRACKING = setOf(TrackingType.WEIGHT_REPS, TrackingType.REPS_ONLY)

/**
 * Barra de abajo con la serie que toca («Hecha · Press banca · 80 kg × 8»): se completa con un toque y la vibración
 * de confirmación, sin buscarla en la lista; abajo, donde llega el pulgar con el móvil en una mano o desplegado.
 */
@Composable
private fun NextSetBar(label: String, onDone: () -> Unit) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val done = stringResource(R.string.enf_wo_done)
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .heightIn(min = 64.dp)
            .shadow(NEXT_BAR_GLOW, RoundedCornerShape(22.dp), ambientColor = enfoque.action, spotColor = enfoque.action)
            .clip(RoundedCornerShape(22.dp))
            .background(enfoque.action)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = done) {
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                onDone()
            }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Default.Check, null, tint = enfoque.onAction)
        Text(done, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = enfoque.onAction)
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = enfoque.onAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Resplandor violeta bajo la barra «Hecha». */
private val NEXT_BAR_GLOW = 16.dp

/** Series hechas tras las que el consejo de deslizar se da por aprendido. */
private const val SWIPE_TIP_SETS = 3
