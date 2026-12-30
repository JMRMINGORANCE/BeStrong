package com.bestrong.mobile.ui.exercises

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.TrackingType
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.EmptyState
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.formatShortDate
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.workout.describeSet
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Biblioteca: cabecera con el avatar, segmentos Rutinas · Ejercicios y, en Ejercicios, la lista y la ficha lado a
 * lado en el Fold desplegado.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun ExerciseLibraryScreen(
    vm: ExercisesViewModel,
    /** Avatar de la cabecera: abre Tú. */
    onOpenProfile: () -> Unit = {},
    /** Abrir una rutina en el editor (null = nueva). */
    onEditRoutine: (String?) -> Unit = {},
    /** «Programas listos» y «Crear programa» de Rutinas (null = sin el bloque). */
    programs: ProgramActions? = null,
) {
    // 0 = Rutinas, 1 = Ejercicios (lo que se abre por defecto, como antes la pestaña)
    var segment by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(1) }
    val navigator = rememberListDetailPaneScaffoldNavigator<Any>()
    // Material3 Adaptive 1.1: la navegación entre paneles es suspend (animada)
    val scope = rememberCoroutineScope()
    // Llegando desde Inicio con un músculo: se enseña la lista filtrada, no la ficha que quedó abierta
    val showList by vm.showList.collectAsStateWithLifecycle()
    LaunchedEffect(showList) {
        if (showList) {
            // Se vacía la pila de paneles: «atrás» no debe volver a la ficha anterior
            // PopLatest: en dos paneles todos los destinos tienen el mismo aspecto y el modo por defecto no retrocede
            while (navigator.canNavigateBack(BackNavigationBehavior.PopLatest)) navigator.navigateBack(BackNavigationBehavior.PopLatest)
            // Si aún queda una ficha (era el destino inicial), se cambia a la lista sin ficha
            if (navigator.currentDestination?.contentKey != null) navigator.navigateTo(ListDetailPaneScaffoldRole.List)
            segment = 1
            vm.listShown()
        }
    }
    NavigableListDetailPaneScaffold(
        navigator = navigator,
        listPane = {
            AnimatedPane {
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    val routines by vm.routines.collectAsStateWithLifecycle()
                    LibraryHeader(vm, routines.size, onOpenProfile)
                    com.bestrong.mobile.ui.components.EnfoqueSegments(
                        listOf(stringResource(R.string.enf_lib_routines), stringResource(R.string.enf_lib_exercises)),
                        segment,
                        { segment = it },
                        Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp),
                    )
                    if (segment == 0) {
                        val lastDone by vm.routineLastDone.collectAsStateWithLifecycle()
                        val program by vm.programSession.collectAsStateWithLifecycle()
                        RoutinesList(routines, onEditRoutine, lastDone = lastDone, program = program, programs = programs)
                    } else {
                        ExerciseSearchList(
                            vm = vm,
                            title = null,
                            selected = setOfNotNull((navigator.currentDestination?.contentKey as? String)),
                            multiSelect = false,
                            onClick = { scope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, it.id) } },
                            browse = true,
                        )
                    }
                }
            }
        },
        detailPane = {
            AnimatedPane {
                val id = (navigator.currentDestination?.contentKey as? String)
                if (id == null) {
                    EmptyState(Icons.Default.Search, stringResource(R.string.exercise_pick_title), stringResource(R.string.exercise_pick_body))
                } else {
                    ExerciseDetailScreen(
                        vm,
                        id,
                        onBack = if (navigator.canNavigateBack()) ({ scope.launch { navigator.navigateBack() } }) else null,
                        // Con dos paneles no hay «atrás»: tras borrarlo, el panel vuelve a «Elige un ejercicio» (no en blanco)
                        // En un panel se vuelve a la lista (antes quedaba «elige un ejercicio» y, atrás, el borrado en blanco); en dos, se vacía el detalle
                        onDeleted = { scope.launch { if (navigator.canNavigateBack()) navigator.navigateBack() else navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, null) } },
                    )
                }
            }
        },
    )
}

