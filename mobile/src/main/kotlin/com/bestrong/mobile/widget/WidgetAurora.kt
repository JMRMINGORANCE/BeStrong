package com.bestrong.mobile.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Box
import androidx.glance.layout.padding
import androidx.glance.unit.ColorProvider

/**
 * Colores Aurora de los widgets: oscuro (fondo 0B0B12, tarjetas 15151F, violeta 7656F5) y claro (fondo F4F3FA,
 * violeta 6243E8); cada color sigue el modo claro u oscuro del sistema.
 */
internal object WidgetAurora {
    val background = ColorProvider(day = Color(0xFFF4F3FA), night = Color(0xFF0B0B12))
    val card = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF15151F))
    val border = ColorProvider(day = Color(0xFFE3E0F0), night = Color(0xFF262636))
    val text = ColorProvider(day = Color(0xFF15151F), night = Color(0xFFF3F2FA))
    val muted = ColorProvider(day = Color(0xFF6B6880), night = Color(0xFF9B98B0))
    val primary = ColorProvider(day = Color(0xFF6243E8), night = Color(0xFF7656F5))
    val onPrimary = ColorProvider(Color.White)
    val onPrimaryMuted = ColorProvider(Color(0xCCFFFFFF))

    /** Días hechos. */
    val done = ColorProvider(day = Color(0xFF22B573), night = Color(0xFF4ADE9A))
    val onDone = ColorProvider(Color(0xFF0B0B12))

    /** Récords y racha. */
    val record = ColorProvider(day = Color(0xFFC98A00), night = Color(0xFFFFC857))

    val radius: Dp = 24.dp
}

/** Tarjeta Aurora con borde sutil de 1 dp (Glance no tiene bordes: se dibuja con dos capas). */
@Composable
internal fun AuroraCard(
    modifier: GlanceModifier = GlanceModifier,
    radius: Dp = 18.dp,
    fill: ColorProvider = WidgetAurora.card,
    inner: GlanceModifier = GlanceModifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.background(WidgetAurora.border).cornerRadius(radius).padding(1.dp)) {
        Box(modifier = inner.background(fill).cornerRadius(radius - 1.dp)) { content() }
    }
}
