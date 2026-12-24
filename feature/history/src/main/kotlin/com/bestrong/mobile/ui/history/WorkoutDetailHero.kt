package com.bestrong.mobile.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.core.model.Workout
import com.bestrong.core.stats.PersonalRecord
import com.bestrong.core.stats.RecordType
import com.bestrong.core.stats.WorkoutStats
import com.bestrong.core.stats.formatValue
import com.bestrong.core.util.formatDuration
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.exerciseLabel
import com.bestrong.mobile.ui.components.formatDate
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.isAurora
import com.bestrong.mobile.ui.theme.kickerCase

/**
 * La tarjeta principal del detalle: «✓ Completado», el nombre en grande, la fecha y el gimnasio, y las cifras
 * (duración, volumen, series y, si los hubo, récords en ámbar). En Aurora, con un degradado violeta suave.
 */
@Composable
internal fun DetailHero(w: Workout, recordCount: Int, vm: HistoryViewModel) {
    val aurora = isAurora
    val shape = MaterialTheme.shapes.extraLarge
    val scheme = MaterialTheme.colorScheme
    val background = if (aurora) Brush.linearGradient(listOf(scheme.primaryContainer, scheme.surfaceContainer)) else SolidColor(scheme.surfaceContainer)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(background)
            .then(if (aurora) Modifier.border(1.dp, scheme.primary.copy(alpha = 0.2f), shape) else Modifier)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Check, null, Modifier.size(14.dp), tint = enfoque.done)
                Text(stringResource(R.string.aur_progreso_completed).kickerCase(), Modifier.padding(start = 6.dp), style = KickerStyle, color = enfoque.done)
            }
            Text(
                w.name,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(formatDate(w.startedAtEpochMs), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            WorkoutGymLine(w, vm)
        }
        HeroFigures(w, recordCount)
    }
}

/** Duración, volumen, series y récords: cuatro cifras en fila. */
@Composable
private fun HeroFigures(w: Workout, recordCount: Int) {
    val unit = LocalWeightUnit.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FigureCell(formatDuration(w.durationSeconds()), stringResource(R.string.stat_duration), Modifier.weight(1f))
        FigureCell(unit.formatVolume(w.totalVolume), stringResource(R.string.stat_volume), Modifier.weight(1f))
        FigureCell("${w.completedSetCount}", stringResource(R.string.stat_sets), Modifier.weight(1f))
        if (recordCount > 0) {
            FigureCell("$recordCount", pluralStringResource(R.plurals.aur_progreso_records_label, recordCount), Modifier.weight(1f), record = true)
        }
    }
}

/** Una cifra con su etiqueta debajo; la de récords, en ámbar. La cifra encoge antes de cortarse. */
@Composable
internal fun FigureCell(value: String, label: String, modifier: Modifier = Modifier, record: Boolean = false) {
    val shape = MaterialTheme.shapes.small
    val recordColor = enfoque.record
    val scheme = MaterialTheme.colorScheme
    val fill = when {
        record -> recordColor.copy(alpha = 0.16f)
        isAurora -> scheme.surface.copy(alpha = 0.45f)
        else -> scheme.surfaceContainerHigh
    }
    Column(
        modifier.clearAndSetSemantics { contentDescription = "$label: $value" }
            .clip(shape).background(fill)
            .then(if (record) Modifier.border(1.dp, recordColor.copy(alpha = 0.3f), shape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val style = MaterialTheme.typography.titleLarge
        androidx.compose.foundation.text.BasicText(
            value,
            style = style.copy(fontFamily = FigureFont, fontWeight = FontWeight.Bold, color = if (record) recordColor else scheme.onSurface),
            maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = style.fontSize),
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (record) recordColor else scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Pulso medio y máximo y calorías (del reloj o estimadas), con de dónde salen. */
@Composable
internal fun HeartFigures(w: Workout) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            w.avgHeartRate?.let { FigureCell(stringResource(R.string.bpm_value, it), stringResource(R.string.stat_avg_hr), Modifier.weight(1f)) }
            w.maxHeartRate?.let { FigureCell(stringResource(R.string.bpm_value, it), stringResource(R.string.stat_max_hr), Modifier.weight(1f)) }
            w.calories?.let { FigureCell((if (w.caloriesEstimated) "≈" else "") + stringResource(R.string.kcal_value, it), stringResource(R.string.stat_calories), Modifier.weight(1f)) }
        }
        if (w.caloriesSource != null || w.activeCalories != null) {
            caloriesSourceLine(w)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** Los récords de la sesión, en una tarjeta ámbar. */
@Composable
internal fun DetailRecords(w: Workout, records: List<PersonalRecord>, vm: HistoryViewModel) {
    val unit = LocalWeightUnit.current
    val recordColor = enfoque.record
    val shape = MaterialTheme.shapes.large
    Column(
        Modifier.fillMaxWidth().clip(shape).background(recordColor.copy(alpha = 0.12f)).border(1.dp, recordColor.copy(alpha = 0.3f), shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.EmojiEvents, null, Modifier.size(24.dp), tint = recordColor)
            Text(
                pluralStringResource(R.plurals.n_records, records.size, records.size),
                Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = recordColor,
            )
        }
        records.forEach {
            // Con «suma de las dos mancuernas», el peso y el 1RM del par, como en las series (también en los propios)
            val ex = w.exercises.firstOrNull { e -> e.exercise.id == it.exerciseId }?.exercise
            val pairs = it.type == RecordType.HEAVIEST_WEIGHT || it.type == RecordType.BEST_ONE_REP_MAX
            val factor = if (pairs && ex != null) vm.weightFactor(ex) else 1
            Text(stringResource(R.string.record_line, it.exerciseLabel(), it.type.label(), it.type.formatValue(it.value * factor, unit)), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Músculos con más de este número no caben en la barra con su leyenda: se juntan los últimos. */
private const val MAX_MUSCLES = 6

/**
 * «Músculos trabajados»: una barra partida con las series de cada músculo (las mismas cuentas que la semana: sin
 * calentamientos ni cardio y los secundarios a medias) y su leyenda. Nada si no hay series de fuerza.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MusclesWorkedCard(w: Workout) {
    val perMuscle = remember(w) { WorkoutStats.setsPerMuscle(listOf(w), 0L).entries.sortedByDescending { it.value }.take(MAX_MUSCLES) }
    if (perMuscle.isEmpty()) return
    val primary = MaterialTheme.colorScheme.primary
    val colors = perMuscle.indices.map { i -> primary.copy(alpha = 1f - i * 0.14f) }
    val labels = perMuscle.map { (m, sets) -> m.label() + " " + formatSets(sets) }
    ProgressCard(contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.aur_progreso_muscles_worked), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.aur_progreso_sets_label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val description = labels.joinToString()
        Row(Modifier.fillMaxWidth().height(12.dp).semantics { contentDescription = description }, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            perMuscle.forEachIndexed { i, (_, sets) ->
                Box(Modifier.weight(sets.toFloat().coerceAtLeast(0.1f)).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(colors[i]))
            }
        }
        FlowRow(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            labels.forEachIndexed { i, text -> LegendItem(colors[i], text) }
        }
    }
}

@Composable
private fun LegendItem(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 8 o 7,5 (sin «,0»), con el separador decimal del idioma. */
private fun formatSets(sets: Double): String = "%.1f".format(sets).removeSuffix(",0").removeSuffix(".0")
