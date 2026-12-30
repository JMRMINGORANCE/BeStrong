package com.bestrong.mobile.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.util.WeightUnit
import com.bestrong.mobile.feature.exercises.R as LibR
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.formatShortDate
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.workout.describeSet

/** Favoritos que se enseñan arriba de la biblioteca (el resto, con «Ver los N»). */
private const val FAVORITES_PREVIEW = 3

/** Músculos que se ven sin desplegar «Ver todos». */
private const val MUSCLES_FOLDED = 6

/** Teselas de músculo por fila. */
private const val MUSCLE_COLUMNS = 3
private const val LARGE_FONT_SCALE = 1.3f

/**
 * Biblioteca → Ejercicios sin buscar ni filtrar: «Por músculo» (una tesela por músculo con cuántos ejercicios tiene;
 * tocarla filtra la lista), «Tus favoritos» (los primeros y «Ver los N») y el título de la lista completa.
 */
internal fun LazyGridScope.browseSections(
    all: List<Exercise>,
    favorites: Set<String>,
    onMuscle: (MuscleGroup) -> Unit,
    onAllFavorites: () -> Unit,
    favoriteRow: @Composable (Exercise) -> Unit,
) {
    val full: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope) -> GridItemSpan = { GridItemSpan(it.maxLineSpan) }
    // Los músculos con más ejercicios primero; plegados, solo los seis primeros
    val byMuscle = MuscleGroup.entries.mapNotNull { m -> all.filter { it.primaryMuscle == m }.takeIf { it.isNotEmpty() }?.let { m to it } }
        .sortedByDescending { it.second.size }
    if (byMuscle.isNotEmpty()) {
        item(key = "browse-muscles", span = full) {
            var expanded by rememberSaveable { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LibSectionTitle(stringResource(LibR.string.aur_lib_by_muscle)) {
                    if (byMuscle.size > MUSCLES_FOLDED) {
                        LibLink(stringResource(if (expanded) LibR.string.aur_lib_see_less else LibR.string.aur_lib_see_all)) { expanded = !expanded }
                    }
                }
                MuscleTiles(if (expanded) byMuscle else byMuscle.take(MUSCLES_FOLDED), onMuscle)
            }
        }
    }
    val favs = all.filter { it.id in favorites }
    if (favs.isNotEmpty()) {
        item(key = "browse-favs-title", span = full) {
            LibSectionTitle(stringResource(LibR.string.aur_lib_your_favorites)) {
                if (favs.size > FAVORITES_PREVIEW) LibLink(stringResource(LibR.string.aur_lib_see_all_n, favs.size), onAllFavorites)
            }
        }
        favs.take(FAVORITES_PREVIEW).forEach { ex -> item(key = "browse-fav-${ex.id}", span = full) { favoriteRow(ex) } }
    }
    item(key = "browse-all-title", span = full) { LibSectionTitle(stringResource(LibR.string.aur_lib_all_exercises)) }
}

/**
 * Rejilla de músculos: tres por fila (dos con letra del sistema grande, para que no se corten «Cuádriceps» ni
 * «14 ejercicios»), con la imagen de uno de sus ejercicios, el nombre y cuántos hay.
 */
@Composable
private fun MuscleTiles(byMuscle: List<Pair<MuscleGroup, List<Exercise>>>, onMuscle: (MuscleGroup) -> Unit) {
    val columns = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > LARGE_FONT_SCALE) 2 else MUSCLE_COLUMNS
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        byMuscle.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (m, list) ->
                    LibCard(Modifier.weight(1f), onClick = { onMuscle(m) }, contentPadding = 14.dp, spacing = 10.dp) {
                        ExerciseThumb(list.first(), 44.dp)
                        Column {
                            Text(m.label(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                pluralStringResource(R.plurals.exercise_count, list.size, list.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                // Huecos de la última fila, para que las teselas no se estiren
                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** Fila de un favorito: imagen, nombre, «músculo · material», la última vez con su mejor serie y la estrella. */
@Composable
internal fun FavoriteRow(ex: Exercise, last: Pair<Long, WorkoutSet>?, vm: ExercisesViewModel, unit: WeightUnit, onClick: () -> Unit) {
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val lastLine = last?.let { (date, set) -> stringResource(R.string.exercise_last_time, formatShortDate(date), describeSet(set, ex, unit, vm.weightFactor(ex))) }
    LibCard(onClick = onClick, contentPadding = 0.dp) {
        Row(
            Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ExerciseThumb(ex, 56.dp)
            ExerciseTexts(ex.displayName(), "${ex.primaryMuscle.label()} · ${ex.equipment.label()}", lastLine, Modifier.weight(1f))
            FavoriteStar(ex, ex.id in favorites) { vm.toggleFavorite(ex.id) }
        }
    }
}
