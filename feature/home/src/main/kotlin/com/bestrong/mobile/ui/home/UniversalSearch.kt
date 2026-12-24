package com.bestrong.mobile.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.Routine
import com.bestrong.core.model.Workout
import com.bestrong.core.stats.Journal
import com.bestrong.core.stats.WorkoutStats
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.formatDate
import com.bestrong.mobile.ui.components.formatShortDate
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.components.uiLanguage
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.kickerCase

/** Qué se enseña: todo o una sola clase de resultado. */
private enum class SearchScope { ALL, ROUTINES, EXERCISES, WORKOUTS, SETTINGS }

/**
 * Algo buscable de Ajustes: la página que abre (el nombre de su `SettingsPageId`), cómo se llama esa página
 * y el título y resumen de lo buscado (las palabras con que se encuentra).
 */
private data class SettingEntry(val page: String, val pageTitle: Int, val title: Int, val summary: Int)

private val SETTINGS = listOf(
    SettingEntry("TRAINING", R.string.s_training_title, R.string.s_training_title, R.string.s_training_summary),
    SettingEntry("TRAINING", R.string.s_training_title, R.string.s_body_title, R.string.body_data_body),
    SettingEntry("TRAINING", R.string.s_training_title, R.string.settings_during, R.string.s_during_summary),
    SettingEntry("APPEARANCE", R.string.appearance, R.string.appearance, R.string.style_footer),
    SettingEntry("DATA", R.string.s_data_title, R.string.s_data_title, R.string.s_data_summary),
    SettingEntry("DATA", R.string.s_data_title, R.string.s_health_title, R.string.s_health_summary),
    SettingEntry("DATA", R.string.s_data_title, R.string.s_privacy_title, R.string.s_privacy_summary),
    SettingEntry("CONNECTIONS", R.string.perm_title, R.string.perm_title, R.string.perm_subtitle),
    SettingEntry("CONNECTIONS", R.string.perm_title, R.string.s_notif_title, R.string.reminders),
    SettingEntry("ADVANCED", R.string.s_advanced_title, R.string.s_advanced_title, R.string.s_advanced_summary),
)

/** Búsquedas recientes (mientras la app sigue abierta; no se guardan en disco). */
private object SearchRecents {
    val items = mutableStateListOf<String>()
    fun add(q: String) {
        val t = q.trim()
        if (t.isEmpty()) return
        items.remove(t)
        items.add(0, t)
        while (items.size > MAX_RECENTS) items.removeAt(items.lastIndex)
    }
}

