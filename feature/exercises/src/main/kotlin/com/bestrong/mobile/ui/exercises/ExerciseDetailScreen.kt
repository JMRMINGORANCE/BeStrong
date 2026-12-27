package com.bestrong.mobile.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.model.SetType
import com.bestrong.core.model.TrackingType
import com.bestrong.core.stats.RecordType
import com.bestrong.core.util.formatVolume
import com.bestrong.mobile.feature.exercises.R as LibR
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.BarChart
import com.bestrong.mobile.ui.components.ChartPoint
import com.bestrong.mobile.ui.components.LineChart
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.SectionHeader
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.formatShortDate
import com.bestrong.mobile.ui.components.reasonText
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.kickerCase
import com.bestrong.mobile.ui.workout.describeSet

@Composable
fun ExerciseDetailScreen(vm: ExercisesViewModel, exerciseId: String, onBack: (() -> Unit)?, onDeleted: () -> Unit = { onBack?.invoke() }) {
    var includeVariants by rememberSaveable(exerciseId) { mutableStateOf(false) }
    val flow = remember(exerciseId, includeVariants) { vm.detail(exerciseId, includeVariants) }
    val state by flow.collectAsStateWithLifecycle()
    // Al cambiar «incluir variantes» se sigue enseñando la ficha anterior mientras carga: sin ese hueco,
    // la métrica elegida, el scroll y una nota sin guardar no se pierden
    val last = remember(exerciseId) { java.util.concurrent.atomic.AtomicReference<ExerciseDetailState?>(null) }
    val s = state ?: last.get() ?: return
    last.set(s)
    val f = vm.weightFactor(s.exercise)
    var chosenMetric by rememberSaveable { mutableIntStateOf(0) }
    // Historia (0), Técnica (1) o Récords (2)
    var section by rememberSaveable(exerciseId) { mutableIntStateOf(0) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (editing) {
        ExerciseFormDialog(initial = s.exercise, onDismiss = { editing = false }, nameTaken = { vm.nameTaken(it, exceptId = s.exercise.id) }, onSave = { vm.updateCustom(it); editing = false })
    }
    if (confirmDelete) {
        val used = remember { vm.routinesUsing(s.exercise.id) }
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_exercise_q, s.exercise.name)) },
            text = { Text(if (used > 0) stringResource(R.string.delete_exercise_used, used) else stringResource(R.string.delete_exercise_body)) },
            confirmButton = { Button(onClick = { confirmDelete = false; vm.deleteCustom(s.exercise.id); onDeleted() }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(vm, s, onBack, onEdit = { editing = true }, onDelete = { confirmDelete = true })
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // La imagen del ejercicio arriba del todo, en todas las secciones; debajo el nombre y sus datos
            item { ExerciseMediaSection(vm, s.exercise) }
            item { ExerciseTitleBlock(s.exercise) }
            item { ExerciseHeaderSegments(section) { section = it } }
            when (section) {
                SECTION_TECHNIQUE -> techniqueItems(vm, s)
                SECTION_RECORDS -> recordsItems(vm, s, f)
                else -> historyItems(vm, s, f, includeVariants, { includeVariants = !includeVariants }, chosenMetric) { chosenMetric = it }
            }
        }
    }
}

