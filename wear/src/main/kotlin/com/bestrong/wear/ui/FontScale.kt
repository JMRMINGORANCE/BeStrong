package com.bestrong.wear.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.LocalContentColor
import androidx.wear.compose.material3.LocalTextStyle
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Tamaño fijo para las cifras enormes (peso, cuenta atrás, cronómetro): ya son grandes y, si crecieran con la letra
 * del sistema, no cabrían en la esfera. El resto del texto sí sigue el tamaño de letra que elige el usuario.
 * También para las cifras cortas dentro de botones redondos de tamaño fijo («-15», «+15», «−», «+»).
 */
@Composable
@ReadOnlyComposable
internal fun fixedSp(value: Float): TextUnit = (value / LocalDensity.current.fontScale).sp

/** Letra del sistema más grande de lo normal: las pantallas de una sola vista se quedan con lo imprescindible. */
internal val largeFont: Boolean
    @Composable @ReadOnlyComposable
    get() = LocalDensity.current.fontScale > LARGE_FONT_SCALE

/** Letra grande o esfera pequeña (menos de 225 dp): botones algo menores y sin lo que ya está en el menú ⋯. */
internal val compactScreen: Boolean
    @Composable @ReadOnlyComposable
    get() = largeFont || LocalConfiguration.current.screenWidthDp < SMALL_SCREEN_DP

/** Botón del borde inferior de las pantallas que no son listas y el alto que hay que dejarle libre. */
internal val edgeSize: EdgeButtonSize
    @Composable @ReadOnlyComposable
    get() = if (compactScreen) EdgeButtonSize.ExtraSmall else EdgeButtonSize.Small

internal val edgeSpace: Dp
    @Composable @ReadOnlyComposable
    get() = if (compactScreen) 52.dp else 62.dp

/** La hora de arriba, o nada si su sitio hace falta para el contenido (null es la hora normal de la app). */
internal fun timeUnless(hidden: Boolean): (@Composable () -> Unit)? = if (hidden) ({}) else null

/** Por dónde empieza el contenido, con la hora encima o sin ella. */
internal fun topSpace(timeHidden: Boolean): Dp = if (timeHidden) 10.dp else 21.dp

/**
 * Columna de pantalla completa para las pantallas que no son listas (entreno, descanso, «Siguiente ejercicio»,
 * cardio, calibración), hecha para esferas redondas. Lo exige la calidad de apps de Wear OS de Google Play:
 * - Cada elemento se mide con el ancho que tiene la esfera **a su altura**: arriba y abajo hay menos sitio.
 * - Nada pasa por debajo del botón inferior: [bottom] es su alto y el contenido se queda por encima.
 * - Si no cabe todo, se ve entero lo primero y el resto queda debajo, a un gesto del dedo; lo que quedaría a medias
 *   en el borde baja entero (así nunca se ve un texto cortado). Lo importante va, por tanto, al principio.
 * La corona sigue siendo de la pantalla.
 */
@Composable
internal fun RoundScreenColumn(
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
    top: Dp = 12.dp,
    bottom: Dp = 12.dp,
    edgeMargin: Dp = 4.dp,
    spacing: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val screenHeight = constraints.maxHeight
        Layout(content, Modifier.padding(bottom = bottom).fillMaxSize().verticalScroll(scroll)) { measurables, constraints ->
            val fit = RoundFit(
                width = constraints.maxWidth,
                screenHeight = screenHeight,
                top = top.roundToPx(),
                viewport = screenHeight - bottom.roundToPx(),
                margin = edgeMargin.roundToPx(),
                spacing = spacing.roundToPx(),
                lineGap = LINE_GAP.roundToPx(),
            )
            val widths = fit.widths(measurables.size) { i, w -> measurables[i].maxIntrinsicHeight(w) }
            val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints(maxWidth = widths[i])) }
            val tops = fit.tops(placeables.map { it.height })
            val end = placeables.indices.maxOfOrNull { tops[it] + placeables[it].height } ?: 0
            layout(constraints.maxWidth, maxOf(fit.viewport, end)) {
                placeables.forEachIndexed { i, p -> p.placeRelative((constraints.maxWidth - p.width) / 2, tops[i]) }
            }
        }
    }
}