/**
 * Búsqueda universal (propuesta 01): una barra que busca a la vez rutinas, ejercicios, entrenos pasados (nombre,
 * fecha, nota, ejercicio o etiqueta) y páginas de Ajustes, sin tildes. Sin texto, acciones sugeridas (lo que toca hoy,
 * repetir el último) y las búsquedas recientes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniversalSearchScreen(
    vm: HomeViewModel,
    onBack: () -> Unit,
    onOpenWorkout: () -> Unit,
    onEditRoutine: (String) -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenPastWorkout: (String) -> Unit,
    onOpenSettings: (String) -> Unit,
) {
    val routines by vm.routines.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val suggested by vm.suggestedRoutine.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var scope by rememberSaveable { mutableStateOf(SearchScope.ALL) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val context = LocalContext.current
    val lang = uiLanguage()
    val q = WorkoutStats.plainText(query.trim())

    // Lo buscable de cada entreno se calcula una vez (con la fecha escrita: «octubre», «31 oct»)
    val workoutText = remember(history, lang) {
        history.filter { it.isFinished }.associate { w ->
            w.id to WorkoutStats.searchText(w) { it.displayName(context) } + "\n" + WorkoutStats.plainText(formatDate(w.startedAtEpochMs) + " " + formatShortDate(w.startedAtEpochMs))
        }
    }
    val bests = remember(history) { WorkoutStats.personalRecords(history).mapValues { (_, r) -> r[com.bestrong.core.stats.RecordType.BEST_ONE_REP_MAX]?.value ?: 0.0 } }
    val settingTexts = SETTINGS.map { it to stringResource(it.title) + " " + stringResource(it.summary) }

    val foundExercises = remember(q, exercises, lang) { if (q.isEmpty()) emptyList() else ExerciseLibrary.search(exercises, query) { ExerciseLibrary.displayName(it, lang) } }
    val foundRoutines = remember(q, routines) {
        if (q.isEmpty()) {
            emptyList()
        } else {
            routines.filter { !it.archived }.filter { r ->
                WorkoutStats.plainText(r.displayName).contains(q) || r.exercises.any { WorkoutStats.plainText(ExerciseLibrary.displayName(it.exercise, lang)).contains(q) }
            }
        }
    }
    val foundWorkouts = remember(q, workoutText) { if (q.isEmpty()) emptyList() else history.filter { workoutText[it.id]?.contains(q) == true } }
    val foundSettings = if (q.isEmpty()) emptyList() else settingTexts.filter { WorkoutStats.plainText(it.second).contains(q) }.map { it.first }
    val total = foundExercises.size + foundRoutines.size + foundWorkouts.size + foundSettings.size

    // Al abrir un resultado, lo buscado pasa a «Recientes»
    fun tracked(action: () -> Unit): () -> Unit = { SearchRecents.add(query); action() }

    val counts = SearchCounts(total, foundRoutines.size, foundExercises.size, foundWorkouts.size, foundSettings.size)
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        SearchBar(query, { query = it }, onBack, focus)
        ScopeChips(scope, counts.takeIf { q.isNotEmpty() }) { scope = it }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (SearchRecents.items.isNotEmpty()) item { RecentChips(onPick = { query = it }, onClear = { SearchRecents.items.clear() }.takeIf { q.isEmpty() }) }
            if (q.isEmpty()) {
                suggestions(
                    today = today?.let { it.routine.name to { vm.startProgramSession(it, onOpenWorkout); Unit } },
                    suggested = suggested?.takeIf { today == null }?.let { r -> r.displayName to { vm.startRoutine(r, onOpenWorkout); Unit } },
                    last = history.firstOrNull { it.isFinished }?.let { w -> w.name to { vm.repeatLast(onOpenWorkout); Unit } },
                )
                item { SectionLabel(stringResource(R.string.srch_try)) }
                item {
                    // Ejemplos sacados de lo tuyo: tu ejercicio más hecho, tu etiqueta más usada y tu gimnasio
                    val examples = listOfNotNull(
                        history.flatMap { w -> w.exercises.map { it.exercise } }.groupingBy { it.id }.eachCount().maxByOrNull { it.value }?.key
                            ?.let { id -> exercises.firstOrNull { it.id == id }?.displayName() },
                        Journal.tagCounts(history).firstOrNull()?.first?.let { "#$it" },
                        history.firstNotNullOfOrNull { it.gymName },
                        stringResource(R.string.appearance).substringBefore(' '),
                    ).distinct()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        examples.forEach { e -> SoftChip("«$e»") { query = e } }
                    }
                }
                return@LazyColumn
            }
            if (total == 0) {
                item { Text(stringResource(R.string.srch_no_results, query.trim()), Modifier.padding(top = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                return@LazyColumn
            }
            val all = scope == SearchScope.ALL
            val limit = if (all) PREVIEW else Int.MAX_VALUE
            val seeAll = { target: SearchScope, n: Int -> ({ scope = target }).takeIf { all && n > PREVIEW } }
            if ((all || scope == SearchScope.EXERCISES) && foundExercises.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.srch_exercises), count = foundExercises.size, onSeeAll = seeAll(SearchScope.EXERCISES, foundExercises.size)) }
                item {
                    ResultGroup(foundExercises.take(limit)) { e -> ExerciseResult(e, bests[e.id], q, tracked { onOpenExercise(e.id) }) }
                }
            }
            if ((all || scope == SearchScope.ROUTINES) && foundRoutines.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.srch_routines), count = foundRoutines.size, onSeeAll = seeAll(SearchScope.ROUTINES, foundRoutines.size)) }
                item {
                    ResultGroup(foundRoutines.take(limit)) { r -> RoutineResult(r, q, onStart = tracked { vm.startRoutine(r, onOpenWorkout) }, onEdit = tracked { onEditRoutine(r.id) }) }
                }
            }
            if ((all || scope == SearchScope.WORKOUTS) && foundWorkouts.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.srch_workouts), count = foundWorkouts.size, onSeeAll = seeAll(SearchScope.WORKOUTS, foundWorkouts.size)) }
                item { ResultGroup(foundWorkouts.take(limit)) { w -> WorkoutResult(w, q, tracked { onOpenPastWorkout(w.id) }) } }
            }
            if ((all || scope == SearchScope.SETTINGS) && foundSettings.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.srch_settings), count = foundSettings.size) }
                item {
                    ResultGroup(foundSettings) { st ->
                        ResultRow(Icons.Default.Settings, stringResource(st.title), stringResource(R.string.srch_settings_path, stringResource(st.pageTitle)), onClick = tracked { onOpenSettings(st.page) })
                    }
                }
            }
        }
    }
}

/** Cuántos resultados hay de cada clase (para las píldoras de filtro). */
private class SearchCounts(val all: Int, val routines: Int, val exercises: Int, val workouts: Int, val settings: Int)