/** Cabecera de la Biblioteca: «186 ejercicios · 4 rutinas» encima del título y el avatar que abre Tú. */
@Composable
private fun LibraryHeader(vm: ExercisesViewModel, routineCount: Int, onOpenProfile: () -> Unit) {
    val count by vm.visibleCount.collectAsStateWithLifecycle()
    val kicker = if (count > 0) {
        pluralStringResource(R.plurals.exercise_count, count, count) + " · " +
            pluralStringResource(com.bestrong.mobile.feature.exercises.R.plurals.aur_lib_routine_count, routineCount, routineCount)
    } else {
        stringResource(R.string.enf_lib_kicker)
    }
    com.bestrong.mobile.ui.components.EnfoqueHeader(kicker, stringResource(R.string.nav_library), onOpenProfile, Modifier.padding(horizontal = 20.dp))
}

/** Selector a pantalla completa (añadir ejercicios a un entrenamiento o rutina). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerScreen(
    vm: ExercisesViewModel,
    onBack: () -> Unit,
    /** Los elegidos y si van juntos en una superserie (opción de abajo, con dos o más). */
    onPicked: (ids: List<String>, superset: Boolean) -> Unit,
    existing: Set<String> = emptySet(),
) {
    // Antes de que la lista empiece a recogerse (se compone después)
    vm.favoritesFirst = true
    // Lo elegido sobrevive al giro y al abrir un plegable
    val picked = androidx.compose.runtime.saveable.rememberSaveable(
        saver = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<String>, String>({ it.toList() }, { it.toMutableStateList() }),
    ) { mutableStateListOf<String>() }
    // Salir con ejercicios marcados no los tira sin avisar (Atrás por costumbre tras elegir cinco)
    var confirmLeave by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    // «Añadir como superserie»: solo cuenta con dos o más marcados
    var superset by rememberSaveable { mutableStateOf(false) }
    val done = { onPicked(picked.toList(), superset && picked.size >= 2) }
    val leave = { if (picked.isEmpty()) onBack() else confirmLeave = true }
    androidx.activity.compose.BackHandler(enabled = picked.isNotEmpty()) { confirmLeave = true }
    if (confirmLeave) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(stringResource(R.string.picker_leave_q)) },
            confirmButton = { androidx.compose.material3.Button(onClick = { confirmLeave = false; done() }) { Text(stringResource(R.string.add_n, picked.size)) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmLeave = false; onBack() }) { Text(stringResource(R.string.action_discard)) } },
        )
    }
    // Con el teclado abierto, «Añadir N» y los últimos resultados suben por encima de él
    Scaffold(
        contentWindowInsets = androidx.compose.material3.ScaffoldDefaults.contentWindowInsets.union(androidx.compose.foundation.layout.WindowInsets.ime),
        // Rediseño Aurora: Volver cuadrado y cuántos llevas; abajo, «＋ Añadir N» a todo el ancho
        topBar = { PickerTopBar(picked.size, leave) },
        bottomBar = {
            // Siempre ocupa al menos la barra del sistema o el teclado: la lista no queda debajo de ellos
            androidx.compose.foundation.layout.Box(
                Modifier.windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.navigationBars.union(androidx.compose.foundation.layout.WindowInsets.ime)),
            ) {
                Column {
                    if (picked.size >= 2) PickerSupersetToggle(superset) { superset = it }
                    if (picked.isNotEmpty()) PickerAddBar(picked.size, done)
                }
            }
        },
    ) { padding ->
        ExerciseSearchList(
            vm = vm,
            title = null,
            selected = picked.toSet(),
            multiSelect = true,
            onClick = { if (it.id in picked) picked.remove(it.id) else picked.add(it.id) },
            modifier = Modifier.padding(padding),
            existing = existing,
        )
    }
}