/** Cuentas de [RoundScreenColumn], en píxeles: a qué altura va cada elemento y cuánto ancho hay ahí. */
internal class RoundFit(
    private val width: Int,
    private val screenHeight: Int,
    private val top: Int,
    val viewport: Int,
    private val margin: Int,
    private val spacing: Int,
    /** Aire que dejan las letras por encima y por debajo en su línea: ahí no hay nada que se pueda cortar. */
    private val lineGap: Int,
) {
    /** Ancho de la esfera entre las alturas [y0] e [y1] (lo que está más abajo de la vista, el de su borde). */
    fun widthAt(y0: Int, y1: Int): Int {
        val radius = minOf(width, screenHeight) / 2f
        val away = maxOf(abs(y0.coerceIn(0, viewport) - screenHeight / 2f), abs(y1.coerceIn(0, viewport) - screenHeight / 2f))
        val half = sqrt((radius * radius - away * away).coerceAtLeast(0f))
        return (2 * (half - margin)).toInt().coerceIn(minOf(width, MIN_WIDTH), width)
    }

    /**
     * Ancho de cada elemento. Depende de la altura a la que cae y esta, de lo que ocupan ([heightAt]): se estrecha lo
     * que se salga hasta que todo cabe (solo se estrecha, así siempre acaba). Si al estrecharse deja de caber alguno,
     * se vuelve a empezar sin él: los que quedan bajan hacia el centro y tienen más ancho.
     */
    fun widths(count: Int, heightAt: (Int, Int) -> Int): List<Int> {
        var limit = count
        var widths = List(count) { width }
        var rounds = 0
        var settled = false
        while (!settled) {
            val heights = widths.mapIndexed { i, w -> heightAt(i, w) }
            val fitting = minOf(limit, fitting(heights))
            if (fitting < limit) {
                limit = fitting
                widths = List(count) { width }
                rounds = 0
            } else {
                val tops = tops(heights, limit)
                val narrowed = widths.mapIndexed { i, w -> minOf(w, widthAt(tops[i] + lineGap, tops[i] + heights[i] - lineGap)) }
                settled = narrowed == widths || ++rounds == FIT_ROUNDS
                widths = narrowed
            }
        }
        return widths
    }

    /** Cuántos elementos, empezando por arriba, caben enteros. */
    private fun fitting(heights: List<Int>): Int {
        var used = 0
        heights.forEachIndexed { i, h ->
            used = stacked(used, h)
            if (used > viewport - top) return i
        }
        return heights.size
    }

    private fun stacked(used: Int, height: Int) = used + height + if (used > 0 && height > 0) spacing else 0

    /** Centrado si cabe; si no, lo que cabe entero queda centrado y lo demás empieza justo debajo de la vista. */
    fun tops(heights: List<Int>, limit: Int = heights.size): List<Int> {
        val fitting = minOf(limit, fitting(heights))
        val used = heights.take(fitting).fold(0, ::stacked)
        var y = top + (viewport - top - used).coerceAtLeast(0) / 2
        return heights.mapIndexed { i, h ->
            if (i == fitting) y = maxOf(y, viewport)
            val at = y
            if (h > 0) y += h + spacing
            at
        }
    }

    private companion object {
        const val MIN_WIDTH = 48
        const val FIT_ROUNDS = 8
    }
}

/** Una línea de datos cortos: los que no caben enteros (por orden) no se muestran, en vez de cortarse. */
@Composable
internal fun FitRow(spacing: Dp, content: @Composable () -> Unit) {
    Layout(content, measurePolicy = remember(spacing) { FitRowPolicy(spacing) })
}

private class FitRowPolicy(private val spacing: Dp) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val gap = spacing.roundToPx()
        val shown = mutableListOf<Placeable>()
        var used = 0
        for (m in measurables) {
            val p = m.measure(Constraints())
            val next = used + p.width + if (shown.isEmpty()) 0 else gap
            if (next > constraints.maxWidth) break
            used = next
            shown += p
        }
        val height = shown.maxOfOrNull { it.height } ?: 0
        return layout(used, height) {
            var x = 0
            shown.forEach { p ->
                p.placeRelative(x, (height - p.height) / 2)
                x += p.width + gap
            }
        }
    }

    /** [RoundScreenColumn] pregunta el alto antes de medir. */
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.maxOfOrNull { it.maxIntrinsicHeight(Constraints.Infinity) } ?: 0
}

