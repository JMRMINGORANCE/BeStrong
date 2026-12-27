package com.bestrong.mobile.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.core.library.TrainingProgram
import com.bestrong.mobile.feature.home.R as HomeR
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.isAurora
import com.bestrong.mobile.ui.theme.kickerCase

/**
 * Hoy de quien acaba de llegar (sin rutinas): «Tu primer entreno» con dos teselas grandes, el entreno libre y el
 * programa a medida (destacado en el color de acción). En Aurora, con un brillo violeta en la esquina.
 */
@Composable
internal fun FirstWorkoutCard(onEmpty: () -> Unit, onPrograms: () -> Unit) {
    val glow = MaterialTheme.colorScheme.primary.copy(alpha = if (isAurora) FIRST_GLOW_ALPHA else 0f)
    Column(
        Modifier.fillMaxWidth().cardSurface(MaterialTheme.shapes.extraLarge)
            .drawBehind {
                val r = size.width * 0.55f
                val c = androidx.compose.ui.geometry.Offset(size.width, 0f)
                drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), center = c, radius = r), radius = r, center = c)
            }
            .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(stringResource(HomeR.string.aur_home_first_kicker).kickerCase(), style = KickerStyle, color = accentText)
        Text(
            stringResource(HomeR.string.aur_home_first_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            fontSize = 28.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
        )
        Text(stringResource(HomeR.string.aur_home_first_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val tile = Modifier.weight(1f).fillMaxHeight()
            StartTile(Icons.Default.Add, stringResource(R.string.home_empty_workout), stringResource(HomeR.string.aur_home_free_body), highlighted = false, onClick = onEmpty, modifier = tile)
            StartTile(Icons.Default.AutoAwesome, stringResource(R.string.home_browse_programs), stringResource(HomeR.string.aur_home_guided_body), highlighted = true, onClick = onPrograms, modifier = tile)
        }
    }
}

private const val FIRST_GLOW_ALPHA = 0.35f

/** Una de las dos teselas grandes: el icono en su cuadro arriba y, abajo, el título y una línea de qué es. */
@Composable
private fun StartTile(icon: ImageVector, title: String, body: String, highlighted: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val content = if (highlighted) scheme.onPrimary else scheme.onSurface
    Column(
        modifier
            .heightIn(min = TILE_MIN_HEIGHT)
            .then(if (highlighted) Modifier.clip(shape).background(scheme.primary) else Modifier.cardSurface(shape, scheme.surfaceContainerHigh))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(if (highlighted) scheme.onPrimary.copy(alpha = 0.18f) else scheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(22.dp), tint = content)
        }
        Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = content)
        Text(body, Modifier.padding(top = 3.dp), style = MaterialTheme.typography.bodySmall, color = if (highlighted) content.copy(alpha = 0.86f) else scheme.onSurfaceVariant)
    }
}

/** Alto mínimo de las teselas de «Tu primer entreno» (con letra grande crecen). */
private val TILE_MIN_HEIGHT = 164.dp

/**
 * «Programas listos»: los más elegidos en tarjetas que se deslizan de lado (tocar una la añade) y «Ver todos», que abre
 * el creador de programas.
 */
@Composable
internal fun ReadyPrograms(quick: List<TrainingProgram>, onQuick: (TrainingProgram) -> Unit, onSeeAll: () -> Unit) {
    val language = com.bestrong.mobile.ui.components.appLanguage()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BlockTitle(stringResource(HomeR.string.aur_home_ready_programs), Modifier.weight(1f))
            TextButton(onClick = onSeeAll) { Text(stringResource(HomeR.string.aur_home_see_all), color = accentText, fontWeight = FontWeight.Medium) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            quick.forEach { p -> ReadyProgramCard(p.name(language), p.daysPerWeek) { onQuick(p) } }
        }
    }
}

/** Un programa listo: «3×» en el color de acción, el nombre, los días y la semana tipo en siete cuadros. */
@Composable
private fun ReadyProgramCard(name: String, days: Int, onClick: () -> Unit) {
    Column(
        Modifier.width(PROGRAM_CARD_WIDTH).cardSurface()
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.quick_program_add), onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.home_programs).kickerCase(), Modifier.weight(1f), style = KickerStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$days×", fontFamily = FigureFont, fontWeight = FontWeight.Bold, color = accentText, modifier = Modifier.clearAndSetSemantics {})
        }
        Column {
            Text(name, style = MaterialTheme.typography.titleMedium, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.quick_program_days, days), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        WeekPattern(days)
    }
}

/** La semana tipo de un programa de [days] días, repartidos (3 → L X V): solo de adorno, TalkBack ya lee los días. */
@Composable
private fun WeekPattern(days: Int) {
    val locale = LocalConfiguration.current.locales[0]
    val on = (0 until days).map { it * DAYS_IN_WEEK / days }.toSet()
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        java.time.DayOfWeek.entries.forEachIndexed { i, d ->
            val lit = i in on
            Box(
                Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (lit) accentText else MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    d.getDisplayName(java.time.format.TextStyle.NARROW, locale),
                    fontSize = 10.sp,
                    fontWeight = if (lit) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (lit) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private const val DAYS_IN_WEEK = 7
private val PROGRAM_CARD_WIDTH = 206.dp

/** Fila «En el reloj · Empieza desde la muñeca» con su icono y la flecha. */
@Composable
internal fun WatchRow(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().cardSurface(RoundedCornerShape(22.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Watch, null, tint = enfoque.action)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(stringResource(R.string.home_on_watch), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(stringResource(HomeR.string.aur_home_watch_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