/**
 * La barra de arriba (rediseño Aurora): el botón cuadrado de volver y el campo grande con la lupa, borde del color de
 * acción y un halo mientras se escribe, y la X para borrar.
 */
@Composable
private fun SearchBar(query: String, onChange: (String) -> Unit, onBack: () -> Unit, focus: FocusRequester) {
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val fieldShape = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(width = 48.dp, height = 52.dp).cardSurface(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
        }
        Row(
            Modifier.padding(start = 10.dp).weight(1f).heightIn(min = 52.dp)
                .then(if (focused) Modifier.border(4.dp, scheme.primary.copy(alpha = HALO_ALPHA), RoundedCornerShape(22.dp)).padding(4.dp) else Modifier.padding(4.dp))
                .clip(fieldShape).background(scheme.surfaceContainer)
                .border(if (focused) 2.dp else 1.dp, if (focused) scheme.primary else scheme.outlineVariant, fieldShape)
                .padding(start = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Search, null, Modifier.size(20.dp), tint = accentText)
            val placeholder = stringResource(R.string.srch_open) + "…"
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(accentText),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { SearchRecents.add(query) }),
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 12.dp).focusRequester(focus).onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = placeholder },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        inner()
                    }
                },
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(scheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, stringResource(R.string.srch_clear), Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

private const val HALO_ALPHA = 0.18f

/** Las píldoras de filtro con cuántos hay de cada clase; la elegida en el color de acción, las vacías punteadas. */
@Composable
private fun ScopeChips(scope: SearchScope, counts: SearchCounts?, onPick: (SearchScope) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 12.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            Triple(SearchScope.ALL, R.string.srch_all, counts?.all),
            Triple(SearchScope.EXERCISES, R.string.srch_exercises, counts?.exercises),
            Triple(SearchScope.WORKOUTS, R.string.srch_workouts, counts?.workouts),
            Triple(SearchScope.ROUTINES, R.string.srch_routines, counts?.routines),
            Triple(SearchScope.SETTINGS, R.string.srch_settings, counts?.settings),
        ).forEach { (s, res, n) -> ScopeChip(stringResource(res) + (n?.let { " · $it" } ?: ""), selected = scope == s, empty = n == 0) { onPick(s) } }
    }
}

@Composable
private fun ScopeChip(label: String, selected: Boolean, empty: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.heightIn(min = 40.dp).clip(CircleShape)
            .then(
                when {
                    selected -> Modifier.background(scheme.primary)
                    empty -> Modifier.border(1.dp, scheme.outlineVariant, CircleShape)
                    else -> Modifier.cardSurface(CircleShape)
                },
            )
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = when {
                selected -> scheme.onPrimary
                empty -> scheme.onSurfaceVariant
                else -> scheme.onSurface
            },
            maxLines = 1,
        )
    }
}

