package com.bestrong.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.kickerCase

/**
 * Cabecera de las pestañas de «Enfoque»: una etiqueta pequeña encima («MARTES 3 NOV»), el título grande y, a la
 * derecha, las [actions] y el avatar que abre Tú (récords, medidas, ajustes y comunidad).
 */
@Composable
fun EnfoqueHeader(
    kicker: String,
    title: String,
    onOpenProfile: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(kicker.kickerCase(), style = KickerStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp).semantics { heading() },
            )
        }
        actions()
        if (onOpenProfile != null) ProfileAvatar(onOpenProfile)
    }
}

/** El círculo del avatar: abre Tú. */
@Composable
fun ProfileAvatar(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Person, contentDescription = stringResource(R.string.nav_you), modifier = Modifier.size(20.dp))
        }
    }
}

/** Fondo y texto de un segmento: el elegido en blanco en Bento, resaltado en los demás estilos. */
@Composable
private fun segmentColors(on: Boolean, bento: Boolean): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    val scheme = MaterialTheme.colorScheme
    return when {
        on && bento -> scheme.onSurface to scheme.surfaceContainerLowest
        on -> scheme.surfaceContainerHighest to scheme.onSurface
        else -> scheme.surfaceContainer to scheme.onSurfaceVariant
    }
}

/**
 * Selector de segmentos (Historial · Cuerpo · Fuerza, Rutinas · Ejercicios…): una pista con el elegido resaltado.
 */
@Composable
fun EnfoqueSegments(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    // Bento: una píldora con el elegido en blanco (sin borde); los demás estilos, la pista con su borde
    val bento = com.bestrong.mobile.ui.theme.LocalAppearance.current.style.isBento
    // Aurora: pista de esquinas grandes con borde fino y el elegido como una pastilla más clara
    val aurora = com.bestrong.mobile.ui.theme.isAurora
    val shape = when {
        bento -> CircleShape
        aurora -> RoundedCornerShape(16.dp)
        else -> RoundedCornerShape(12.dp)
    }
    val itemShape = when {
        bento -> CircleShape
        aurora -> RoundedCornerShape(12.dp)
        else -> RoundedCornerShape(9.dp)
    }
    Row(
        modifier.fillMaxWidth().clip(shape).background(scheme.surfaceContainer)
            .then(if (bento) Modifier else Modifier.border(1.dp, scheme.outlineVariant, shape))
            .padding(if (bento || aurora) 4.dp else 3.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(if (bento) 4.dp else 3.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = if (bento || aurora) 44.dp else 40.dp)
                    .clip(itemShape)
                    .background(segmentColors(on, bento).first)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(i) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontFamily = FigureFont,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.labelLarge,
                    color = segmentColors(on, bento).second,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