/** Filtros de la biblioteca (músculo, material, orden, favoritos, ocultos…). [onCreate] = chip de crear ejercicio. */
@Composable
private fun FilterChips(vm: ExercisesViewModel, filter: ExerciseFilter, onCreate: (() -> Unit)?) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EnumFilter(stringResource(R.string.filter_muscle), MuscleGroup.entries, filter.muscle, { it.label() }) { vm.filter.value = filter.copy(muscle = it) }
        EnumFilter(stringResource(R.string.filter_equipment), Equipment.entries, filter.equipment, { it.label() }) { vm.filter.value = filter.copy(equipment = it) }
        SortChip(filter.sort) { vm.filter.value = filter.copy(sort = it) }
        LibChip(
            stringResource(R.string.filter_favorites).removePrefix("★").trim(),
            filter.favoritesOnly,
            { vm.filter.value = filter.copy(favoritesOnly = !filter.favoritesOnly) },
            icon = if (filter.favoritesOnly) Icons.Default.Star else Icons.Default.StarBorder,
        )
        LibChip(stringResource(R.string.filter_no_equipment), filter.noEquipment, { vm.filter.value = filter.copy(noEquipment = !filter.noEquipment) })
        // Solo si hay alguno oculto: para encontrarlos y volver a mostrarlos
        val hiddenCount by vm.hiddenCount.collectAsStateWithLifecycle()
        if (hiddenCount > 0 || filter.showHidden) {
            LibChip(stringResource(R.string.filter_hidden, hiddenCount), filter.showHidden, { vm.filter.value = filter.copy(showHidden = !filter.showHidden) })
        }
        onCreate?.let { LibChip(stringResource(R.string.create_short), false, it, icon = Icons.Default.Add) }
    }
}

