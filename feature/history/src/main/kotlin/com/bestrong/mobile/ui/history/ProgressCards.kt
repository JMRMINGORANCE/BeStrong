package com.bestrong.mobile.ui.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bestrong.core.model.Workout
import com.bestrong.core.stats.PersonalRecord
import com.bestrong.core.stats.RecordType
import com.bestrong.core.stats.WorkoutStats
import com.bestrong.core.stats.formatValue
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.Panel
import com.bestrong.mobile.ui.components.exerciseLabel
import com.bestrong.mobile.ui.components.formatShortDate
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.isAurora
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Tarjeta de Progreso: el panel de siempre y, en Aurora, con su borde fino (las esquinas son las del tema). */
@Composable
internal fun ProgressCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = if (isAurora) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large) else Modifier
    Panel(modifier.then(border), onClick = onClick, contentPadding = contentPadding, onClickLabel = onClickLabel, content = content)
}

/** Semanas de la gráfica de volumen de Historial. */
private const val VOLUME_WEEKS = 8

/**
 * «Volumen semanal»: el de esta semana en grande, cuánto cambia frente a la anterior y la línea de las últimas
 * ocho semanas. Nada si en esas semanas no hay volumen.
 */
@Composable
internal fun WeeklyVolumeCard(history: List<Workout>) {
    val unit = LocalWeightUnit.current
    val weeks = remember(history) {
        val zone = ZoneId.systemDefault()
        WorkoutStats.weeklySummary(history, VOLUME_WEEKS, LocalDate.now(zone), zone)
    }
    if (weeks.none { it.volume > 0 }) return
    val current = weeks.last().volume
    val previous = weeks.getOrNull(weeks.size - 2)?.volume ?: 0.0
    val locale = LocalConfiguration.current.locales[0]
    val month = DateTimeFormatter.ofPattern("LLL", locale)
    ProgressCard(contentPadding = 18.dp) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.aur_progreso_weekly_volume), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    unit.formatVolume(current),
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = FigureFont,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (previous > 0) DeltaChip((current - previous) / previous)
        }
        val description = stringResource(R.string.aur_progreso_volume_chart, VOLUME_WEEKS)
        VolumeLine(weeks.map { it.volume }, Modifier.fillMaxWidth().height(72.dp).semantics { contentDescription = description })
        Row(Modifier.fillMaxWidth()) {
            Text(month.format(weeks.first().weekStart).replaceFirstChar { it.titlecase(locale) }, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(month.format(weeks.last().weekStart).replaceFirstChar { it.titlecase(locale) }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** «+18 %» en verde si sube; si baja o se queda igual, neutro (no es un fallo: la semana puede no haber acabado). */
@Composable
private fun DeltaChip(change: Double) {
    val locale = LocalConfiguration.current.locales[0]
    val percent = java.text.NumberFormat.getPercentInstance(locale).format(kotlin.math.abs(change))
    val up = change > 0
    val text = (
        if (up) {
            "+"
        } else if (change < 0) {
            "−"
        } else {
            ""
        }
        ) + percent
    val done = enfoque.done
    Text(
        text,
        Modifier.clip(CircleShape)
            .background(if (up) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge,
        fontFamily = FigureFont,
        fontWeight = FontWeight.SemiBold,
        color = if (up) done else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

/** Línea fina con el área suave debajo y un punto en el último valor (el de esta semana). */
@Composable
private fun VolumeLine(values: List<Double>, modifier: Modifier) {
    val line = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val max = values.max().takeIf { it > 0 } ?: 1.0
        val stroke = 3.dp.toPx()
        val top = stroke * 2
        val usable = size.height - top - stroke
        val points = values.mapIndexed { i, v ->
            Offset(i * size.width / (values.size - 1), top + usable * (1f - (v / max).toFloat()))
        }
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val area = Path().apply {
            addPath(path)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(area, line.copy(alpha = 0.18f))
        drawPath(path, line, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(line, radius = 5.dp.toPx(), center = points.last())
    }
}

/**
 * El último récord: en qué ejercicio, qué marca y cuándo. Tocarlo abre su entreno. Nada si aún no hay récords.
 */
@Composable
internal fun LatestRecordCard(history: List<Workout>, recordCounts: Map<String, Int>, vm: HistoryViewModel, onOpen: (String) -> Unit) {
    val latest = remember(history, recordCounts) { history.filter { recordCounts.getOrDefault(it.id, 0) > 0 }.maxByOrNull { it.startedAtEpochMs } } ?: return
    val records by produceState(emptyList<PersonalRecord>(), latest) { value = vm.recordsIn(latest) }
    val record = records.firstOrNull { it.type == RecordType.BEST_ONE_REP_MAX } ?: records.firstOrNull() ?: return
    val unit = LocalWeightUnit.current
    val exercise = latest.exercises.firstOrNull { it.exercise.id == record.exerciseId }?.exercise
    val pairs = record.type == RecordType.HEAVIEST_WEIGHT || record.type == RecordType.BEST_ONE_REP_MAX
    val factor = if (pairs && exercise != null) vm.weightFactor(exercise) else 1
    val recordColor = enfoque.record
    ProgressCard(onClick = { onOpen(latest.id) }, onClickLabel = stringResource(R.string.action_open), contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(MaterialTheme.shapes.extraSmall).background(recordColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.EmojiEvents, null, Modifier.size(22.dp), tint = recordColor) }
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.aur_progreso_latest_record, record.exerciseLabel()),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    record.type.label() + " " + record.type.formatValue(record.value * factor, unit) + " · " + formatShortDate(latest.startedAtEpochMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