/** Cabecera de la ficha: atrás a la izquierda; a la derecha, favorito y el menú (exportar, ocultar, editar, borrar). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailTopBar(vm: ExercisesViewModel, s: ExerciseDetailState, onBack: (() -> Unit)?, onEdit: () -> Unit, onDelete: () -> Unit) {
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val favorite = s.exercise.id in favorites
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(TopAppBarDefaults.windowInsets).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        onBack?.let { SquareIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back), it) }
        Box(Modifier.weight(1f))
        SquareIconButton(
            if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
            stringResource(if (favorite) R.string.favorite_remove else R.string.favorite_add, s.exercise.displayName()),
            { vm.toggleFavorite(s.exercise.id) },
            highlighted = favorite,
        )
        DetailMenu(vm, s, onEdit, onDelete)
    }
}

/** «Más opciones»: exportar el historial (si lo hay), ocultar o mostrar y, si es propio, editar y borrar. */
@Composable
private fun DetailMenu(vm: ExercisesViewModel, s: ExerciseDetailState, onEdit: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val hidden by vm.hidden.collectAsStateWithLifecycle()
    val isHidden = s.exercise.id in hidden
    val export = rememberExportLauncher(vm, s.exercise)
    Box {
        SquareIconButton(Icons.Default.MoreVert, stringResource(R.string.more_options), { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (s.recentSessions.isNotEmpty()) {
                MenuItem(Icons.Default.FileDownload, stringResource(R.string.export_exercise_csv)) { open = false; export() }
            }
            MenuItem(
                if (isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                stringResource(if (isHidden) R.string.exercise_unhide else R.string.exercise_hide),
            ) { open = false; vm.toggleHidden(s.exercise.id) }
            if (s.exercise.isCustom) {
                MenuItem(Icons.Default.Edit, stringResource(R.string.edit_exercise)) { open = false; onEdit() }
                MenuItem(Icons.Default.Delete, stringResource(R.string.delete_exercise)) { open = false; onDelete() }
            }
        }
    }
}

@Composable
private fun MenuItem(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text) }, onClick = onClick, leadingIcon = { Icon(icon, null) })
}

/** Historia, Técnica y Récords: los segmentos de la ficha. */
@Composable
internal fun ExerciseHeaderSegments(selected: Int, onSelect: (Int) -> Unit) {
    com.bestrong.mobile.ui.components.EnfoqueSegments(
        listOf(stringResource(R.string.enf_lib_history), stringResource(R.string.enf_lib_technique), stringResource(R.string.enf_lib_records)),
        selected,
        onSelect,
    )
}

/** Técnica: cómo se hace, la nota fija, fotos y vídeos (los de las series del entreno y los propios) y el rango de reps. */
private fun LazyListScope.techniqueItems(vm: ExercisesViewModel, s: ExerciseDetailState) {
    item { ExerciseAbout(s.exercise) }
    item { DetailPanel { TechniqueSection(vm, s.exercise) } }
    if (s.exercise.tracking == TrackingType.WEIGHT_REPS) item { RepRangeCard(vm, s.exercise.id) }
}

