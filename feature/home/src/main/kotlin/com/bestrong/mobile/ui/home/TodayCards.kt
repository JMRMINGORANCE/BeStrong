package com.bestrong.mobile.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.core.model.Routine
import com.bestrong.core.model.RoutineExercise
import com.bestrong.core.model.Workout
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.core.training.ProgramSession
import com.bestrong.core.util.WeightUnit
import com.bestrong.core.util.formatDuration
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.RestState
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.rememberNow
import com.bestrong.mobile.ui.components.spokenAs
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.LocalAppearance
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.kickerCase

/**
 * Tarjeta de «Enfoque»: superficie lisa y esquinas suaves, sin degradados. En Bento es una tesela (más redonda y sin
 * borde); en Aurora, esquinas grandes con un filo fino. Con [hero], el bloque destacado del color de acción con el
 * texto encima en su color (lo que toca hoy, el entreno abierto) y, en Aurora, unos aros que asoman por la esquina.
 */
@Composable
internal fun EnfoqueCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, hero: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val soft = LocalAppearance.current.style.isSoft
    val aurora = com.bestrong.mobile.ui.theme.isAurora
    val shape = when {
        aurora && hero -> MaterialTheme.shapes.extraLarge
        aurora -> MaterialTheme.shapes.large
        soft -> MaterialTheme.shapes.extraLarge
        else -> RoundedCornerShape(16.dp)
    }
    val rings = scheme.onPrimary.copy(alpha = HERO_RINGS_ALPHA)
    Column(
        modifier
            .fillMaxWidth()
            .then(if (hero) Modifier.clip(shape).background(scheme.primary) else Modifier.cardSurface(shape))
            .then(if (hero && aurora) Modifier.drawBehind { heroRings(rings) } else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(if (soft) 18.dp else 14.dp),
    ) {
        val scope = this
        if (hero) com.bestrong.mobile.ui.components.HeroColors { scope.content() } else content()
    }
}

private const val HERO_RINGS_ALPHA = 0.22f

