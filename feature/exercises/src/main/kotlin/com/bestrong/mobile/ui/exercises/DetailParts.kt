package com.bestrong.mobile.ui.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.SetType
import com.bestrong.core.model.Workout
import com.bestrong.core.stats.PersonalRecord
import com.bestrong.core.stats.RecordType
import com.bestrong.core.util.formatVolume
import com.bestrong.mobile.feature.exercises.R as LibR
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.ChartPoint
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.formatShortDate
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.kickerCase
import com.bestrong.mobile.ui.workout.describeSet
import com.bestrong.mobile.ui.workout.setRemark

/** Panel de la ficha: el de siempre, con el borde fino de Aurora. */
@Composable
internal fun DetailPanel(modifier: Modifier = Modifier, contentPadding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    com.bestrong.mobile.ui.components.Panel(modifier.cardBorder(), contentPadding = contentPadding, content = content)
}

/** Nombre grande del ejercicio y sus datos en píldoras: músculo principal (teñido), material y secundarios. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExerciseTitleBlock(exercise: Exercise) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            exercise.displayName(),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            LibTag(exercise.primaryMuscle.label(), accent = true)
            LibTag(exercise.equipment.label())
            exercise.secondaryMuscles.takeIf { it.isNotEmpty() }?.let { list ->
                Text(
                    stringResource(R.string.secondary_muscles, list.map { it.label() }.joinToString()).trim().trimStart('·').trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Pastilla verde (o neutra si no sube) con el cambio de la gráfica: «+4 kg desde el 3 oct». */
@Composable
internal fun ChangePill(points: List<ChartPoint>, format: (Double) -> String) {
    if (points.size < 2) return
    val d = points.last().value - points.first().value
    val sign = when {
        d > 0 -> "+"
        d < 0 -> "−"
        else -> "="
    }
    val text = stringResource(R.string.chart_change_since, if (d == 0.0) sign else sign + format(kotlin.math.abs(d)), points.first().label)
    val up = d > 0
    val scheme = MaterialTheme.colorScheme
    Text(
        text,
        Modifier.clip(CircleShape).background(if (up) scheme.tertiaryContainer else scheme.surfaceContainerHigh).padding(horizontal = 10.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        fontFamily = FigureFont,
        color = if (up) doneTextColor() else scheme.onSurfaceVariant,
        maxLines = 2,
    )
}

/** Verde de «hecho» legible: el propio en oscuro; en claro, el texto sobre su fondo teñido. */
@Composable
private fun doneTextColor() = MaterialTheme.colorScheme.let { if (com.bestrong.mobile.ui.theme.LocalScreenColor.current.luminance() < 0.5f) enfoque.done else it.onTertiaryContainer }

/** Cifra grande con su unidad pequeña al lado («96 kg»). */
@Composable
internal fun BigFigure(value: String, unit: String?) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(value, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, fontFamily = FigureFont, letterSpacing = (-1.5).sp, maxLines = 1)
        unit?.let {
            Text(it, style = MaterialTheme.typography.titleLarge, fontFamily = FigureFont, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
        }
    }
}

/** Resumen hablado de una gráfica: «De 80 kg (3 mar) a 95 kg (2 jun), máximo 97 kg, subiendo». */
@Composable
internal fun chartSpoken(points: List<ChartPoint>, format: (Double) -> String): String {
    if (points.isEmpty()) return ""
    val first = points.first()
    val last = points.last()
    val trend = stringResource(
        when {
            last.value > first.value * 1.01 -> R.string.chart_trend_up
            last.value < first.value * 0.99 -> R.string.chart_trend_down
            else -> R.string.chart_trend_flat
        },
    )
    return stringResource(R.string.chart_summary, format(first.value), first.label, format(last.value), last.label, format(points.maxOf { it.value }), trend)
}

/**
 * Una sesión reciente: la fecha en un cuadradito, la mejor serie y la rutina con sus series, y el volumen a la
 * derecha. La nota del día va siempre; tocarla despliega todas las series.
 */
