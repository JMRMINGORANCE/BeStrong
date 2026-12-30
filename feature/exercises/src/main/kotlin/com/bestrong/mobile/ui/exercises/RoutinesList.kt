package com.bestrong.mobile.ui.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.Routine
import com.bestrong.core.training.ProgramSession
import com.bestrong.mobile.feature.exercises.R as LibR
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.appLanguage
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.kickerCase

/**
 * Biblioteca → Rutinas: arriba, el programa que sigues (si sigues uno); debajo «Mis rutinas» en tarjetas de dos
 * columnas, agrupadas por carpeta (las sueltas primero). Tocar una la abre en el editor; «Nueva rutina» crea otra.
 */
@Composable
fun RoutinesList(
    routines: List<Routine>,
    onEditRoutine: (String?) -> Unit,
    modifier: Modifier = Modifier,
    /** Última vez que se hizo cada rutina (id → fecha). */
    lastDone: Map<String, Long> = emptyMap(),
    /** Programa activo y la sesión que toca (null = ninguno). */
    program: ProgramSession? = null,
    /** «Programas listos» y «Crear programa»: abren los clásicos o el creador (null = sin el bloque). */
    programs: ProgramActions? = null,
) {
    val byFolder = routines.groupBy { it.folder?.takeIf { f -> f.isNotBlank() } }.toList().sortedBy { (folder, _) -> folder != null }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val full: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope) -> GridItemSpan = { GridItemSpan(it.maxLineSpan) }
        program?.let { p -> item(key = "program", span = full) { ProgramHero(p) } }
        programs?.let { actions ->
            item(key = "programs-title", span = full) { LibSectionTitle(stringResource(LibR.string.aur_lib_programs)) }
            item(key = "programs-ready") {
                ProgramTile(Icons.Outlined.AutoAwesome, stringResource(LibR.string.aur_lib_ready_programs), stringResource(LibR.string.aur_lib_ready_programs_body), actions.onReady)
            }
            item(key = "programs-create") {
                ProgramTile(Icons.Outlined.Tune, stringResource(LibR.string.aur_lib_create_program), stringResource(LibR.string.aur_lib_create_program_body), actions.onCreate)
            }
        }
        item(key = "title", span = full) {
            LibSectionTitle(stringResource(LibR.string.aur_lib_my_routines)) { NewRoutineButton { onEditRoutine(null) } }
        }
        if (routines.isEmpty()) {
            item(key = "empty", span = full) {
                Text(
                    stringResource(R.string.enf_lib_no_routines),
                    Modifier.padding(vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        byFolder.forEach { (folder, list) ->
            // Solo se rotula la carpeta cuando hay carpetas (si todas van sueltas, sobra el título)
            if (folder != null || byFolder.size > 1) {
                item(key = "folder-$folder", span = full) {
                    Text(
                        (folder ?: stringResource(R.string.enf_lib_no_folder)).kickerCase(),
                        Modifier.padding(top = 8.dp).semantics { heading() },
                        style = KickerStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(list, key = { it.id }) { r -> RoutineCard(r, lastDone[r.id]) { onEditRoutine(r.id) } }
        }
    }
}

/** Lo que abren las teselas de programas de la Biblioteca. */
data class ProgramActions(val onReady: () -> Unit, val onCreate: () -> Unit)

/** Tesela de programas: icono en su cuadro teñido, título y una línea de explicación. */
@Composable
private fun ProgramTile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, onClick: () -> Unit) {
    LibCard(Modifier.semantics { role = Role.Button }, onClick = onClick, contentPadding = 16.dp, spacing = 10.dp) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(22.dp), tint = linkColor())
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** «+ Nueva rutina»: píldora teñida del color de acción. */
@Composable
private fun NewRoutineButton(onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.heightIn(min = 48.dp).clip(CircleShape).background(scheme.primaryContainer).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Default.Add, null, Modifier.size(20.dp), tint = linkColor())
        Text(stringResource(R.string.enf_lib_new_routine), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = linkColor(), maxLines = 1)
    }
}

/**
 * Tarjeta del programa activo: nombre grande, días por semana y semana del ciclo, la barra de semanas y la sesión
 * que toca después.
 */
@Composable
private fun ProgramHero(session: ProgramSession) {
    val lang = appLanguage()
    val program = session.program
    com.bestrong.mobile.ui.components.HeroCard {
        val onHero = androidx.compose.material3.LocalContentColor.current
        Text(stringResource(LibR.string.aur_lib_your_program).kickerCase(), style = KickerStyle, color = onHero.copy(alpha = 0.85f))
        Text(program.name(lang), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val days = pluralStringResource(LibR.plurals.aur_lib_program_days, program.daysPerWeek, program.daysPerWeek)
        val stage = if (program.weeksPerCycle > 1) {
            stringResource(LibR.string.aur_lib_program_week, session.week, program.weeksPerCycle)
        } else {
            stringResource(LibR.string.aur_lib_program_session, session.completedSessions + 1)
        }
        Text("$days · $stage", style = MaterialTheme.typography.bodyMedium, fontFamily = FigureFont, color = onHero.copy(alpha = 0.9f))
        if (program.weeksPerCycle > 1) WeekSegments(session.week, program.weeksPerCycle, onHero)
        Column(
            Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(onHero.copy(alpha = 0.16f)).padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(stringResource(LibR.string.aur_lib_next), style = MaterialTheme.typography.labelMedium, color = onHero.copy(alpha = 0.85f))
            Text(session.routine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Barra de semanas del ciclo: las hechas llenas, la actual a medias y las que faltan apagadas. */
@Composable
private fun WeekSegments(week: Int, total: Int, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(total) { i ->
            val alpha = when {
                i + 1 < week -> 1f
                i + 1 == week -> 0.7f
                else -> 0.25f
            }
            Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(color.copy(alpha = alpha)))
        }
    }
}

/** Una rutina: nombre (con su emoji), cuántos ejercicios, el reparto por músculos y cuándo se hizo por última vez. */
@Composable
private fun RoutineCard(r: Routine, lastDone: Long?, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val muscles = r.exercises.groupingBy { it.exercise.primaryMuscle }.eachCount().entries.sortedByDescending { it.value }.take(3)
    LibCard(onClick = onClick, contentPadding = 16.dp, spacing = 8.dp) {
        Column {
            Text(r.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    pluralStringResource(R.plurals.exercise_count, r.exercises.size, r.exercises.size),
                    com.bestrong.mobile.ui.components.routineDaysLabel(r.days),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FigureFont,
                color = scheme.onSurfaceVariant,
            )
        }
        if (muscles.isNotEmpty()) MuscleSplit(muscles.map { it.key to it.value })
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Outlined.Schedule, null, Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
            Text(lastDoneText(lastDone), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Barra con el peso de cada músculo en la rutina y sus nombres debajo («Pecho · Espalda · Hombros»). */
@Composable
private fun MuscleSplit(muscles: List<Pair<MuscleGroup, Int>>) {
    val scheme = MaterialTheme.colorScheme
    val shades = listOf(linkColor(), scheme.primary, scheme.surfaceContainerHighest)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            muscles.forEachIndexed { i, (_, n) -> Box(Modifier.weight(n.toFloat()).height(5.dp).clip(CircleShape).background(shades[i])) }
        }
        Text(
            muscles.map { it.first.label() }.joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** «Hoy», «Ayer», «Hace 5 días» o «Sin estrenar». */
@Composable
private fun lastDoneText(epochMs: Long?): String {
    if (epochMs == null) return stringResource(LibR.string.aur_lib_not_done_yet)
    val zone = java.time.ZoneId.systemDefault()
    val day = java.time.Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
    val days = java.time.temporal.ChronoUnit.DAYS.between(day, java.time.LocalDate.now(zone)).toInt().coerceAtLeast(0)
    return when (days) {
        0 -> stringResource(LibR.string.aur_lib_today)
        1 -> stringResource(LibR.string.aur_lib_yesterday)
        else -> pluralStringResource(LibR.plurals.aur_lib_days_ago, days, days)
    }
}
