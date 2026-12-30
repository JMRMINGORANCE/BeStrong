package com.bestrong.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Colores encima del bloque de acción (rediseño Bento): el texto y los iconos en su color de texto, los secundarios
 * atenuados y la acción invertida (botón oscuro con el texto del acento). Los menús y diálogos que se abran dentro
 * siguen con sus colores normales (no se tocan superficie ni texto de superficie).
 */
@Composable
fun HeroColors(content: @Composable () -> Unit) {
    val s = MaterialTheme.colorScheme
    val on = s.onPrimary
    MaterialTheme(
        colorScheme = s.copy(
            primary = on,
            onPrimary = s.primary,
            tertiary = on,
            // Texto secundario legible sobre el violeta (al 74 % no llegaba a 4,5:1)
            onSurfaceVariant = on.copy(alpha = 0.9f),
            outline = on.copy(alpha = 0.45f),
            outlineVariant = on.copy(alpha = 0.16f),
            surfaceContainerHigh = on.copy(alpha = 0.12f),
            surfaceContainerHighest = on.copy(alpha = 0.2f),
        ),
    ) {
        CompositionLocalProvider(LocalContentColor provides on) { content() }
    }
}

/**
 * Bloque destacado liso del color de acción, con esquinas de tesela y [HeroColors] dentro: para lo más importante de
 * cada pantalla (lo que toca hoy, el entreno terminado, proponer una idea).
 */
@Composable
fun HeroBlock(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.primary)
    Column(
        (if (onClick != null) base.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick) else base).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val scope = this
        HeroColors { scope.content() }
    }
}