/** «Ya añadido · Pecho · Barra · Propio · 12 veces». */
@Composable
private fun exerciseMeta(ex: Exercise, added: Boolean, times: Int?): String = listOfNotNull(
    if (added) stringResource(R.string.picker_already_added) else null,
    ex.primaryMuscle.label(),
    ex.equipment.label(),
    if (ex.isCustom) stringResource(R.string.custom) else null,
    times?.let { pluralStringResource(R.plurals.n_times, it, it) },
).joinToString(" · ")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseSearchList(
    vm: ExercisesViewModel,
    title: String?,
    selected: Set<String>,
    multiSelect: Boolean,
    onClick: (Exercise) -> Unit,
    modifier: Modifier = Modifier,
    /** Los que ya tiene la rutina o el entreno («Ya añadido»). */
    existing: Set<String> = emptySet(),
    /** Biblioteca: sin buscar ni filtrar, arriba «Por músculo» y «Tus favoritos» antes de la lista completa. */
    browse: Boolean = false,
) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val usage by vm.usageCount.collectAsStateWithLifecycle()
    val last by vm.lastSession.collectAsStateWithLifecycle()
    val unit = LocalWeightUnit.current
    var creating by rememberSaveable { mutableStateOf(false) }

    // Sin barra superior: el título no puede quedar bajo la barra de estado (en el selector ya la pone el Scaffold)
    Column(modifier.fillMaxSize().then(if (title != null) Modifier.statusBarsPadding() else Modifier)) {
        if (title != null) {
            com.bestrong.mobile.ui.components.ScreenTitle(
                title,
                Modifier.padding(horizontal = 20.dp),
                overline = androidx.compose.ui.res.pluralStringResource(R.plurals.exercise_count, results.size, results.size),
            ) {
                androidx.compose.material3.FilledTonalIconButton(onClick = { creating = true }) { Icon(Icons.Default.Add, stringResource(R.string.create_exercise)) }
            }
        }
        com.bestrong.mobile.ui.components.SearchPill(
            filter.query,
            { q -> vm.filter.value = filter.copy(query = q) },
            stringResource(R.string.search_exercise),
            // Mismo margen que el título (y que Historial y Perfil): todo alineado a la izquierda
            Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            trailing = { VoiceSearchButton { q -> vm.filter.value = vm.filter.value.copy(query = q) } },
        )
        FilterChips(vm, filter, onCreate = if (title == null) ({ creating = true }) else null)
        // Al buscar o filtrar, arriba del todo (los mejores resultados no quedan por encima de lo que se ve);
        // al volver de la ficha de un ejercicio, donde estaba
        val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        androidx.compose.runtime.LaunchedEffect(gridState) {
            vm.filter.drop(1).collect { gridState.scrollToItem(0) }
        }
        // Lista sobria (una columna en el móvil, dos en el Fold desplegado): imagen pequeña, nombre y datos
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            state = gridState,
            columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(minSize = 320.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Sin buscar ni filtrar: los músculos en teselas y los favoritos, y debajo todos
            // (solo con resultados: si se añadieran antes de la lista, esta se quedaría anclada abajo al cargar)
            if (browse && results.isNotEmpty() && filter.copy(sort = ExerciseSort.RECENT) == ExerciseFilter()) {
                browseSections(results, favorites, onMuscle = { vm.filter.value = filter.copy(muscle = it) }, onAllFavorites = { vm.filter.value = filter.copy(favoritesOnly = true) }) { ex ->
                    FavoriteRow(ex, last[ex.id], vm, unit, onClick = { onClick(ex) })
                }
            }
            // Nada encontrado: quitar filtros o crear el ejercicio con lo buscado
            if (results.isEmpty()) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    NoResults(
                        query = filter.query.trim(),
                        filtered = filter.copy(query = "", sort = ExerciseSort.RECENT) != ExerciseFilter(),
                        onClearFilters = { vm.filter.value = ExerciseFilter(query = filter.query, sort = filter.sort) },
                        onCreate = { creating = true },
                    )
                }
            }
            items(results.size, key = { results[it].id }) { i ->
                val ex = results[i]
                val meta = exerciseMeta(ex, ex.id in existing, usage[ex.id])
                // Última vez y su mejor serie, para elegir sin abrir la ficha
                val lastLine = last[ex.id]?.let { (date, set) -> stringResource(R.string.exercise_last_time, formatShortDate(date), describeSet(set, ex, unit, vm.weightFactor(ex))) }
                ExerciseCard(
                    ex = ex,
                    meta = meta,
                    lastLine = lastLine,
                    selected = ex.id in selected,
                    multiSelect = multiSelect,
                    favorite = ex.id in favorites,
                    onToggleFavorite = { vm.toggleFavorite(ex.id) },
                    onClick = { onClick(ex) },
                )
            }
            // Al final de la lista: si falta un ejercicio, se pide (sin resultados ya lo ofrece [NoResults])
            if (results.isNotEmpty()) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
                        com.bestrong.mobile.community.ProposalNudge(
                            R.string.ideas_nudge_exercise,
                            request = com.bestrong.mobile.community.ProposalRequest(category = com.bestrong.mobile.community.ProposalCategory.EXERCISE),
                        )
                    }
                }
            }
        }
    }

    if (creating) {
        ExerciseFormDialog(
            initial = null,
            presetName = filter.query.trim(),
            onDismiss = { creating = false },
            nameTaken = { vm.nameTaken(it, exceptId = null) },
            onSave = { draft ->
                val ex = vm.createCustom(draft)
                creating = false
                if (multiSelect) onClick(ex)
            },
        )
    }
}

/**
 * Fila de la lista: tarjeta con la imagen del ejercicio en un cuadrado, el nombre, «músculo · material» y la última
 * vez; a la derecha, la estrella de favorito (o la casilla al elegir varios).
 */
@Composable
private fun ExerciseCard(
    ex: Exercise,
    meta: String,
    lastLine: String?,
    selected: Boolean,
    multiSelect: Boolean,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Row(
        Modifier.fillMaxWidth()
            .then(if (selected) Modifier.border(1.5.dp, scheme.primary, shape) else Modifier.cardBorder(shape))
            .clip(shape)
            .background(if (selected) scheme.primaryContainer else scheme.surfaceContainer)
            // En selección múltiple toda la fila es la casilla (TalkBack: «Press banca, casilla, marcada»)
            .then(if (multiSelect) Modifier.toggleable(value = selected, role = Role.Checkbox) { onClick() } else Modifier.clickable(onClick = onClick))
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ExerciseThumb(ex, LIBRARY_IMAGE_SIZE)
        ExerciseTexts(ex.displayName(), meta, lastLine, Modifier.weight(1f))
        if (multiSelect) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(26.dp).clip(CircleShape).background(if (selected) scheme.primary else scheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) Icon(Icons.Default.Check, null, tint = scheme.onPrimary, modifier = Modifier.size(18.dp))
                }
            }
        } else {
            FavoriteStar(ex, favorite, onToggleFavorite)
        }
    }
}

