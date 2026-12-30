package com.bestrong.mobile.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bestrong.core.stats.Rank
import com.bestrong.mobile.shared.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Color de cada rango: hierro gris, bronce, plata, oro, platino verde azulado, diamante azul claro y élite violeta. */
val Rank.color: Color
    get() = when (this) {
        Rank.HIERRO -> Color(0xFF8A9099)
        Rank.BRONCE -> Color(0xFFC07A45)
        Rank.PLATA -> Color(0xFFC3CAD3)
        Rank.ORO -> Color(0xFFE9B93A)
        Rank.PLATINO -> Color(0xFF4FC2B3)
        Rank.DIAMANTE -> Color(0xFF7FD4F8)
        Rank.ELITE -> Color(0xFFA27BFF)
    }

/**
 * Color del rango para texto: en los temas claros se oscurece (el oro o la plata sobre blanco no llegan a 4,5:1);
 * en los oscuros, el de siempre.
 */
val Rank.textColor: Color
    @Composable @ReadOnlyComposable
    get() = if (com.bestrong.mobile.ui.theme.LocalAppearance.current.style.dark) color else lerp(color, Color.Black, 0.5f)

/** Recurso del nombre del rango («Oro», «Gold»…), para usarlo también fuera de Compose. */
val Rank.labelRes: Int
    get() = when (this) {
        Rank.HIERRO -> R.string.aur_rank_name_iron
        Rank.BRONCE -> R.string.aur_rank_name_bronze
        Rank.PLATA -> R.string.aur_rank_name_silver
        Rank.ORO -> R.string.aur_rank_name_gold
        Rank.PLATINO -> R.string.aur_rank_name_platinum
        Rank.DIAMANTE -> R.string.aur_rank_name_diamond
        Rank.ELITE -> R.string.aur_rank_name_elite
    }

/** Nombre del rango en el idioma de la app («Oro», «Gold»…). */
@Composable
@ReadOnlyComposable
fun Rank.label(): String = stringResource(labelRes)

/** Escudo del rango: su color con un degradado suave, un filo claro por dentro y una estrella en el centro. */
@Composable
fun RankBadge(rank: Rank, size: Dp, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.aur_rank_cd, rank.label())
    Canvas(modifier.size(size).clearAndSetSemantics { contentDescription = label }) { drawRankBadge(rank) }
}

/** El escudo del rango dibujado en todo el área (también fuera de Compose, p. ej. en la imagen para compartir). */
fun DrawScope.drawRankBadge(rank: Rank) {
    val base = rank.color
    drawPath(shieldPath(0f), Brush.verticalGradient(listOf(lerp(base, Color.White, 0.35f), base, lerp(base, Color.Black, 0.25f))))
    drawPath(shieldPath(size.minDimension * 0.1f), Color.White.copy(alpha = 0.45f), style = Stroke(size.minDimension * 0.045f))
    drawStar(Color.White.copy(alpha = 0.92f), size.minDimension * 0.2f)
}

/**
 * Barra redondeada del avance hacia el rango siguiente: el tramo hecho va del color del rango al del siguiente. La
 * primera vez que se ve se rellena desde cero (breve, y nada con las animaciones del sistema quitadas).
 */
@Composable
fun RankProgressBar(progress: Double, rank: Rank, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val next = rank.next ?: rank
    val target = progress.toFloat().coerceIn(0f, 1f)
    val reduced = rememberReducedMotion()
    val fill = remember { Animatable(if (reduced) target else 0f) }
    LaunchedEffect(target) { if (reduced) fill.snapTo(target) else fill.animateTo(target, tween(FILL_MS, easing = FastOutSlowInEasing)) }
    Box(modifier.height(height).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        if (fill.value > 0f) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fill.value).clip(CircleShape).background(Brush.horizontalGradient(listOf(rank.color, next.color))))
        }
    }
}

/** Chip con el escudo pequeño y el nombre del rango, sobre su color muy suave. */
@Composable
fun RankChip(rank: Rank, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(rank.color.copy(alpha = 0.16f))
            .border(1.dp, rank.color.copy(alpha = 0.45f), CircleShape)
            .padding(start = 6.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        RankBadge(rank, 16.dp)
        Text(rank.label(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

/** Escudo: arriba recto con hombros redondeados y abajo en punta; [inset] lo encoge hacia dentro. */
private fun DrawScope.shieldPath(inset: Float): Path {
    val w = size.width
    val h = size.height
    val l = w * 0.1f + inset
    val r = w * 0.9f - inset
    val t = h * 0.06f + inset
    val b = h * 0.96f - inset * 1.4f
    val cx = w / 2
    return Path().apply {
        moveTo(cx, t)
        cubicTo(cx + (r - cx) * 0.5f, t + h * 0.06f, r, t + h * 0.04f, r, t + h * 0.08f)
        lineTo(r, h * 0.5f)
        cubicTo(r, h * 0.72f, cx + (r - cx) * 0.45f, b - h * 0.06f, cx, b)
        cubicTo(cx - (cx - l) * 0.45f, b - h * 0.06f, l, h * 0.72f, l, h * 0.5f)
        lineTo(l, t + h * 0.08f)
        cubicTo(l, t + h * 0.04f, cx - (cx - l) * 0.5f, t + h * 0.06f, cx, t)
        close()
    }
}

/** Estrella de cinco puntas centrada un poco por encima del medio del escudo. */
private fun DrawScope.drawStar(color: Color, radius: Float) {
    val c = Offset(size.width / 2, size.height * 0.47f)
    val path = Path()
    for (i in 0 until STAR_POINTS * 2) {
        val rr = if (i % 2 == 0) radius else radius * 0.45f
        val a = -PI / 2 + i * PI / STAR_POINTS
        val x = c.x + (rr * cos(a)).toFloat()
        val y = c.y + (rr * sin(a)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

private const val STAR_POINTS = 5
private const val FILL_MS = 400