/** Sin datos aún: el icono de gráfica y qué hacer. */
@Composable
private fun NoData() {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.AutoMirrored.Filled.ShowChart, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.no_data_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.no_data_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Récords: el bloque ámbar con todos, lo que toca la próxima vez, cargas por RPE, cardio, curva de fuerza y objetivo. */
private fun LazyListScope.recordsItems(vm: ExercisesViewModel, s: ExerciseDetailState, f: Int) {
    if (s.progress.isEmpty()) {
        item { NoData() }
    } else {
        item { RecordsBlock(s.records, f, RecordType.entries, stringResource(R.string.personal_records)) }
        s.nextTarget?.let { t -> item { NextTargetCard(vm, s, t) } }
        if (s.exercise.tracking == TrackingType.WEIGHT_REPS) item { RpeLoadCard(vm, s.exercise, s.recentOneRepMax) }
        s.cardioBests?.let { b -> item { CardioBestsCard(s.exercise, b) } }
        if (s.strengthCurve.size >= 2) item { StrengthCurveCard(s, f) }
    }
    if (com.bestrong.core.stats.ExerciseGoals.supports(s.exercise.tracking)) item { ExerciseGoalCard(vm, s) }
}

/**
 * Historia: variantes, la tarjeta de progreso (cifra grande y gráfica), RPE, estancamiento, la línea de tiempo,
 * las sesiones recientes y, al final, el bloque ámbar con los récords.
 */
@Suppress("LongParameterList")
private fun LazyListScope.historyItems(
    vm: ExercisesViewModel,
    s: ExerciseDetailState,
    f: Int,
    includeVariants: Boolean,
    onToggleVariants: () -> Unit,
    chosenMetric: Int,
    onMetric: (Int) -> Unit,
) {
    if (s.variants.size > 1) item { VariantsChip(s, includeVariants, onToggleVariants) }
    if (s.progress.isEmpty()) {
        item { NoData() }
        return
    }
    val tracking = s.exercise.tracking
    item {
        if (tracking in TIMED_TRACKING) {
            DetailPanel { CardioProgressChart(s.progress, timeOnly = tracking == TrackingType.DURATION) }
        } else {
            ProgressCard(s, f, if (tracking == TrackingType.REPS_ONLY) METRIC_REPS else chosenMetric, showMetrics = tracking != TrackingType.REPS_ONLY, onMetric)
        }
    }
    if (s.rpeTrend.size >= RPE_MIN_SESSIONS) item { RpeTrendCard(s.rpeTrend) }
    if (tracking == TrackingType.WEIGHT_REPS) item { PlateauHint(vm, s.exercise.id, s.progress) }
    // Historia del ejercicio: hitos en una línea de tiempo (propuesta 03)
    item { ExerciseTimelineSection(vm, s.exercise, f) }
    item { LibSectionTitle(stringResource(LibR.string.aur_lib_recent_sessions)) }
    items(s.recentSessions, key = { it.id }) { w -> SessionCard(w, s.exercise, s.sessionNotes[w.id], f) }
    item {
        RecordsBlock(s.records, f, listOf(RecordType.HEAVIEST_WEIGHT, RecordType.MOST_REPS, RecordType.BEST_SET_VOLUME), stringResource(LibR.string.aur_lib_your_records))
    }
}

/** Variantes enlazadas: historial y récords juntos o por separado. */
@Composable
private fun VariantsChip(s: ExerciseDetailState, includeVariants: Boolean, onToggle: () -> Unit) {
    val names = s.variants.filter { it.id != s.exercise.id }.map { it.displayName() }.joinToString()
    val desc = stringResource(R.string.include_variants_desc, names)
    Box(Modifier.semantics(mergeDescendants = true) { stateDescription = desc }) {
        LibChip(stringResource(R.string.include_variants, s.variants.size - 1), includeVariants, onToggle, icon = if (includeVariants) Icons.Default.Check else null)
    }
}

/**
 * Tarjeta de progreso de la Historia: qué se mide (1RM estimado por defecto), la última cifra en grande, el cambio
 * en verde, la gráfica de área y el selector de métrica.
 */
@Composable
private fun ProgressCard(s: ExerciseDetailState, f: Int, metric: Int, showMetrics: Boolean, onMetric: (Int) -> Unit) {
    val unit = LocalWeightUnit.current
    val labels = listOf(
        stringResource(R.string.metric_1rm),
        stringResource(R.string.metric_max_weight),
        stringResource(R.string.metric_volume),
        stringResource(R.string.metric_reps),
    )
    // Sin series que cuenten (asistidas, negativas) no hay 1RM, peso ni reps de ese día: no se pinta un 0
    val points = progressPoints(s, f, metric)
    // Peso en tu unidad, volumen con su unidad y las reps tal cual
    val formatter: (Double) -> String = when (metric) {
        2 -> { v -> unit.formatVolume(v) }
        3 -> { v -> v.toInt().toString() }
        else -> { v -> unit.format(v, withUnit = true) }
    }
    LibCard(spacing = 12.dp) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                (if (metric == 0) stringResource(R.string.enf_lib_e1rm) else labels[metric]).kickerCase(),
                Modifier.weight(1f).padding(top = 6.dp),
                style = KickerStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChangePill(points, if (metric < 2) { v -> unit.format(v, withUnit = true) } else formatter)
        }
        points.lastOrNull()?.let { p -> MetricFigure(p.value, metric) }
        AreaChart(points, chartSpoken(points, formatter), formatter, Modifier.fillMaxWidth())
        if (showMetrics) MetricChips(labels, metric, onMetric)
    }
}

/** Los puntos de la métrica elegida (sin series que cuenten no hay 1RM, peso ni reps de ese día: no se pinta un 0). */
private fun progressPoints(s: ExerciseDetailState, f: Int, metric: Int): List<ChartPoint> = s.progress.filter { p ->
    when (metric) { 0 -> p.bestOneRepMax > 0; 1 -> p.heaviestWeight > 0; 2 -> true; else -> p.bestReps > 0 }
}.takeLast(30).map { p ->
    // Peso con mancuernas como total del par, como en las series; el volumen, como en el resto de la app
    ChartPoint(formatShortDate(p.dateEpochMs), when (metric) { 0 -> p.bestOneRepMax * f; 1 -> p.heaviestWeight * f; 2 -> p.volume; else -> p.bestReps.toDouble() })
}

