package com.bestrong.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.LocalContentColor
import androidx.wear.compose.material3.MaterialTheme

/**
 * Tamaño fijo para las cifras enormes (peso, cuenta atrás, cronómetro): ya son grandes y, si crecieran con la letra
 * del sistema, no cabrían en la esfera. El resto del texto sí sigue el tamaño de letra que elige el usuario.
 * También para las cifras cortas dentro de botones redondos de tamaño fijo («-15», «+15», «−», «+»).
 */
@Composable
@ReadOnlyComposable
internal fun fixedSp(value: Float): TextUnit = (value / LocalDensity.current.fontScale).sp

/**
 * Columna de pantalla completa para las pantallas que no son listas (entreno, descanso, «Siguiente ejercicio»,
 * cardio, calibración): centrada cuando todo cabe y desplazable con el dedo cuando no (letra grande del sistema),
 * para que ningún texto ni botón quede cortado por el borde de la esfera. La corona sigue siendo de la pantalla.
 * Lo exige la calidad de apps de Wear OS de Google Play (tamaño de letra del sistema).
 */
@Composable
internal fun AdaptiveScreenColumn(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    spacing: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val minHeight = maxHeight
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = minHeight)
                .padding(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterVertically),
            content = content,
        )
    }
}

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
