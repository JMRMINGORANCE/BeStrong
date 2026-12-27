package com.bestrong.mobile.ui.help

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.LocalAppearance
import com.bestrong.mobile.ui.theme.isAurora
import com.bestrong.mobile.ui.theme.kickerCase

/*
 * Piezas de la bienvenida del rediseño Aurora: la primera pantalla («Entrena con intención.» con los aros), la marca
 * de arriba, el brillo de fondo y las teselas y botones de número de «Antes de empezar». Todo lee los colores del tema,
 * así que también sirve en Aurora claro y en los demás estilos.
 */

/** Texto del color de acción que se lee sobre el fondo (violeta claro en oscuro, violeta en claro). */
val onbAccentText: Color
    @Composable get() = lerp(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onSurface, ACCENT_MIX)

private const val ACCENT_MIX = 0.4f

/** Tarjeta de la bienvenida: color de tarjeta y, salvo en Bento, el filo fino. */
@Composable
fun Modifier.onbCard(shape: Shape, color: Color = MaterialTheme.colorScheme.surfaceContainer): Modifier {
    val bordered = isAurora || !LocalAppearance.current.style.isSoft
    return clip(shape).background(color, shape).then(if (bordered) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape) else Modifier)
}

/** El brillo violeta difuminado de Aurora, arriba a la izquierda (en los demás estilos no pinta nada). */
@Composable
fun Modifier.onbGlow(): Modifier {
    if (!isAurora || LocalAppearance.current.highContrast) return this
    val glow = MaterialTheme.colorScheme.primary.copy(alpha = if (LocalAppearance.current.style.dark) GLOW_DARK else GLOW_LIGHT)
    return drawBehind {
        val r = size.maxDimension * GLOW_RADIUS
        val c = Offset(size.width * 0.05f, size.height * 0.12f)
        drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), center = c, radius = r), radius = r, center = c)
    }
}

private const val GLOW_DARK = 0.24f
private const val GLOW_LIGHT = 0.12f
private const val GLOW_RADIUS = 0.6f

/** La marca arriba a la izquierda: el cuadro violeta con el rayo y «BeStrong». */
@Composable
fun BrandMark(modifier: Modifier = Modifier) {
    Row(modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Bolt, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary)
        }
        Text("BeStrong", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
    }
}

/**
 * Primera pantalla de la bienvenida: los aros de progreso con la barra cruzada, «BIENVENIDO A BESTRONG», «Entrena con
 * intención.» muy grande y tres cosas que hace la app. Se desplaza si no cabe (letra grande, pantalla exterior del Fold).
 */
@Composable
internal fun WelcomePage() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        WelcomeRings(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 350.dp).fillMaxWidth().aspectRatio(RINGS_RATIO))
        Text(stringResource(R.string.tut1_t).kickerCase(), Modifier.padding(top = 8.dp), style = KickerStyle, color = onbAccentText)
        val accent = onbAccentText
        Text(
            buildAnnotatedString {
                append(stringResource(R.string.aur_onb_title_a))
                append("\n")
                withStyle(androidx.compose.ui.text.SpanStyle(color = accent)) { append(stringResource(R.string.aur_onb_title_b)) }
            },
            Modifier.padding(top = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.displaySmall,
            fontSize = 42.sp,
            lineHeight = 44.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-1.4).sp,
        )
        Column(Modifier.padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureRow(Icons.Default.Bolt, R.string.aur_onb_f1_t, R.string.aur_onb_f1_d)
            FeatureRow(Icons.AutoMirrored.Filled.TrendingUp, R.string.aur_onb_f2_t, R.string.aur_onb_f2_d)
            FeatureRow(Icons.Default.Lock, R.string.aur_onb_f3_t, R.string.aur_onb_f3_d)
        }
    }
}

private const val RINGS_RATIO = 350f / 280f