/** Cifra grande en una línea: de tamaño fijo y, si no cabe entre los botones de los lados, algo más pequeña. */
@Composable
internal fun FigureText(text: String, size: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    BasicText(
        text,
        modifier = modifier,
        style = FigureStyle.copy(color = color, textAlign = TextAlign.Center),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = fixedSp(MIN_FIGURE), maxFontSize = fixedSp(size), stepSize = 0.5.sp),
    )
}

/**
 * Lo que manda en la pantalla con un botón a cada lado, a la altura donde la esfera es más ancha. El alto es fijo
 * ([height]) para que la columna sepa colocarlo.
 */
@Composable
internal fun SideButtonsRow(height: Dp, start: @Composable () -> Unit, end: @Composable () -> Unit, center: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(height), verticalAlignment = Alignment.CenterVertically) {
        start()
        Box(Modifier.weight(1f).padding(horizontal = 2.dp), contentAlignment = Alignment.Center) { center() }
        end()
    }
}

/** Crece con la letra del sistema, pero no pasa de [max] dp. */
@Composable
@ReadOnlyComposable
internal fun cappedSp(value: Float, max: Float): TextUnit = minOf(value, max / LocalDensity.current.fontScale).sp

/**
 * [KickerStyle] para nombres de ejercicio: sin sitio de sobra, con las letras más juntas; crece con la letra del sistema
 * hasta [MAX_KICKER], para que el nombre quepa entero en dos líneas en las esferas más pequeñas.
 */
internal val fittedKicker: TextStyle
    @Composable @ReadOnlyComposable
    get() = if (compactScreen) {
        KickerStyle.copy(letterSpacing = 0.3.sp, fontSize = cappedSp(KickerStyle.fontSize.value, MAX_KICKER))
    } else {
        KickerStyle
    }

/** Datos cortos de arriba de la esfera, donde hay menos ancho: crecen con la letra del sistema hasta [MAX_METRIC]. */
internal val metricStyle: TextStyle
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.typography.labelSmall.let { it.copy(fontSize = cappedSp(it.fontSize.value, MAX_METRIC)) }

/**
 * Título de una lista, en dos líneas como mucho. Con letra grande va sin el aire de [ListHeader]: queda más pegado a la
 * lista y así un título de dos líneas no sube hasta la hora ni se corta por arriba.
 */
@Composable
internal fun ScreenTitle(text: String, color: Color = Color.Unspecified) {
    if (largeFont) {
        TitleText(text, MaterialTheme.typography.titleSmall.copy(fontSize = cappedSp(14f, MAX_TITLE), lineHeight = cappedSp(16f, MAX_TITLE + 2)), color, Modifier.padding(horizontal = 16.dp, vertical = 2.dp).semantics { heading() })
    } else {
        ListHeader { TitleText(text, LocalTextStyle.current, color) }
    }
}

@Composable
private fun TitleText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = style, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
}

/** Botón redondo de los lados. */
internal val sideButtonSize: Dp
    @Composable @ReadOnlyComposable
    get() = if (compactScreen) 40.dp else 48.dp

/**
 * Texto de los botones del borde inferior (HECHA, EMPEZAR, Guardar rutina, Terminar…): siempre en una sola línea y
 * entero. Usa el tamaño de letra del usuario y solo encoge si con ese tamaño no cabe en el botón.
 */
@Composable
internal fun EdgeLabel(
    text: String,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
) {
    val base = MaterialTheme.typography.labelMedium
    val size = if (fontSize == TextUnit.Unspecified) base.fontSize else fontSize
    BasicText(
        text,
        style = base.copy(
            color = LocalContentColor.current,
            fontSize = size,
            fontWeight = fontWeight ?: base.fontWeight,
            letterSpacing = if (letterSpacing == TextUnit.Unspecified) base.letterSpacing else letterSpacing,
            textAlign = TextAlign.Center,
        ),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = MIN_EDGE_FONT, maxFontSize = size, stepSize = 0.5.sp),
    )
}

private val MIN_EDGE_FONT = 9.sp
private const val MIN_FIGURE = 18f
private const val MAX_KICKER = 12f
private const val MAX_METRIC = 15.5f
private const val MAX_TITLE = 16.5f
private val LINE_GAP = 2.dp
private const val LARGE_FONT_SCALE = 1.1f
private const val SMALL_SCREEN_DP = 225
