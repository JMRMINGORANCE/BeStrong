package com.bestrong.mobile.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.EnfoqueHeader
import com.bestrong.mobile.ui.components.ProfileAvatar
import com.bestrong.mobile.ui.theme.LocalAppearance
import com.bestrong.mobile.ui.theme.isAurora

/**
 * Superficie de tarjeta de Hoy: el color de tarjeta y, en Aurora (y en los estilos con borde), el filo fino que la
 * separa del fondo. En Bento, teselas lisas sin borde.
 */
@Composable
internal fun Modifier.cardSurface(
    shape: Shape = MaterialTheme.shapes.large,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
): Modifier {
    val bordered = isAurora || !LocalAppearance.current.style.isSoft
    return clip(shape).background(color, shape).then(if (bordered) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape) else Modifier)
}

/** Texto del color de acción que se lee sobre las tarjetas (violeta claro en Aurora oscuro, violeta en el claro). */
internal val accentText: Color
    @Composable get() = lerp(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onSurface, ACCENT_TEXT_MIX)

private const val ACCENT_TEXT_MIX = 0.4f

/** «Jueves, 24 de diciembre»: el día de la semana y el mes enteros, en el idioma de la app. */
@Composable
internal fun longToday(): String {
    val locale = LocalConfiguration.current.locales[0]
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
    return java.time.format.DateTimeFormatter.ofPattern(pattern, locale).format(java.time.LocalDate.now()).replaceFirstChar { it.titlecase(locale) }
}

/**
 * Cabecera de Hoy. En Aurora, la fecha en gris encima y «Hoy» muy grande, con [actions] y el avatar a la derecha; en
 * los demás estilos, la cabecera de siempre.
 */
@Composable
internal fun HoyHeader(onOpenProfile: () -> Unit, actions: @Composable RowScope.() -> Unit) {
    if (!isAurora) {
        val now = java.time.LocalDate.now()
        val date = java.time.format.DateTimeFormatter.ofPattern("EEEE d MMM", LocalConfiguration.current.locales[0]).format(now)
        EnfoqueHeader(kicker = date, title = stringResource(R.string.nav_today), onOpenProfile = onOpenProfile, actions = actions)
        return
    }
    // La fecha en su propia línea, a todo lo ancho: el gimnasio y la lupa no la cortan
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
        Text(longToday(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.nav_today),
                style = MaterialTheme.typography.headlineLarge,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                maxLines = 1,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            actions()
            ProfileAvatar(onOpenProfile)
        }
    }
}

/** Título de un bloque de Hoy («Rutinas», «Programas listos»): más grande y en la letra de los títulos. */
@Composable
internal fun BlockTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Los aros finos que asoman por la esquina del bloque de «Hoy toca» (solo decoración). */
internal fun DrawScope.heroRings(color: Color) {
    val center = androidx.compose.ui.geometry.Offset(size.width, 0f)
    val stroke = Stroke(width = 1.5.dp.toPx())
    listOf(60, 90, 120).forEach { r -> drawCircle(color, radius = r.dp.toPx(), center = center, style = stroke) }
}