/** «Recientes» con las últimas búsquedas en píldoras (tocar una la repite) y, sin texto, borrarlas. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentChips(onPick: (String) -> Unit, onClear: (() -> Unit)?) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.History, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.srch_recent), Modifier.padding(start = 6.dp).semantics { heading() }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SearchRecents.items.toList().forEach { r -> SoftChip(r) { onPick(r) } }
        onClear?.let { TextButton(onClick = it) { Text(stringResource(R.string.srch_clear_recent), color = accentText) } }
    }
}

/** Píldora discreta que rellena la búsqueda (recientes y ejemplos). */
@Composable
private fun SoftChip(text: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable(onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Resultados de una clase juntos en una sola tarjeta, una fila tras otra. */
@Composable
private fun <T> ResultGroup(items: List<T>, row: @Composable (T) -> Unit) {
    Column(Modifier.fillMaxWidth().cardSurface().padding(4.dp)) { items.forEach { row(it) } }
}

/** [text] con lo buscado ([q], ya sin tildes ni mayúsculas) en el color de acción. */
@Composable
private fun highlighted(text: String, q: String): androidx.compose.ui.text.AnnotatedString {
    val color = accentText
    return androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        if (q.isEmpty()) return@buildAnnotatedString
        // Cada letra por separado, para saber dónde cae lo buscado en el texto original (con tildes)
        val plain = StringBuilder()
        val starts = IntArray(text.length + 1)
        text.forEachIndexed { i, c ->
            starts[i] = plain.length
            plain.append(WorkoutStats.plainText(c.toString()))
        }
        starts[text.length] = plain.length
        val at = plain.indexOf(q)
        if (at < 0) return@buildAnnotatedString
        val from = starts.indexOfFirst { it >= at }.coerceAtLeast(0)
        val to = starts.indexOfFirst { it >= at + q.length }.let { if (it < 0) text.length else it }
        if (to > from) addStyle(androidx.compose.ui.text.SpanStyle(color = color), from, to)
    }
}

/** Sin texto: lo que toca hoy (o la rutina sugerida) y repetir el último entreno. */
private fun LazyListScope.suggestions(today: Pair<String, () -> Unit>?, suggested: Pair<String, () -> Unit>?, last: Pair<String, () -> Unit>?) {
    if (today == null && suggested == null && last == null) return
    item { SectionLabel(stringResource(R.string.srch_suggested)) }
    today?.let { (name, go) -> item { ActionCard(Icons.Default.PlayArrow, stringResource(R.string.srch_start, name), stringResource(R.string.srch_today_badge), primary = true, onClick = go) } }
    suggested?.let { (name, go) -> item { ActionCard(Icons.Default.PlayArrow, stringResource(R.string.srch_start, name), stringResource(R.string.srch_suggested_badge), primary = true, onClick = go) } }
    last?.let { (name, go) -> item { ActionCard(Icons.Default.Replay, stringResource(R.string.srch_repeat, name), null, primary = false, onClick = go) } }
}

/** Título de un grupo de resultados («Ejercicios 13») y, si hay más de los que se ven, «Ver todos». */
@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier, count: Int? = null, onSeeAll: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        val title = androidx.compose.ui.text.buildAnnotatedString {
            append(text)
            count?.let { withStyle(androidx.compose.ui.text.SpanStyle(color = muted, fontWeight = FontWeight.Medium)) { append("  $it") } }
        }
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        onSeeAll?.let { TextButton(onClick = it) { Text(stringResource(com.bestrong.mobile.feature.home.R.string.aur_home_see_all), color = accentText, fontWeight = FontWeight.Medium) } }
    }
}

/** Acción grande («Empezar Torso A · Hoy toca»). */
@Composable
private fun ActionCard(icon: ImageVector, title: String, badge: String?, primary: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    Row(
        Modifier.fillMaxWidth()
            .then(if (primary) Modifier.clip(shape).background(scheme.primary) else Modifier.cardSurface(shape))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if (primary) scheme.onPrimary.copy(alpha = 0.18f) else scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (primary) scheme.onPrimary else enfoque.action)
        }
        Text(
            title,
            Modifier.weight(1f).padding(horizontal = 12.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (primary) scheme.onPrimary else scheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        badge?.let { Text(it.kickerCase(), style = KickerStyle, color = if (primary) scheme.onPrimary.copy(alpha = 0.86f) else scheme.onSurfaceVariant) }
    }
}

