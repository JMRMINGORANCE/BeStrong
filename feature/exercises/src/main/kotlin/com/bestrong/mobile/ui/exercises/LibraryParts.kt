package com.bestrong.mobile.ui.exercises

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bestrong.mobile.ui.components.ChartPoint
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.isAurora

/*
 * Piezas del rediseño «Aurora» propias de la Biblioteca y la ficha: tarjetas con borde fino, títulos de sección con
 * enlace, píldoras de filtro, botones cuadrados y la gráfica de área. Leen siempre los colores del tema, así que
 * valen también para Bento, Carbono y Titanio (el borde fino solo va en Aurora).
 */

/** Borde fino de las tarjetas en Aurora (en los demás estilos, nada). */
@Composable
internal fun Modifier.cardBorder(shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.large): Modifier =
    if (isAurora) border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape) else this

/** Tarjeta de la biblioteca: superficie, esquinas grandes y el borde fino de Aurora. */
@Composable
internal fun LibCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    contentPadding: Dp = 18.dp,
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
    spacing: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val base = modifier.fillMaxWidth().cardBorder(shape).clip(shape).background(container)
    Column(
        (if (onClick != null) base.clickable(onClickLabel = onClickLabel, onClick = onClick) else base).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** Título de bloque («Mis rutinas», «Por músculo») con una acción opcional a la derecha. */
@Composable
internal fun LibSectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        action?.invoke()
    }
}

/** Enlace de texto en el color de acción («Ver todos», «Ver las 34»). */
@Composable
internal fun LibLink(text: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = linkColor(), maxLines = 1)
    }
}

/** Violeta claro para enlaces sobre fondo oscuro; en tema claro, el de acción (que ya contrasta). */
@Composable
internal fun linkColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (com.bestrong.mobile.ui.theme.LocalScreenColor.current.luminance() < 0.5f) androidx.compose.ui.graphics.lerp(scheme.primary, Color.White, 0.45f) else scheme.primary
}

/** Píldora de filtro (Músculo, Equipo, Recientes, Favoritos): elegida en el color de acción. */
@Composable
internal fun LibChip(text: String, selected: Boolean, onClick: () -> Unit, icon: ImageVector? = null, trailing: ImageVector? = null) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (selected) scheme.primaryContainer else scheme.surfaceContainer
    val fg = if (selected) linkColor() else scheme.onSurface
    Row(
        Modifier.heightIn(min = 44.dp)
            .then(if (selected) Modifier.border(1.dp, scheme.primary, CircleShape) else Modifier.cardBorder(CircleShape))
            .clip(CircleShape).background(bg)
            .semantics { this.selected = selected }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        icon?.let { Icon(it, null, Modifier.size(16.dp), tint = fg) }
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1)
        trailing?.let { Icon(it, null, Modifier.size(18.dp), tint = fg) }
    }
}

/** Botón cuadrado de 44 dp con esquinas de 14 y borde fino (atrás, favorito, exportar…). */
@Composable
internal fun SquareIconButton(icon: ImageVector, description: String, onClick: () -> Unit, highlighted: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = null, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(44.dp).cardBorder(shape).clip(shape).background(if (highlighted) scheme.primaryContainer else scheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(22.dp), tint = if (highlighted) linkColor() else scheme.onSurface)
        }
    }
}

/** Píldora pequeña de dato («Pecho», «Barra»): la principal, teñida del color de acción. */
@Composable
internal fun LibTag(text: String, accent: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text,
        Modifier.clip(CircleShape).background(if (accent) scheme.primaryContainer else scheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = if (accent) linkColor() else scheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Gráfica de área de Aurora: línea gruesa en el color de acción, relleno suave debajo y un aro en el último punto.
 * Tocarla enseña el valor del punto más cercano; TalkBack lee [summary].
 */
@Composable
internal fun AreaChart(points: List<ChartPoint>, summary: String, valueFormatter: (Double) -> String, modifier: Modifier = Modifier, height: Dp = 120.dp) {
    if (points.isEmpty()) return
    val line = linkColor()
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val max = points.maxOf { it.value }
    val min = points.minOf { it.value }
    val range = (max - min).takeIf { it > 0 } ?: 1.0
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    Column(modifier.clearAndSetSemantics { contentDescription = summary }) {
        Text(
            selected?.let { points.getOrNull(it) }?.let { "${it.label}: ${valueFormatter(it.value)}" } ?: "",
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FigureFont,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Canvas(
            Modifier.fillMaxWidth().height(height).pointerInput(points.size) {
                detectTapGestures { o -> selected = nearestIndex(o.x, size.width.toFloat(), points.size) }
            },
        ) {
            val stepX = if (points.size > 1) size.width / (points.size - 1) else 0f
            fun x(i: Int) = if (points.size == 1) size.width / 2 else i * stepX
            fun y(v: Double) = (size.height - ((v - min) / range * size.height * 0.8) - size.height * 0.1).toFloat()
            val path = Path()
            points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(i), y(p.value)) else path.lineTo(x(i), y(p.value)) }
            val area = Path().apply {
                addPath(path)
                lineTo(x(points.lastIndex), size.height)
                lineTo(x(0), size.height)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(line.copy(alpha = 0.28f), line.copy(alpha = 0.02f))))
            drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            val endIdx = selected ?: points.lastIndex
            val end = Offset(x(endIdx), y(points[endIdx].value))
            drawCircle(surface, 6.dp.toPx(), end)
            drawCircle(line, 6.dp.toPx(), end, style = Stroke(width = 2.5.dp.toPx()))
        }
        ChartEnds(points)
    }
}

/** El punto más cercano a donde se ha tocado. */
private fun nearestIndex(x: Float, width: Float, count: Int): Int =
    if (count == 1) 0 else (x / width * (count - 1) + 0.5f).toInt().coerceIn(0, count - 1)

/** Las fechas de los extremos debajo de la gráfica. */
@Composable
private fun ChartEnds(points: List<ChartPoint>) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(points.first().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (points.size > 1) Text(points.last().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