/** Etiqueta pequeña en mayúsculas encima de un título. */
@Composable
internal fun Kicker(text: String, modifier: Modifier = Modifier) {
    Text(text.kickerCase(), modifier, style = KickerStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Minutos que se tarda, más o menos, en una rutina (series × 40 s + descansos). */
internal fun Routine.estimatedMinutes(): Int = (WorkoutEditor.estimatedRemainingSeconds(toWorkout(0)) + 59) / 60

/** «Hoy toca»: la sesión del programa activo con sus cargas. */
@Composable
fun TodayCard(session: ProgramSession, onStart: () -> Unit, onStopProgram: () -> Unit, onStartWatch: (() -> Unit)? = null, lastDays: Int? = null) {
    val label = if (session.program.weeksPerCycle > 1) {
        stringResource(R.string.today_cycle_week, session.cycle, session.week, session.program.weeksPerCycle)
    } else {
        stringResource(R.string.today_session_n, session.completedSessions + 1)
    }
    TodayRoutineCard(
        kicker = stringResource(R.string.today_title),
        routine = session.routine,
        lastDays = lastDays,
        onStart = onStart,
        onStartWatch = onStartWatch,
        detail = label,
        menu = { close -> DropdownMenuItem(text = { Text(stringResource(R.string.program_stop)) }, onClick = { close(); onStopProgram() }) },
    )
}

/** Sin programa: sugerencia de la rutina que toca (la que lleva más tiempo sin hacerse). */
@Composable
fun SuggestedRoutineCard(routine: Routine, onStart: () -> Unit, onStartWatch: (() -> Unit)? = null, lastDays: Int? = null) {
    TodayRoutineCard(stringResource(R.string.today_suggested), routine, lastDays, onStart, onStartWatch)
}

/**
 * La tarjeta de lo que toca (rediseño Aurora): «HOY TOCA» pequeño, el nombre muy grande, ejercicios · minutos · semana,
 * los ejercicios en píldoras (con su carga) y, abajo, Empezar en blanco y el reloj.
 */
@Composable
private fun TodayRoutineCard(
    kicker: String,
    routine: Routine,
    lastDays: Int?,
    onStart: () -> Unit,
    onStartWatch: (() -> Unit)?,
    detail: String? = null,
    menu: (@Composable (close: () -> Unit) -> Unit)? = null,
) {
    EnfoqueCard(hero = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Kicker(kicker, Modifier.weight(1f))
            menu?.let { items -> CardMenu(items) }
        }
        Text(
            routine.displayName,
            Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.headlineLarge,
            fontSize = 30.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        TodayMeta(routine, detail, lastDays)
        ExerciseChips(routine.exercises, LocalWeightUnit.current, Modifier.padding(top = 12.dp))
        StartRow(onStart, onStartWatch, enabled = routine.exercises.isNotEmpty(), modifier = Modifier.padding(top = 14.dp)) {
            Icon(Icons.Default.PlayArrow, null)
            Text(stringResource(R.string.enf_home_start), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

/** «5 ejercicios · ≈ 55 min · Ciclo 1 · semana 2 de 4 · última vez hace 4 d». */
@Composable
private fun TodayMeta(routine: Routine, detail: String?, lastDays: Int?) {
    val minutes = remember(routine) { routine.estimatedMinutes() }
    val count = routine.exercises.size
    val parts = listOfNotNull(
        pluralStringResource(R.plurals.exercise_count, count, count),
        "≈ $minutes min".takeIf { minutes > 0 },
        detail,
        lastDays?.let { d -> stringResource(R.string.enf_home_last_time, daysAgo(d)) },
    )
    Text(parts.joinToString(" · "), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
}

/** Los primeros ejercicios en píldoras translúcidas («Press banca 4×8 · 60 kg») y «+3» con los que quedan. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ExerciseChips(exercises: List<RoutineExercise>, unit: WeightUnit, modifier: Modifier = Modifier) {
    if (exercises.isEmpty()) return
    androidx.compose.foundation.layout.FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        exercises.take(TODAY_SHOWN).forEach { re -> ExerciseChip(re, unit) }
        val more = exercises.size - TODAY_SHOWN
        if (more > 0) {
            val spoken = pluralStringResource(R.plurals.share_more_exercises, more, more)
            HeroChip(Modifier.clearAndSetSemantics { contentDescription = spoken }) { Text("+$more", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium) }
        }
    }
}

/**
 * Píldora translúcida sobre el bloque de acción: oscurece el violeta en vez de aclararlo, para que el texto blanco
 * siga por encima de 4,5:1 (aclarado se quedaba en 3,6:1 en Aurora oscuro).
 */
@Composable
private fun HeroChip(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier.heightIn(min = 32.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = CHIP_ALPHA)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

private const val CHIP_ALPHA = 0.16f

/** Un ejercicio de lo que toca: nombre y series×reps y, si tiene, la carga en negrita. */
@Composable
private fun ExerciseChip(re: RoutineExercise, unit: WeightUnit) {
    // Con «suma de las dos mancuernas», el total del par (lo mismo que saldrá al empezar)
    val f = com.bestrong.mobile.ui.components.pairFactor(re.exercise)
    val weights = re.sets.map { it.weightKg }.distinct()
    val reps = re.sets.map { it.reps }.distinct()
    val load = when {
        weights.all { it == 0.0 } -> ""
        weights.size == 1 -> unit.format(weights[0] * f, withUnit = true)
        else -> unit.format(weights.min() * f) + "–" + unit.format(weights.max() * f, withUnit = true)
    }
    HeroChip {
        Text(
            "${re.exercise.displayName()} ${re.sets.size}×${reps.joinToString("/")}",
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (load.isNotEmpty()) Text(load, Modifier.padding(start = 6.dp), fontFamily = FigureFont, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun CardMenu(items: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, stringResource(R.string.options)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { items { open = false } }
    }
}

/** «hoy» o «hace N d». */
@Composable
internal fun daysAgo(days: Int): String = if (days <= 0) stringResource(R.string.day_today) else stringResource(R.string.enf_home_days_ago, days)

/** «Empezar» grande en el color de acción y, al lado, el botón cuadrado del reloj. */
@Composable
internal fun StartRow(
    onStart: () -> Unit,
    onStartWatch: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(
            onClick = onStart,
            enabled = enabled,
            // Mínimo, no fijo: con letra grande el texto pasa a dos líneas sin cortarse
            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            shape = startShape(),
            colors = ButtonDefaults.buttonColors(containerColor = enfoque.action, contentColor = enfoque.onAction),
            content = content,
        )
        onStartWatch?.let { watch ->
            androidx.compose.material3.FilledIconButton(
                onClick = watch,
                modifier = Modifier.size(56.dp),
                shape = startShape(),
                colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    // Del color del texto de alrededor: legible también sobre el bloque de acción
                    contentColor = LocalContentColor.current,
                ),
            ) { Icon(Icons.Default.Watch, stringResource(R.string.rd_home_start_watch)) }
        }
    }
}

/** Esquinas de Empezar: más redondas en Aurora (18), como siempre en los demás estilos. */
@Composable
private fun startShape() = if (com.bestrong.mobile.ui.theme.isAurora) RoundedCornerShape(18.dp) else RoundedCornerShape(14.dp)

/** Hoy ya se entrenó: el cuadro verde con la marca, «Torso A hecho» y lo siguiente que toca (se puede empezar igual). */
@Composable
internal fun DoneTodayCard(done: Workout, next: Routine?, onStartNext: () -> Unit) {
    EnfoqueCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(enfoque.done.copy(alpha = DONE_TINT)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Check, null, tint = enfoque.done)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(stringResource(R.string.enf_home_done_today, done.name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                next?.let { r ->
                    Text(stringResource(R.string.enf_home_next, r.displayName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (next != null) {
                androidx.compose.material3.TextButton(onClick = onStartNext) { Text(stringResource(R.string.enf_home_start), fontWeight = FontWeight.Bold, color = accentText) }
            }
        }
    }
}

private const val DONE_TINT = 0.16f

/** El entreno abierto, lo primero de todo: «EN CURSO», el nombre grande, el avance en verde y «Continuar». */
@Composable
internal fun ActiveWorkoutCard(w: Workout, rest: RestState?, onOpenWorkout: () -> Unit) {
    val now = rememberNow()
    EnfoqueCard(onClick = onOpenWorkout, hero = true) {
        Kicker(stringResource(R.string.enf_home_in_progress))
        Text(
            w.name,
            Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            stringResource(R.string.home_in_progress_detail, formatDuration(w.durationSeconds(now)), w.completedSetCount, w.totalSetCount),
            fontFamily = FigureFont,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Descanso en marcha: se ve sin abrir el entreno
        rest?.let { r ->
            val left = ((r.endsAtEpochMs - now + 999) / 1000).coerceAtLeast(0)
            if (left > 0) stringResource(R.string.rest_title, formatDuration(left)).let { t -> Text(t, Modifier.padding(top = 4.dp).spokenAs(t), fontFamily = FigureFont, fontWeight = FontWeight.Bold) }
        }
        androidx.compose.material3.LinearProgressIndicator(
            progress = { if (w.totalSetCount == 0) 0f else w.completedSetCount.toFloat() / w.totalSetCount },
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).height(6.dp).clip(CircleShape),
            color = enfoque.done,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
        )
        StartRow(onOpenWorkout, onStartWatch = null) {
            Icon(Icons.Default.PlayArrow, null)
            Text(stringResource(R.string.action_continue), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

/** Ejercicios de la sesión de hoy que salen en píldoras (con su carga) en la tarjeta. */
private const val TODAY_SHOWN = 3
