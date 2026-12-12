package com.bestrong.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bestrong.mobile.shared.R

data class ChartPoint(val label: String, val value: Double)

/** «De 80 (3 mar) a 95 (2 jun), máximo 97, subiendo»: lo que dice la gráfica para quien no la ve. */
@Composable
private fun chartSummary(points: List<ChartPoint>, format: (Double) -> String): String {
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

/** Gráfica de línea simple (progreso de un ejercicio, peso corporal...). */
@Composable
fun LineChart(points: List<ChartPoint>, modifier: Modifier = Modifier, height: Dp = 180.dp, valueFormatter: (Double) -> String = { "%.0f".format(it) }) {
    if (points.isEmpty()) return
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val max = points.maxOf { it.value }
    val min = points.minOf { it.value }
    val range = (max - min).takeIf { it > 0 } ?: 1.0
    // TalkBack no ve el dibujo: se resume la gráfica en una frase (inicio, final, máximo y tendencia)
    val summary = chartSummary(points, valueFormatter)
    // Tocar o arrastrar sobre la gráfica marca un punto y enseña su fecha y su valor
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    Column(modifier.clearAndSetSemantics { contentDescription = summary }) {
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.chart_max, valueFormatter(max)), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.chart_min, valueFormatter(min)), style = MaterialTheme.typography.labelSmall)
        }
        SelectedValue(selected?.let { points.getOrNull(it) }?.let { "${it.label}: ${valueFormatter(it.value)}" })
        Canvas(Modifier.fillMaxWidth().height(height).chartSelection(points.size, centered = false) { selected = it }) {
            val stepX = if (points.size > 1) size.width / (points.size - 1) else 0f
            fun y(v: Double) = (size.height - ((v - min) / range * size.height * 0.85) - size.height * 0.075).toFloat()
            listOf(0.075f, 0.5f, 0.925f).forEach { f ->
                drawLine(grid, Offset(0f, size.height * f), Offset(size.width, size.height * f), strokeWidth = 1f)
            }
            val path = Path()
            points.forEachIndexed { i, p ->
                val x = if (points.size == 1) size.width / 2 else i * stepX
                if (i == 0) path.moveTo(x, y(p.value)) else path.lineTo(x, y(p.value))
            }
            drawPath(path, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            points.forEachIndexed { i, p ->
                val x = if (points.size == 1) size.width / 2 else i * stepX
                drawCircle(color, 4.dp.toPx(), Offset(x, y(p.value)))
            }
            selected?.let { i ->
                val x = if (points.size == 1) size.width / 2 else i * stepX
                drawLine(grid, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                drawCircle(color, 7.dp.toPx(), Offset(x, y(points[i].value)))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(points.first().label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            if (points.size > 1) Text(points.last().label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Gráfica de barras (volumen semanal, entrenamientos por semana...). */
@Composable
fun BarChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
    /** Cómo lee TalkBack cada barra (por defecto «etiqueta: valor»). */
    describe: (ChartPoint) -> String = { "${it.label}: ${"%.1f".format(it.value).removeSuffix(",0").removeSuffix(".0")}" },
) {
    if (points.isNotEmpty()) {
        val summary = points.joinToString(", ", transform = describe)
        BarChartContent(points, modifier.clearAndSetSemantics { contentDescription = summary }, height, describe)
    }
}

@Composable
private fun BarChartContent(points: List<ChartPoint>, modifier: Modifier, height: Dp, describe: (ChartPoint) -> String) {
    if (points.isEmpty()) return
    if (points.all { it.value == 0.0 }) {
        Text(stringResource(R.string.chart_no_weeks), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val color = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val max = points.maxOf { it.value }.takeIf { it > 0 } ?: 1.0
    // Tocar o arrastrar marca una barra (las demás se atenúan) y enseña su valor
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    Column(modifier) {
        SelectedValue(selected?.let { points.getOrNull(it) }?.let(describe))
        Canvas(Modifier.fillMaxWidth().height(height).chartSelection(points.size, centered = true) { selected = it }) {
            val slot = size.width / points.size
            val barWidth = slot * 0.6f
            points.forEachIndexed { i, p ->
                val h = (p.value / max * size.height).toFloat().coerceAtLeast(4.dp.toPx())
                val base = if (p.value > 0) color else empty
                drawRoundRect(
                    color = if (selected != null && selected != i) base.copy(alpha = DIMMED_BAR_ALPHA) else base,
                    topLeft = Offset(i * slot + (slot - barWidth) / 2, size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            points.forEachIndexed { i, p ->
                // Solo algunas etiquetas para que no se amontonen en el Fold plegado
                val show = points.size <= 6 || i % (points.size / 6 + 1) == 0 || i == points.lastIndex
                Text(
                    if (show) p.label else "",
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Opacidad de las barras no elegidas mientras se mira una. */
private const val DIMMED_BAR_ALPHA = 0.35f

/** «3 mar: 95 kg» del punto o la barra elegidos, en una píldora; sin elegir, el hueco vacío para que nada salte. */
@Composable
private fun SelectedValue(text: String?) {
    Box(Modifier.fillMaxWidth().height(SELECTED_ROW_HEIGHT), contentAlignment = Alignment.CenterStart) {
        text?.let {
            Text(
                it,
                Modifier.clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 10.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

private val SELECTED_ROW_HEIGHT = 28.dp

/**
 * Elegir un elemento de la gráfica tocando o arrastrando en horizontal: [centered] para barras (cada una en su hueco),
 * sin él para puntos de una línea (de borde a borde). Al soltar el dedo se queda marcado.
 */
private fun Modifier.chartSelection(count: Int, centered: Boolean, onSelect: (Int) -> Unit): Modifier {
    if (count == 0) return this
    fun index(x: Float, width: Int): Int = if (centered || count == 1) {
        (x / width * count).toInt().coerceIn(0, count - 1)
    } else {
        kotlin.math.round(x / width * (count - 1)).toInt().coerceIn(0, count - 1)
    }
    return this
        .pointerInput(count) { detectTapGestures { onSelect(index(it.x, size.width)) } }
        .pointerInput(count) { detectHorizontalDragGestures { change, _ -> onSelect(index(change.position.x, size.width)) } }
}
