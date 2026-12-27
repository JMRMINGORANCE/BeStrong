package com.bestrong.mobile.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.model.BodyMeasurement
import com.bestrong.core.util.WeightUnit
import com.bestrong.core.util.formatWeight
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.ChartPoint
import com.bestrong.mobile.ui.components.LineChart
import com.bestrong.mobile.ui.components.SectionHeader
import com.bestrong.mobile.ui.components.formatShortDate
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.enfoque
import kotlin.math.abs

/** Periodos de la gráfica del peso: días hacia atrás (null = todo). */
private enum class WeightRange(val days: Long?, val label: Int) {
    MONTH(30, R.string.aur_profile_range_1m),
    QUARTER(91, R.string.aur_profile_range_3m),
    YEAR(365, R.string.aur_profile_range_1y),
    ALL(null, R.string.aur_profile_range_all),
}

private const val DAY_MS = 86_400_000L

/**
 * Medidas → la tarjeta del peso (Aurora): «PESO» con el periodo a la derecha, la última cifra en grande, el cambio en
 * el periodo (en verde si va hacia tu objetivo) y la meta, la gráfica y, debajo, la tendencia y el peso objetivo.
 * [points]: (fecha, kg) de la más antigua a la última.
 */
@Composable
internal fun WeightHero(vm: ProfileViewModel, points: List<Pair<Long, Double>>, unit: WeightUnit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var range by rememberSaveable { mutableStateOf(WeightRange.ALL) }
    val now = System.currentTimeMillis()
    val inRange = range.days?.let { d -> points.filter { it.first >= now - d * DAY_MS } } ?: points
    // Con menos de dos pesadas en el periodo, las dos últimas (si no, no hay línea)
    val shown = inRange.takeIf { it.size >= 2 } ?: points.takeLast(2)
    AuroraCard(spacing = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Kicker(stringResource(R.string.enf_you_weight), Modifier.weight(1f), accent = true)
            if (points.size >= 2) RangeSegments(range) { range = it }
        }
        BigFigure(unit.format(points.last().second), unit.label, size = 56.sp)
        WeightChangeRow(shown, settings.bodyWeightGoalKg, unit)
        if (shown.size >= 2) {
            LineChart(shown.map { (d, kg) -> ChartPoint(formatShortDate(d), kg) }, height = 150.dp, valueFormatter = { unit.format(it) })
            WeightTrendLine(points, unit)
            WeightGoalLine(vm, points, unit)
        }
    }
}

