package com.bestrong.mobile.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.LocalAppearance
import com.bestrong.mobile.ui.theme.kickerCase

/*
 * Piezas comunes del rediseño Aurora en Tú, Medidas, Comida e Ideas: la tarjeta con borde fino, la cifra grande con su
 * unidad pequeña y la etiqueta en mayúsculas con aire. Funcionan en todos los estilos (en Bento, sin borde).
 */

/** Fondo de tarjeta: superficie, esquinas grandes y, salvo en Bento, borde fino. */
@Composable
internal fun Modifier.card(shape: Shape = MaterialTheme.shapes.extraLarge, color: Color = MaterialTheme.colorScheme.surfaceContainer): Modifier {
    val bento = LocalAppearance.current.style.isBento
    return this.clip(shape).background(color).then(if (bento) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape))
}

/** Tarjeta con su relleno: el contenedor de casi todo en estas pantallas. */
@Composable
internal fun AuroraCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    spacing: Dp = 12.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = modifier.fillMaxWidth().card()
    Column(
        (if (onClick != null) base.clickable(onClick = onClick) else base).padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** Cifra grande en la letra de las cifras con la unidad pequeña y gris al lado («78,4 kg»). */
@Composable
internal fun BigFigure(value: String, unit: String?, modifier: Modifier = Modifier, size: TextUnit = 28.sp, color: Color = Color.Unspecified) {
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        // Encoge antes de cortarse («8… cm») en teselas estrechas o con letra del sistema grande
        androidx.compose.foundation.text.BasicText(
            value,
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = FigureFont,
                fontWeight = FontWeight.Bold,
                fontSize = size,
                letterSpacing = (-0.03f * size.value).sp,
                lineHeight = size * 1.1f,
                color = color.takeOrElse { androidx.compose.material3.LocalContentColor.current },
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = size * 0.5f, maxFontSize = size),
            modifier = Modifier.weight(1f, fill = false),
        )
        unit?.let {
            Text(
                " $it",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(bottom = (size.value * 0.12f).dp),
            )
        }
    }
}

/** Etiqueta pequeña en mayúsculas con aire («PESO», «TE QUEDAN»); [accent] la pinta en violeta claro. */
@Composable
internal fun Kicker(text: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    Text(
        text.kickerCase(),
        modifier,
        style = KickerStyle,
        color = if (accent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Título de un bloque de la pantalla («Tu cuerpo») con un dato a la derecha. */
@Composable
internal fun BlockTitle(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
    }
}