/** Una cosa que hace la app: el icono en su cuadro, el título y una línea. */
@Composable
private fun FeatureRow(icon: ImageVector, title: Int, body: Int) {
    Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).onbCard(RoundedCornerShape(14.dp), MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(20.dp), tint = onbAccentText)
        }
        Column(Modifier.padding(start = 14.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Los tres aros de progreso (de fuera adentro, cada vez más llenos de color) y una barra con discos que los cruza. */
@Composable
private fun WelcomeRings(modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val light = onbAccentText
    val colors = RingColors(scheme.surfaceContainerHigh, scheme.primary, light, scheme.onSurface, scheme.outline)
    Canvas(modifier.clearAndSetSemantics {}) { drawRings(colors) }
}

private class RingColors(val track: Color, val action: Color, val light: Color, val bar: Color, val dots: Color)

/** Dibujo de [WelcomeRings] sobre una rejilla de 350 × 280 (como el diseño), escalada al tamaño real. */
private fun DrawScope.drawRings(c: RingColors) {
    val k = size.width / RINGS_W
    val center = Offset(size.width / 2, size.height / 2)
    val stroke = 14f * k
    fun ring(r: Float, sweep: Float, brush: Brush) {
        val rr = r * k
        drawCircle(c.track, radius = rr, center = center, style = Stroke(stroke))
        drawArc(brush, -90f, sweep, false, Offset(center.x - rr, center.y - rr), Size(rr * 2, rr * 2), style = Stroke(stroke, cap = StrokeCap.Round))
    }
    ring(122f, 263f, Brush.linearGradient(listOf(c.light, c.action)))
    ring(94f, 231f, Brush.linearGradient(listOf(c.action, c.action)))
    ring(66f, 260f, Brush.linearGradient(listOf(c.light, c.light)))
    drawCircle(c.dots, radius = 146f * k, center = center, style = Stroke(1f * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f * k, 8f * k))))
    // La barra y sus discos, de lado a lado
    fun rect(x: Float, y: Float, w: Float, h: Float, r: Float, brush: Brush) =
        drawRoundRect(brush, Offset(center.x + (x - RINGS_W / 2) * k, center.y + (y - RINGS_H / 2) * k), Size(w * k, h * k), CornerRadius(r * k))
    val plate = Brush.verticalGradient(listOf(c.light, c.action))
    val bar = Brush.linearGradient(listOf(c.bar, c.bar))
    rect(24f, 136f, 302f, 8f, 4f, bar)
    rect(62f, 96f, 16f, 88f, 6f, plate)
    rect(82f, 84f, 22f, 112f, 7f, plate)
    rect(246f, 84f, 22f, 112f, 7f, plate)
    rect(272f, 96f, 16f, 88f, 6f, plate)
    rect(108f, 128f, 8f, 24f, 3f, bar)
    rect(234f, 128f, 8f, 24f, 3f, bar)
}

private const val RINGS_W = 350f
private const val RINGS_H = 280f

/**
 * Tesela que se elige (objetivo, dónde entrenas, sexo): el icono en su cuadro, el título y, si hay, una línea. La
 * elegida, con el fondo violeta suave, el borde del color de acción y la marca redonda.
 */
@Composable
internal fun ChoiceTile(icon: ImageVector?, title: String, body: String?, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .heightIn(min = 64.dp)
            .then(if (selected) Modifier.clip(shape).background(scheme.primaryContainer).border(2.dp, scheme.primary, shape) else Modifier.onbCard(shape))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            if (icon != null) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(if (selected) scheme.primary.copy(alpha = 0.24f) else scheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(20.dp), tint = if (selected) onbAccentText else scheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
            } else {
                Text(title, Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            SelectedMark(selected)
        }
        if (icon != null) {
            Spacer(Modifier.weight(1f).heightIn(min = 10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        body?.let { Text(it, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
    }
}

/** La marca redonda del color de acción de lo elegido (hueca si no lo está, para que no salte el texto). */
@Composable
private fun SelectedMark(selected: Boolean) {
    Box(
        Modifier.size(24.dp).clip(CircleShape).background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
    }
}

/** Teselas de dos en dos, a la misma altura en cada fila. */
@Composable
internal fun <T> ChoiceGrid(options: List<T>, tile: @Composable (T, Modifier) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { o -> tile(o, Modifier.weight(1f).fillMaxHeight()) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Botones de número grandes (días por semana): el elegido en el color de acción. */
@Composable
internal fun NumberPicker(range: IntRange, selected: Int, onPick: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        range.forEach { n ->
            val on = n == selected
            Box(
                Modifier.weight(1f).sizeIn(minHeight = 52.dp)
                    .then(if (on) Modifier.clip(shape).background(scheme.primary) else Modifier.onbCard(shape))
                    .selectable(selected = on, role = Role.RadioButton) { onPick(n) },
                contentAlignment = Alignment.Center,
            ) {
                Text("$n", fontFamily = FigureFont, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = if (on) scheme.onPrimary else scheme.onSurface)
            }
        }
    }
}

/** Título de un bloque de «Antes de empezar». */
@Composable
internal fun SetupHeading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
}
