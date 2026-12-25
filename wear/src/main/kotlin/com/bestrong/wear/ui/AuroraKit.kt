package com.bestrong.wear.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonColors
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.bestrong.wear.R

/*
 * Piezas del rediseño Aurora en el reloj: píldoras oscuras con borde fino, el violet de acción, los puntos de la semana,
 * el arco de progreso por el borde de la esfera y la etiqueta ámbar de récord.
 */

/** Píldora de lista normal: tarjeta oscura, texto claro, icono apagado. */
@Composable
internal fun cardColors(): ButtonColors = ButtonDefaults.filledTonalButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    contentColor = MaterialTheme.colorScheme.onSurface,
    secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** Píldora de la acción principal de la pantalla, en el color de acción. */
@Composable
internal fun actionColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = Brand,
    contentColor = MaterialTheme.colorScheme.onPrimary,
    secondaryContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = SECONDARY_ALPHA),
    iconColor = MaterialTheme.colorScheme.onPrimary,
)

/** Botón del borde inferior (HECHA, EMPEZAR) en el color de acción. */
@Composable
internal fun edgeActionColors(): ButtonColors = ButtonDefaults.buttonColors(containerColor = Brand, contentColor = MaterialTheme.colorScheme.onPrimary)

internal val CardBorder = BorderStroke(1.dp, CardEdge)

/**
 * Botón de lista de Aurora: píldora con icono a la izquierda, el texto (hasta dos líneas) y, si hay, una segunda línea
 * apagada. [primary] lo pinta en el color de acción.
 */
@Composable
internal fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    secondary: String? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        colors = if (primary) actionColors() else cardColors(),
        border = if (primary) null else CardBorder,
        icon = if (icon != null) ({ Icon(painterResource(icon), contentDescription = null) }) else null,
        secondaryLabel = if (secondary != null) ({ Text(secondary, maxLines = 2, overflow = TextOverflow.Ellipsis) }) else null,
        label = { Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
    )
}

/** Etiqueta pequeña en mayúsculas y violeta claro («HOY TOCA», «RUTINA», «SIGUIENTE»). */
@Composable
internal fun AuroraKicker(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = fittedKicker, color = KickerTint, textAlign = TextAlign.Center, maxLines = 2, modifier = modifier)
}

/** Los entrenos de la semana frente al objetivo: un punto por entreno (verde con ✓ los hechos) y «2 de 4». */
@Composable
internal fun WeekDots(done: Int, goal: Int, suffix: String = "") {
    val description = stringResource(R.string.aur_wear_week_desc, done, goal) + suffix
    Row(
        Modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        repeat(goal.coerceIn(1, MAX_DOTS)) { i ->
            WeekDot(i < done)
            Spacer(Modifier.width(DOT_GAP))
        }
        Text(
            stringResource(R.string.aur_wear_week_count, done, goal) + suffix,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            modifier = Modifier.padding(start = 2.dp).weight(1f, fill = false),
        )
    }
}

@Composable
private fun WeekDot(done: Boolean) {
    val shape = CircleShape
    val base = Modifier.size(DOT_SIZE).clip(shape)
    if (done) {
        Box(base.background(Done), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_aur_check), contentDescription = null, tint = Color.Black.copy(alpha = CHECK_ALPHA), modifier = Modifier.size(10.dp))
        }
    } else {
        Box(base.background(TrackColor).border(2.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = OPEN_DOT_ALPHA), shape))
    }
}

/**
 * Arco fino por el borde de la esfera (pista apagada y lo hecho en el color de acción), desde arriba en el sentido de
 * las agujas. Solo dibujo: no se anuncia ni se toca.
 */
@Composable
internal fun EdgeProgressArc(progress: Float, modifier: Modifier = Modifier, width: Dp = ARC_WIDTH, color: Color = Brand) {
    val track = TrackColor
    Canvas(modifier.fillMaxSize().padding(ARC_INSET)) {
        val stroke = width.toPx()
        val topLeft = Offset(stroke / 2, stroke / 2)
        val box = Size(size.width - stroke, size.height - stroke)
        drawArc(track, 0f, FULL_TURN, false, topLeft, box, style = Stroke(stroke))
        val sweep = FULL_TURN * progress.coerceIn(0f, 1f)
        if (sweep > 0f) drawArc(color, ARC_START, sweep, false, topLeft, box, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

/** «☆ Récord con 9»: píldora ámbar (el color de los récords) con el texto que diga cómo batirlo. */
@Composable
internal fun RecordChip(text: String) {
    Row(
        Modifier.padding(vertical = 2.dp).clip(CircleShape).background(Record.copy(alpha = RECORD_BG_ALPHA)).padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_aur_star), contentDescription = null, tint = Record, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Record,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/** Corazón rojo y las pulsaciones («♥ 128»), para la línea de arriba. */
@Composable
internal fun HeartRate(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_aur_heart), contentDescription = null, tint = HeartRed, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(3.dp))
        Text(text, style = metricStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

private const val SECONDARY_ALPHA = 0.8f
private const val CHECK_ALPHA = 0.75f
private const val OPEN_DOT_ALPHA = 0.25f
private const val RECORD_BG_ALPHA = 0.16f
private const val MAX_DOTS = 7
private const val FULL_TURN = 360f
private const val ARC_START = -90f
private val DOT_SIZE = 14.dp
private val DOT_GAP = 5.dp
private val ARC_WIDTH = 4.dp
private val ARC_INSET = 3.dp