/** La última cifra de la métrica en grande, con su unidad. */
@Composable
private fun MetricFigure(value: Double, metric: Int) {
    val unit = LocalWeightUnit.current
    when (metric) {
        2 -> BigFigure(unit.formatVolume(value), null)
        3 -> BigFigure(value.toInt().toString(), stringResource(R.string.reps_short))
        else -> BigFigure(unit.format(value), unit.label)
    }
}

/** «La próxima vez»: series y carga que tocan, con el porqué. */
@Composable
private fun NextTargetCard(vm: ExercisesViewModel, s: ExerciseDetailState, t: com.bestrong.core.training.ProgressionSuggestion) {
    val unit = LocalWeightUnit.current
    val work = t.sets.firstOrNull { it.type != SetType.WARMUP } ?: t.sets.first()
    DetailPanel(contentPadding = 18.dp) {
        SectionHeader(stringResource(R.string.next_target))
        Text(
            t.sets.count { it.type != SetType.WARMUP }.let { n -> pluralStringResource(R.plurals.next_target_line, n, n, describeSet(work, s.exercise, unit, vm.weightFactor(s.exercise))) },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            fontFamily = com.bestrong.mobile.ui.theme.FigureFont,
        )
        Text(t.reasonText(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Curva de fuerza (mejor peso por reps) y las marcas por repeticiones (1RM, 3RM, 5RM…). */
@Composable
private fun StrengthCurveCard(s: ExerciseDetailState, f: Int) {
    val unit = LocalWeightUnit.current
    DetailPanel(contentPadding = 18.dp) {
        SectionHeader(stringResource(R.string.strength_curve))
        Text(stringResource(R.string.strength_curve_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val repsLabel = stringResource(R.string.reps_short)
        BarChart(
            s.strengthCurve.map { (reps, kg) -> ChartPoint("$reps $repsLabel", unit.fromKg(kg * f)) },
            describe = { "${it.label}: ${unit.format(unit.toKg(it.value), withUnit = true)}" },
        )
        // N RM = lo más pesado movido al menos N veces (100 kg × 6 también vale como 5RM)
        val repMaxes = REP_MAXES.mapNotNull { r -> s.strengthCurve.filterKeys { it >= r }.values.maxOrNull()?.let { r to it } }
        if (repMaxes.isNotEmpty()) {
            Text(
                repMaxes.map { (r, kg) -> stringResource(R.string.rep_max, r, unit.format(kg * f, withUnit = true)) }.joinToString("  ·  "),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private val REP_MAXES = listOf(1, 3, 5, 8, 10, 12)

/** Lanzador para exportar a CSV el historial de este ejercicio (para una hoja de cálculo o el entrenador). */
@Composable
private fun rememberExportLauncher(vm: ExercisesViewModel, exercise: com.bestrong.core.model.Exercise): () -> Unit {
    val context = androidx.compose.ui.platform.LocalContext.current
    val done = stringResource(R.string.export_done)
    val failed = stringResource(R.string.export_failed)
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            vm.exportExerciseCsv(uri, exercise.id) { ok -> android.widget.Toast.makeText(context, if (ok) done else failed, android.widget.Toast.LENGTH_SHORT).show() }
        }
    }
    // Nombre en el idioma de la app y sin tildes («Elevación lateral» → elevacion-lateral)
    val plain = java.text.Normalizer.normalize(exercise.displayName(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    val fileName = "bestrong-" + plain.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { exercise.id } + ".csv"
    return { launcher.launch(fileName) }
}

private const val RPE_MIN_SESSIONS = 3

/** Índice de la gráfica de reps en el selector (1RM, peso, volumen, reps). */
private const val METRIC_REPS = 3

/** RPE medio de las últimas sesiones y aviso si cuesta más sin progresar (fatiga). */
@Composable
private fun RpeTrendCard(trend: List<Triple<Long, Double, Double>>) {
    val rising = remember(trend) { com.bestrong.core.stats.Strength.effortRising(trend) }
    DetailPanel(contentPadding = 0.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.rpe_trend_title), fontWeight = FontWeight.SemiBold)
            LineChart(
                trend.takeLast(20).map { (date, rpe, _) -> ChartPoint(formatShortDate(date), rpe) },
                Modifier.fillMaxWidth(),
                height = 120.dp,
                valueFormatter = { "%.1f".format(it) },
            )
            if (rising) Text(stringResource(R.string.rpe_trend_rising), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Rango de repeticiones del ejercicio sin tener que estar entrenando (lo usa la progresión). */
@Composable
private fun RepRangeCard(vm: ExercisesViewModel, exerciseId: String) {
    val ranges by vm.repRanges.collectAsStateWithLifecycle()
    DetailPanel(contentPadding = 0.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.rep_range), fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.rep_range_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            com.bestrong.mobile.ui.components.RepRangeChips(ranges[exerciseId]) { vm.setRepRange(exerciseId, it) }
        }
    }
}

/** Reps y RPE de la tabla de cargas: fuerza, hipertrofia y resistencia, de 7 (3 en recámara) al fallo. */
private val RPE_TABLE_REPS = listOf(3, 5, 8, 10, 12)
private val RPE_TABLE_RPES = listOf(7.0, 8.0, 9.0, 10.0)

/**
 * «Cargas por RPE»: qué peso usar para N reps a un RPE, con el 1RM estimado reciente (el mismo del entreno,
 * con las reps en recámara del RPE). Redondeado al material del gimnasio o al incremento del ejercicio.
 */
@Composable
private fun RpeLoadCard(vm: ExercisesViewModel, exercise: com.bestrong.core.model.Exercise, oneRepMaxKg: Double?) {
    val e1rm = oneRepMaxKg ?: return
    val unit = LocalWeightUnit.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    // Mancuernas como en las filas («suma de las dos» si está activado)
    val factor = if (settings.dumbbellTotal && exercise.equipment == com.bestrong.core.model.Equipment.DUMBBELL) 2 else 1
    fun load(reps: Int, rpe: Double): String = unit.format(vm.roundLoad(exercise, com.bestrong.core.stats.RpeLoad.weightFor(e1rm, reps, rpe), settings) * factor)
    DetailPanel(contentPadding = 0.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionHeader(stringResource(R.string.rpe_table_title))
            Text(stringResource(R.string.rpe_table_hint, unit.format(e1rm * factor, withUnit = true)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.reps_short), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                RPE_TABLE_RPES.forEach { Text("@" + com.bestrong.core.util.formatRpe(it), Modifier.weight(1f), fontWeight = FontWeight.Bold) }
            }
            RPE_TABLE_REPS.forEach { reps ->
                Row(Modifier.fillMaxWidth()) {
                    Text("$reps", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    RPE_TABLE_RPES.forEach { Text(load(reps, it), Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** «Mejores marcas» del cardio: distancia y tiempo más largos y mejor ritmo (en su medida: /km, /500 m o km/h). */
@Composable
private fun CardioBestsCard(exercise: com.bestrong.core.model.Exercise, b: com.bestrong.core.stats.CardioBests) {
    val style = com.bestrong.core.util.PaceStyle.of(exercise.id)
    DetailPanel(contentPadding = 0.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionHeader(stringResource(R.string.cardio_bests))
            b.longestDistance?.let { Text(stringResource(R.string.cardio_best_distance, com.bestrong.mobile.ui.workout.cardioText(it.durationSec, it.distanceM, pace = style))) }
            b.longestTime?.takeIf { it !== b.longestDistance }?.let { Text(stringResource(R.string.cardio_best_time, com.bestrong.mobile.ui.workout.cardioText(it.durationSec, it.distanceM, pace = style))) }
            b.bestPace?.let { set ->
                com.bestrong.core.util.paceText(set.durationSec, set.distanceM, style)?.let { Text(stringResource(R.string.cardio_best_pace, it), fontWeight = FontWeight.Bold) }
            }
            // Lo acumulado: últimos 7 y 30 días
            listOf(R.string.cardio_total_week to b.week, R.string.cardio_total_month to b.month).filter { (_, t) -> t.second > 0 || t.first > 0 }.forEach { (label, t) ->
                Text(
                    stringResource(label, com.bestrong.mobile.ui.workout.cardioText(t.second, t.first, withPace = false)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Cardio: distancia (km) o tiempo (min) de cada sesión, en vez del 1RM y el volumen que no tienen sentido aquí. */
@Composable
private fun CardioProgressChart(progress: List<com.bestrong.core.stats.ExerciseProgressPoint>, timeOnly: Boolean = false) {
    var chosenTime by rememberSaveable { mutableStateOf(false) }
    val byTime = timeOnly || chosenTime
    Column {
        val labels = listOf(stringResource(R.string.metric_distance), stringResource(R.string.metric_time))
        if (!timeOnly) MetricChips(labels, if (byTime) 1 else 0) { chosenTime = it == 1 }
        val points = progress.takeLast(30).map { p -> ChartPoint(formatShortDate(p.dateEpochMs), if (byTime) p.durationSec / 60.0 else p.distanceM / 1000) }
        LineChart(points, Modifier.fillMaxWidth().padding(vertical = 8.dp), valueFormatter = { "%.1f".format(it) + if (byTime) " min" else " km" })
    }
}

/** Ejercicios que se siguen por distancia o tiempo (no por peso y reps). */
private val TIMED_TRACKING = setOf(com.bestrong.core.model.TrackingType.CARDIO, com.bestrong.core.model.TrackingType.DISTANCE, com.bestrong.core.model.TrackingType.DURATION)

/**
 * «4 sesiones sin mejorar tu 1RM estimado»: con una idea para salir del estancamiento y un botón para probar otro
 * rango de reps (el de fuerza si ya se iba a 8-12, si no el de hipertrofia).
 */
@Composable
private fun PlateauHint(vm: ExercisesViewModel, exerciseId: String, progress: List<com.bestrong.core.stats.ExerciseProgressPoint>) {
    val stalled = remember(progress) { com.bestrong.core.stats.WorkoutStats.sessionsSinceBest(progress) }
    // Tras probar otro rango, el aviso espera unas sesiones para darle tiempo
    val snoozed by vm.plateauSnoozed.collectAsStateWithLifecycle()
    val resting = snoozed[exerciseId]?.let { progress.size < it + PLATEAU_SESSIONS } == true
    if (stalled < PLATEAU_SESSIONS || resting) return
    val ranges by vm.repRanges.collectAsStateWithLifecycle()
    // Siempre otro estímulo: de los rangos altos a uno más pesado y de los bajos (o sin rango, o uno antiguo como
    // «4-6») a hipertrofia
    val next = when (ranges[exerciseId]) {
        "12-20" -> HYPERTROPHY_RANGE
        "10-15" -> "6-10"
        HYPERTROPHY_RANGE, "6-10" -> STRENGTH_RANGE
        else -> HYPERTROPHY_RANGE
    }
    DetailPanel(contentPadding = 0.dp) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.plateau_hint, stalled), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { vm.snoozePlateau(exerciseId, progress.size) }) { Text(stringResource(R.string.plateau_not_now)) }
            TextButton(onClick = { vm.tryRangeForPlateau(exerciseId, next, progress.size) }) { Text(stringResource(R.string.plateau_try_range, next.replace("-", "–"))) }
        }
    }
}

private const val HYPERTROPHY_RANGE = "8-12"

// Los mismos que los chips de rango (RepRangeChips), para que se vean elegidos
private const val STRENGTH_RANGE = "3-5"

/** Sesiones sin récord de 1RM estimado a partir de las que se habla de estancamiento. */
private const val PLATEAU_SESSIONS = 4

/** Cómo se hace (los músculos y el material ya van bajo el nombre, arriba de la ficha). */
@Composable
private fun ExerciseAbout(exercise: com.bestrong.core.model.Exercise) {
    val howTo = com.bestrong.core.library.ExerciseInfo.instructions(exercise.id, com.bestrong.mobile.ui.components.uiLanguage()) ?: return
    DetailPanel {
        Text(stringResource(R.string.exercise_how_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(howTo, style = MaterialTheme.typography.bodyMedium)
    }
}
