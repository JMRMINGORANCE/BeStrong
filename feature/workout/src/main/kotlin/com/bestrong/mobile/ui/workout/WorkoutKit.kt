package com.bestrong.mobile.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bestrong.core.model.Workout
import com.bestrong.mobile.feature.workout.R as WR
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.isAurora

/*
 * Piezas comunes del rediseño Aurora en el entreno: tarjetas con esquinas grandes y borde fino, píldoras, botones
 * cuadrados y la barra de tramos por ejercicio. Leen los colores del tema: funcionan también en los demás estilos.
 */

/** Tarjeta del entreno: esquinas grandes, superficie y (en Aurora) un borde fino; [border] la marca de un color. */
@Composable
internal fun WoCard(
    modifier: Modifier = Modifier,
    border: Color? = null,
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
    padding: Dp = 16.dp,
    spacing: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = if (isAurora) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.large
    val line = border ?: MaterialTheme.colorScheme.outlineVariant.takeIf { isAurora }
    Column(
        modifier.fillMaxWidth().clip(shape).background(container)
            .then(if (line != null) Modifier.border(1.dp, line, shape) else Modifier)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** Píldora pequeña con texto (y un icono opcional): «Anterior · 80 kg × 8», «Récord si haces 9». */
@Composable
internal fun WoPill(
    text: String,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    bold: Boolean = false,
    icon: ImageVector? = null,
) {
    Row(
        modifier.clip(CircleShape).background(container).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        icon?.let { Icon(it, null, Modifier.size(14.dp), tint = content) }
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
            color = content,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Botón cuadrado de icono (Volver, opciones): 48 dp, esquinas de 14 y borde fino. */
@Composable
internal fun WoSquareButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.size(48.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(22.dp)) }
}

/** Borde discontinuo («+ Añadir serie»). */
internal fun Modifier.dashedBorder(color: Color, radius: Dp, width: Dp = 1.dp): Modifier = drawBehind {
    val px = width.toPx()
    drawRoundRect(
        color,
        topLeft = androidx.compose.ui.geometry.Offset(px / 2, px / 2),
        size = androidx.compose.ui.geometry.Size(size.width - px, size.height - px),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH_ON.toPx(), DASH_OFF.toPx()))),
    )
}

/** Color de las etiquetas pequeñas en mayúsculas: violeta claro en Aurora, gris en los demás estilos. */
@Composable
internal fun woKickerColor(): Color =
    if (isAurora) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

/** Un tramo por ejercicio: verde los terminados, violeta el que toca, apagados los que faltan. */
@Composable
internal fun ExerciseSegments(w: Workout, modifier: Modifier = Modifier) {
    if (w.exercises.isEmpty()) return
    val currentId = w.exercises.firstOrNull { we -> we.sets.isEmpty() || we.sets.any { !it.completed } }?.id
    val done = w.exercises.count { we -> we.sets.isNotEmpty() && we.sets.all { it.completed } }
    val description = stringResource(WR.string.aur_wo_exercises_done, done, w.exercises.size)
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        w.exercises.forEach { we ->
            val color = when {
                we.sets.isNotEmpty() && we.sets.all { it.completed } -> enfoque.done
                we.id == currentId -> enfoque.action
                else -> MaterialTheme.colorScheme.surfaceContainerHighest
            }
            Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(color))
        }
    }
}

private val DASH_ON = 6.dp
private val DASH_OFF = 5.dp
