package com.bestrong.mobile.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.mobile.shared.R

/**
 * Barra de pestañas flotante del rediseño Bento: una píldora separada de los bordes, con la pestaña elegida rellena
 * del color de acción. Solo en móvil en vertical; en pantallas anchas (Fold abierto) sigue el raíl lateral.
 */
@Composable
internal fun FloatingNavBar(current: TopLevel?, unreadIdeas: Boolean, showLabels: Boolean, onSelect: (TopLevel) -> Unit) {
    if (com.bestrong.mobile.ui.theme.isAurora) {
        AuroraNavBar(current, unreadIdeas, onSelect)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp)
            .clip(shape)
            .background(scheme.surfaceContainer)
            .border(1.dp, scheme.outlineVariant, shape)
            .padding(6.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        TopLevel.entries.forEach { dest ->
            val selected = dest == current
            val label = stringResource(dest.label)
            val badge = dest == TopLevel.IDEAS && unreadIdeas
            val description = if (badge) "$label, ${stringResource(R.string.ideas_unread_badge)}" else label
            val container by animateColorAsState(if (selected) scheme.primary else Color.Transparent, label = "tab")
            val content by animateColorAsState(if (selected) scheme.onPrimary else scheme.onSurfaceVariant, label = "tabText")
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(container)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(dest) })
                    .semantics { contentDescription = description }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                BadgedBox(badge = { if (badge) Badge() }) {
                    Icon(dest.icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
                }
                // Con letra muy grande no caben las cinco etiquetas: solo la de la pestaña elegida
                if (showLabels || selected) {
                    Text(
                        label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.3.sp),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

/**
 * Barra de Aurora: una píldora flotante con borde fino; la pestaña elegida se ensancha en una pastilla violeta con su
 * icono y su nombre, y las demás quedan solo con el icono (su nombre lo lee TalkBack).
 */
@Composable
private fun AuroraNavBar(current: TopLevel?, unreadIdeas: Boolean, onSelect: (TopLevel) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
            .clip(shape)
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.94f))
            .border(1.dp, scheme.outline.copy(alpha = 0.35f), shape)
            .padding(6.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TopLevel.entries.forEach { dest ->
            val selected = dest == current
            val label = stringResource(dest.label)
            val badge = dest == TopLevel.IDEAS && unreadIdeas
            val description = if (badge) "$label, ${stringResource(R.string.ideas_unread_badge)}" else label
            val container by animateColorAsState(if (selected) scheme.primary else Color.Transparent, label = "tab")
            val content by animateColorAsState(if (selected) scheme.onPrimary else scheme.onSurfaceVariant, label = "tabText")
            // Con letra grande la pastilla elegida se ensancha más para que quepa su nombre
            val wide = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f
            val weight by androidx.compose.animation.core.animateFloatAsState(
                if (!selected) {
                    1f
                } else if (wide) {
                    2.8f
                } else {
                    2.1f
                },
                label = "tabWeight",
            )
            Row(
                Modifier
                    .weight(weight)
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(container)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(dest) })
                    .semantics { contentDescription = description }
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BadgedBox(badge = { if (badge) Badge() }) {
                    Icon(dest.icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
                }
                if (selected) {
                    // Encoge antes de cortarse («Prog…») con letra del sistema grande
                    val style = MaterialTheme.typography.labelLarge
                    androidx.compose.foundation.text.BasicText(
                        label,
                        style = style.copy(fontWeight = FontWeight.SemiBold, color = content),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize),
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}