@Composable
internal fun SessionCard(w: Workout, exercise: Exercise, note: String?, factor: Int) {
    val unit = LocalWeightUnit.current
    val scheme = MaterialTheme.colorScheme
    var open by rememberSaveable(w.id) { mutableStateOf(false) }
    val sets = w.exercises.filter { it.exercise.id == exercise.id }.flatMap { it.sets }
    val work = sets.filter { it.type != SetType.WARMUP }
    val best = work.filter { it.completed }.ifEmpty { work }.ifEmpty { sets }
        .maxWithOrNull(compareBy({ it.estimatedOneRepMax }, { it.weightKg }, { it.reps }, { it.durationSec }))
    val volume = sets.filter { it.completed }.sumOf { it.volume }
    LibCard(
        onClick = { open = !open },
        onClickLabel = stringResource(if (open) LibR.string.aur_lib_hide_sets else LibR.string.aur_lib_show_sets),
        contentPadding = 14.dp,
        spacing = 8.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DateTile(w.startedAtEpochMs)
            Column(Modifier.weight(1f)) {
                Text(best?.let { describeSet(it, exercise, unit, factor) } ?: w.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, fontFamily = FigureFont, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    w.name + " · " + pluralStringResource(R.plurals.n_sets_count, work.size, work.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (volume > 0) {
                Column(Modifier.widthIn(max = 120.dp), horizontalAlignment = Alignment.End) {
                    Text(unit.formatVolume(volume), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, fontFamily = FigureFont, maxLines = 1)
                    Text(stringResource(LibR.string.aur_lib_volume), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
        // Notas de ese día para el ejercicio («hombro cargado», «agarre más abierto»…)
        note?.let { Text("✎ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary) }
        if (open) SessionSets(sets, exercise, factor)
    }
}

/** Todas las series de esa sesión, numeradas, con su 1RM estimado y sus observaciones. */
@Composable
private fun SessionSets(sets: List<com.bestrong.core.model.WorkoutSet>, exercise: Exercise, factor: Int) {
    val unit = LocalWeightUnit.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        sets.forEachIndexed { i, set ->
            Text(
                "${i + 1}. ${describeSet(set, exercise, unit, factor)}" + if (set.estimatedOneRepMax > 0) stringResource(R.string.set_line_1rm, unit.format(set.estimatedOneRepMax * factor)) else "",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FigureFont,
            )
            setRemark(set)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** «22 / dic» en un cuadradito. */
@Composable
private fun DateTile(epochMs: Long) {
    val date = java.time.Instant.ofEpochMilli(epochMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val month = java.time.format.DateTimeFormatter.ofPattern("MMM", androidx.compose.ui.platform.LocalConfiguration.current.locales[0]).format(date).trimEnd('.')
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.widthIn(min = 48.dp).cardBorder(shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = FigureFont, maxLines = 1)
        Text(month, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/**
 * Bloque ámbar de récords: una tesela por récord (peso, reps, volumen y, si se pide, 1RM) con su fecha. Ámbar =
 * récord, como en el resto de la app.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecordsBlock(records: Map<RecordType, PersonalRecord>, factor: Int, types: List<RecordType>, title: String) {
    val shown = types.mapNotNull { t -> records[t]?.let { t to it } }
    if (shown.isEmpty()) return
    val record = enfoque.record
    val shape = MaterialTheme.shapes.large
    Column(
        Modifier.fillMaxWidth().border(1.dp, record.copy(alpha = 0.35f), shape).clip(shape).background(record.copy(alpha = 0.12f)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.EmojiEvents, null, Modifier.size(18.dp), tint = recordTextColor())
            Text(title.kickerCase(), Modifier.semantics { heading() }, style = KickerStyle, color = recordTextColor())
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = if (shown.size == 4) 2 else 3) {
            shown.forEach { (type, pr) -> RecordTile(type, pr, factor, Modifier.weight(1f)) }
        }
    }
}

/** Ámbar para cifras de récord: el propio en oscuro; en claro, el texto del tema (el ámbar no contrasta sobre claro). */
@Composable
private fun recordTextColor() = MaterialTheme.colorScheme.let { if (com.bestrong.mobile.ui.theme.LocalScreenColor.current.luminance() < 0.5f) enfoque.record else it.onSurface }

@Composable
private fun RecordTile(type: RecordType, pr: PersonalRecord, factor: Int, modifier: Modifier) {
    val unit = LocalWeightUnit.current
    val label = when (type) {
        RecordType.HEAVIEST_WEIGHT -> stringResource(LibR.string.aur_lib_rec_weight)
        RecordType.MOST_REPS -> stringResource(LibR.string.aur_lib_rec_reps)
        RecordType.BEST_SET_VOLUME -> stringResource(LibR.string.aur_lib_rec_volume)
        RecordType.BEST_ONE_REP_MAX -> stringResource(LibR.string.aur_lib_rec_1rm)
    }
    val value = when (type) {
        RecordType.MOST_REPS -> pr.value.toInt().let { n -> pluralStringResource(R.plurals.n_reps, n, n) }
        RecordType.BEST_SET_VOLUME -> unit.formatVolume(pr.value)
        else -> unit.format(pr.value * factor, withUnit = true)
    }
    Column(
        modifier.widthIn(min = 92.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.7f)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, fontFamily = FigureFont, color = recordTextColor(), maxLines = 2)
        Text(formatShortDate(pr.dateEpochMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** Selector pequeño de métrica de la gráfica (1RM, Peso máx., Volumen, Reps) en píldoras. */
@Composable
internal fun MetricChips(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, l -> LibChip(l, selected == i, { onSelect(i) }) }
    }
}