/** Nombre, datos y (si la hay) la última vez, en tres líneas que se cortan con «…». */
@Composable
internal fun ExerciseTexts(name: String, meta: String, lastLine: String?, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(meta, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        lastLine?.let { Text(it, style = MaterialTheme.typography.labelMedium, fontFamily = com.bestrong.mobile.ui.theme.FigureFont, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** La imagen del ejercicio en un cuadrado de esquinas suaves. */
@Composable
internal fun ExerciseThumb(ex: Exercise, size: androidx.compose.ui.unit.Dp) {
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.size(size).cardBorder(shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        com.bestrong.mobile.ui.components.ExerciseImage(ex, Modifier.matchParentSize())
    }
}

/** Estrella de favorito (violeta si lo es). */
@Composable
internal fun FavoriteStar(ex: Exercise, favorite: Boolean, onToggle: () -> Unit) {
    IconToggleButton(checked = favorite, onCheckedChange = { onToggle() }) {
        Icon(
            if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
            stringResource(if (favorite) R.string.favorite_remove else R.string.favorite_add, ex.displayName()),
            tint = if (favorite) linkColor() else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** Búsqueda sin resultados: qué pasó y las dos salidas (quitar filtros, crear el ejercicio). */
@Composable
private fun NoResults(query: String, filtered: Boolean, onClearFilters: () -> Unit, onCreate: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Default.Search, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            if (query.isNotEmpty()) stringResource(R.string.search_no_results_for, query) else stringResource(R.string.search_no_results),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (filtered) androidx.compose.material3.OutlinedButton(onClick = onClearFilters) { Text(stringResource(R.string.search_clear_filters)) }
        if (query.isNotEmpty()) {
            Button(onClick = onCreate) {
                Icon(Icons.Default.Add, null)
                Text(stringResource(R.string.search_create_named, query), Modifier.padding(start = 6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // O pedir que se añada a la biblioteca para todos
        com.bestrong.mobile.community.ProposalNudge(
            R.string.ideas_nudge_exercise,
            request = com.bestrong.mobile.community.ProposalRequest(category = com.bestrong.mobile.community.ProposalCategory.EXERCISE, title = query),
        )
    }
}

@Composable
private fun SortChip(selected: ExerciseSort, onSelect: (ExerciseSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label: @Composable (ExerciseSort) -> String = {
        stringResource(
            when (it) {
                ExerciseSort.RECENT -> R.string.sort_recent
                ExerciseSort.NAME -> R.string.sort_name
                ExerciseSort.MOST_USED -> R.string.sort_most_used
            },
        )
    }
    Column {
        LibChip(label(selected), selected != ExerciseSort.RECENT, { open = true }, icon = Icons.Default.SwapVert)
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ExerciseSort.entries.forEach { s -> DropdownMenuItem(text = { Text(label(s)) }, onClick = { onSelect(s); open = false }) }
        }
    }
}

@Composable
private fun <T> EnumFilter(label: String, values: List<T>, selected: T?, name: @Composable (T) -> String, onSelect: (T?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
        LibChip(if (selected != null) name(selected) else label, selected != null, { open = true }, trailing = Icons.Default.ArrowDropDown)
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.all)) }, onClick = { onSelect(null); open = false })
            values.forEach { v -> DropdownMenuItem(text = { Text(name(v)) }, onClick = { onSelect(v); open = false }) }
        }
    }
}

/** Crear (initial = null) o editar un ejercicio personalizado; devuelve un borrador sin id definitivo. */
@Composable
fun ExerciseFormDialog(initial: Exercise?, onDismiss: () -> Unit, presetName: String = "", nameTaken: (String) -> Boolean = { false }, onSave: (Exercise) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: presetName) }
    var muscle by rememberSaveable { mutableStateOf(initial?.primaryMuscle ?: MuscleGroup.CHEST) }
    var secondary by rememberSaveable { mutableStateOf(initial?.secondaryMuscles.orEmpty()) }
    var equipment by rememberSaveable { mutableStateOf(initial?.equipment ?: Equipment.BARBELL) }
    var tracking by rememberSaveable { mutableStateOf(initial?.tracking ?: TrackingType.WEIGHT_REPS) }
    var unilateral by rememberSaveable { mutableStateOf(initial?.unilateral ?: false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.new_exercise else R.string.edit_exercise)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Un nombre repetido daría dos ejercicios iguales con historiales separados (y la importación elegiría uno)
                val taken = isNameTaken(name, nameTaken)
                OutlinedTextField(
                    name,
                    { name = it },
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                    isError = taken,
                    supportingText = takenHint(taken),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EnumFilter(stringResource(R.string.filter_muscle), MuscleGroup.entries, muscle, { it.label() }) { it?.let { m -> muscle = m } }
                    EnumFilter(stringResource(R.string.filter_equipment), Equipment.entries, equipment, { it.label() }) { it?.let { e -> equipment = e } }
                }
                Text(stringResource(R.string.track), style = MaterialTheme.typography.labelLarge)
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        TrackingType.WEIGHT_REPS to stringResource(R.string.track_weight_reps),
                        TrackingType.REPS_ONLY to stringResource(R.string.track_reps),
                        TrackingType.DURATION to stringResource(R.string.track_time),
                        TrackingType.DISTANCE to stringResource(R.string.track_distance),
                        TrackingType.CARDIO to stringResource(R.string.track_cardio),
                    )
                        .forEach { (t, l) -> FilterChip(selected = tracking == t, onClick = { tracking = t }, label = { Text(l) }) }
                }
                Text(stringResource(R.string.secondary_muscles_label), style = MaterialTheme.typography.labelLarge)
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MuscleGroup.entries.filter { it != muscle }.forEach { m ->
                        FilterChip(
                            selected = m in secondary,
                            onClick = { secondary = if (m in secondary) secondary - m else secondary + m },
                            label = { Text(m.label()) },
                        )
                    }
                }
                Row(Modifier.toggleable(value = unilateral, role = androidx.compose.ui.semantics.Role.Switch) { unilateral = it }, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.unilateral_exercise), Modifier.weight(1f))
                    Switch(checked = unilateral, onCheckedChange = null)
                }
            }
        },
        confirmButton = {
            Button(enabled = canSaveName(name, nameTaken), onClick = {
                val base = initial ?: Exercise(id = "", name = "", primaryMuscle = muscle, isCustom = true)
                onSave(
                    base.copy(
                        name = name.trim(),
                        primaryMuscle = muscle,
                        secondaryMuscles = secondary.filter { it != muscle },
                        equipment = equipment,
                        tracking = tracking,
                        unilateral = unilateral,
                    ),
                )
            }) { Text(stringResource(if (initial == null) R.string.action_create else R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Micrófono para buscar por voz (solo si el móvil tiene reconocimiento de voz). */
@Composable
private fun VoiceSearchButton(onResult: (String) -> Unit) {
    val context = LocalContext.current
    val prompt = stringResource(R.string.voice_search_prompt)
    val intent = remember(prompt) {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }
    val available = remember { intent.resolveActivity(context.packageManager) != null }
    if (!available) return
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(onResult)
    }
    IconButton(onClick = { runCatching { launcher.launch(intent) } }) { Icon(Icons.Default.Mic, stringResource(R.string.voice_search)) }
}

private fun isNameTaken(name: String, nameTaken: (String) -> Boolean): Boolean = name.isNotBlank() && nameTaken(name.trim())

private fun canSaveName(name: String, nameTaken: (String) -> Boolean): Boolean = name.isNotBlank() && !nameTaken(name.trim())

/** Aviso bajo el nombre si ya existe (null = sin texto de apoyo). */
private fun takenHint(taken: Boolean): (@Composable () -> Unit)? = if (taken) {
    { Text(stringResource(R.string.exercise_name_taken)) }
} else {
    null
}

/** Lado de la imagen de cada ejercicio en la lista. */
private val LIBRARY_IMAGE_SIZE = 64.dp
