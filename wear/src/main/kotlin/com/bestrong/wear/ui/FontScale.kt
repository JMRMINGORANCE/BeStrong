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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