/** «↓ 2,1 kg desde el 3 oct» en una píldora (verde si te acerca al objetivo) y «Meta 76 kg» a la derecha. */
@Composable
private fun WeightChangeRow(shown: List<Pair<Long, Double>>, goal: Double?, unit: WeightUnit) {
    val first = shown.firstOrNull() ?: return
    val change = shown.last().second - first.second
    val visible = shown.size >= 2 && unit.format(abs(change)) != "0"
    if (!visible && goal == null) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {
            if (visible) {
                val towardGoal = goal != null && (goal - first.second) * change > 0
                val text = stringResource(
                    R.string.aur_profile_change_since,
                    (if (change > 0) "↑ +" else "↓ −") + unit.format(abs(change), withUnit = true),
                    formatShortDate(first.first),
                )
                ChangePill(text, towardGoal)
            }
        }
        goal?.let {
            Text(
                stringResource(R.string.aur_profile_goal, unit.format(it, withUnit = true)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** Píldora del cambio: verde (lo hecho) si va hacia el objetivo; si no, neutra. */
@Composable
internal fun ChangePill(text: String, good: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text,
        modifier.clip(CircleShape).background(if (good) scheme.tertiaryContainer else scheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        fontFamily = FigureFont,
        color = if (good) enfoque.done else scheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** 1M · 3M · 1A · Todo en una pista pequeña; el elegido, en el color de acción. */
@Composable
private fun RangeSegments(selected: WeightRange, onSelect: (WeightRange) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.clip(CircleShape).background(scheme.surfaceContainerHigh).padding(3.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        WeightRange.entries.forEach { r ->
            val on = r == selected
            Box(
                Modifier.heightIn(min = 40.dp).clip(CircleShape).background(if (on) scheme.primary else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(r) })
                    .padding(horizontal = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(r.label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FigureFont,
                    color = if (on) scheme.onPrimary else scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Una medida de la rejilla: nombre (sin la unidad), cómo sacarla de cada medición y su unidad. */
private class Metric(val label: String, val value: (BodyMeasurement) -> Double?, val unit: String)

/**
 * Grasa, cintura, pecho, brazo y muslo en teselas de dos en dos: el último dato, el cambio frente al anterior y una
 * línea pequeña. Tocar una (con dos datos o más) abre debajo su gráfica completa, con máximo, mínimo y cada punto.
 */
@Composable
internal fun MetricGrid(list: List<BodyMeasurement>) {
    val metrics = listOf(
        Metric(stringResource(R.string.f_fat).substringBefore(" ("), { it.bodyFatPct }, "%"),
        Metric(stringResource(R.string.f_waist).substringBefore(" ("), { it.waistCm }, "cm"),
        Metric(stringResource(R.string.f_chest).substringBefore(" ("), { it.chestCm }, "cm"),
        Metric(stringResource(R.string.f_arm).substringBefore(" ("), { it.armCm }, "cm"),
        Metric(stringResource(R.string.f_thigh).substringBefore(" ("), { it.thighCm }, "cm"),
    ).map { m -> m to list.filter { m.value(it) != null }.sortedBy { it.dateEpochMs } }.filter { it.second.isNotEmpty() }
    if (metrics.isEmpty()) return
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        metrics.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (m, points) ->
                    MetricTile(m, points, open == m.label, Modifier.weight(1f).fillMaxHeight()) { open = if (open == m.label) null else m.label }
                }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
        metrics.firstOrNull { it.first.label == open }?.takeIf { it.second.size >= 2 }?.let { (m, points) ->
            AuroraCard(spacing = 8.dp) {
                SectionHeader(m.label + " (" + m.unit + ")")
                LineChart(points.map { ChartPoint(formatShortDate(it.dateEpochMs), m.value(it)!!) }, valueFormatter = { formatWeight(it) })
            }
        }
    }
}

/** Tesela de una medida; con dos datos o más es un botón que abre o cierra su gráfica. */
@Composable
private fun MetricTile(m: Metric, points: List<BodyMeasurement>, expanded: Boolean, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    val values = points.mapNotNull(m.value)
    val last = values.last()
    val change = values.getOrNull(values.size - 2)?.let { last - it }?.takeIf { formatWeight(abs(it)) != "0" }
    val changeText = change?.let { (if (it > 0) "+" else "−") + formatWeight(abs(it)) + " " + m.unit }
    val spoken = "${m.label}: ${formatWeight(last)} ${m.unit}" + changeText?.let { ", $it" }.orEmpty()
    val clickable = values.size >= 2
    val shape = MaterialTheme.shapes.large
    Column(
        modifier
            .card(shape, if (expanded) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer)
            .then(if (clickable) Modifier.clickable(onClick = onToggle) else Modifier)
            .clearAndSetSemantics {
                contentDescription = spoken
                if (clickable) {
                    role = Role.Button
                    selected = expanded
                }
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(m.label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            changeText?.let { Text(it, style = MaterialTheme.typography.labelSmall, fontFamily = FigureFont, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
        }
        BigFigure(formatWeight(last), m.unit, size = 26.sp)
        if (values.size >= 2) Sparkline(values, Modifier.fillMaxWidth().height(24.dp))
    }
}

/** Línea pequeña sin ejes: solo la forma de la evolución, en el color de acción. */
@Composable
internal fun Sparkline(values: List<Double>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val max = values.max()
        val min = values.min()
        val span = (max - min).takeIf { it > 0 } ?: 1.0
        val stroke = 2.5.dp.toPx()
        val stepX = size.width / (values.size - 1)
        fun y(v: Double) = (size.height - stroke) - ((v - min) / span * (size.height - 2 * stroke)).toFloat()
        val path = Path()
        values.forEachIndexed { i, v -> if (i == 0) path.moveTo(0f, y(v)) else path.lineTo(i * stepX, y(v)) }
        drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
        drawCircle(color, stroke * 1.2f, Offset(size.width, y(values.last())))
    }
}