/** El cuadro de 52 dp a la izquierda de cada resultado. */
@Composable
private fun ResultTile(content: @Composable () -> Unit) {
    Box(
        Modifier.size(52.dp).cardSurface(RoundedCornerShape(16.dp), MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Fila genérica dentro de un grupo: cuadro con icono, título, subtítulo y, a la derecha, la flecha (o lo que se pida). */
@Composable
private fun ResultRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    titleText: androidx.compose.ui.text.AnnotatedString? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClickLabel = stringResource(R.string.action_open), onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ResultTile { Icon(icon, null, Modifier.size(22.dp), tint = accentText) }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(titleText ?: androidx.compose.ui.text.AnnotatedString(title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        trailing?.invoke() ?: Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Un ejercicio: su imagen, el nombre con lo buscado resaltado, músculo y, a la derecha, el 1RM estimado. */
@Composable
private fun ExerciseResult(e: Exercise, best: Double?, q: String, onOpen: () -> Unit) {
    val unit = LocalWeightUnit.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClickLabel = stringResource(R.string.srch_exercise_open), onClick = onOpen).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.bestrong.mobile.ui.components.ExerciseThumb(e, 52.dp, enlargeOnTap = false)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(highlighted(e.displayName(), q), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(e.primaryMuscle.label(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        best?.takeIf { it > 0 }?.let { kg ->
            val value = unit.format(kg * com.bestrong.mobile.ui.components.pairFactor(e))
            val label = stringResource(com.bestrong.mobile.feature.home.R.string.aur_home_rm_est)
            Column(Modifier.clearAndSetSemantics { contentDescription = "$label: $value ${unit.label}" }, horizontalAlignment = Alignment.End) {
                Text(value, fontFamily = FigureFont, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun RoutineResult(r: Routine, q: String, onStart: () -> Unit, onEdit: () -> Unit) {
    ResultRow(
        Icons.AutoMirrored.Filled.List,
        r.displayName,
        pluralStringResource(R.plurals.exercise_count, r.exercises.size, r.exercises.size),
        onClick = onEdit,
        titleText = highlighted(r.displayName, q),
        trailing = {
            androidx.compose.material3.Button(onClick = onStart, contentPadding = PaddingValues(horizontal = 14.dp), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                Text(stringResource(R.string.srch_start_short), Modifier.padding(start = 4.dp))
            }
        },
    )
}

/** Un entreno: el día y el mes en su cuadro, nombre · día de la semana, ejercicios · minutos · volumen y lo que coincide. */
@Composable
private fun WorkoutResult(w: Workout, q: String, onOpen: () -> Unit) {
    val noteHit = w.notes.takeIf { WorkoutStats.plainText(it).contains(q) }
    val lang = uiLanguage()
    fun name(e: Exercise) = ExerciseLibrary.displayName(e, lang)
    val exHit = w.exercises.firstOrNull { WorkoutStats.plainText(name(it.exercise)).contains(q) }?.exercise?.let(::name)
    val tagHit = w.tags.firstOrNull { WorkoutStats.plainText(it).contains(q.removePrefix("#")) }
    val hit = when {
        noteHit != null -> stringResource(R.string.srch_note, noteHit)
        tagHit != null -> "#$tagHit"
        exHit != null -> exHit
        else -> null
    }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val day = java.time.Instant.ofEpochMilli(w.startedAtEpochMs).atZone(java.time.ZoneId.systemDefault())
    val minutes = w.durationSeconds() / 60
    val meta = listOfNotNull(
        pluralStringResource(R.plurals.exercise_count, w.exercises.size, w.exercises.size),
        "$minutes min".takeIf { minutes > 0 },
        LocalWeightUnit.current.formatVolume(w.totalVolume).takeIf { w.totalVolume > 0 },
    ).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClickLabel = stringResource(R.string.action_open), onClick = onOpen).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ResultTile {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${day.dayOfMonth}", fontFamily = FigureFont, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 20.sp)
                Text(day.month.getDisplayName(java.time.format.TextStyle.SHORT, locale).trimEnd('.').kickerCase(), style = KickerStyle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text("${w.name} · ${formatShortDate(w.startedAtEpochMs)}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            hit?.let { Text(highlighted(it, q.removePrefix("#")), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Resultados de cada clase que se ven en «Todo» (el resto, en su pestaña). */
private const val PREVIEW = 4
private const val MAX_RECENTS = 6
