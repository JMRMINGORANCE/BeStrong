package com.bestrong.mobile.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.stats.MuscleTargets
import com.bestrong.core.stats.VolumeStatus
import com.bestrong.core.util.formatWeight
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.statusColors

/** Los músculos que salen en el mapa y en la lista (sin cuerpo completo ni cardio). */
private val LISTED_MUSCLES = MuscleGroup.entries - MuscleGroup.FULL_BODY - MuscleGroup.CARDIO

/**
 * «Mapa muscular»: Semana (series de la semana en grande, la silueta en la escala de color y su leyenda),
 * 30 días, Tendencia (8 semanas) y Recuperación (días desde la última vez y agujetas).
 */
@Composable
fun MuscleMapCard(stats: ProfileStats, advanced: AdvancedStats, target: Int) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.mu_tab_week),
        stringResource(R.string.mu_tab_30d),
        stringResource(R.string.mu_tab_trend),
        stringResource(R.string.mu_tab_recovery),
    )
    ProgressCard {
        Text(stringResource(R.string.aur_progreso_muscle_map), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        CompactSegments(tabs, tab) { tab = it }
        when (tab) {
            0 -> WeekMapContent(stats.weeklyMuscles, target)
            1 -> Muscles30dContent(stats.muscles30d)
            2 -> MuscleTrendContent(stats.muscleTrend, target)
            else -> MuscleRecoveryContent(advanced)
        }
    }
}

/** Segmentos pequeños dentro de una tarjeta; la etiqueta encoge antes de cortarse («Recuper…»). */
@Composable
private fun CompactSegments(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(scheme.surfaceContainerHigh).padding(3.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(11.dp))
                    .background(if (on) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(i) })
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.text.BasicText(
                    label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (on) scheme.onSurface else scheme.onSurfaceVariant,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    // Con letra muy grande, «Recupe…» mejor que cortado a media letra
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                )
            }
        }
    }
}

/** «58 series esta semana · quedan 3 días», la silueta y la leyenda de la escala. */
@Composable
private fun WeekMapContent(weekly: Map<MuscleGroup, Double>, target: Int) {
    val total = LISTED_MUSCLES.sumOf { weekly[it] ?: 0.0 }
    val daysLeft = 7 - java.time.LocalDate.now().dayOfWeek.value
    val caption = stringResource(R.string.aur_progreso_week_sets) +
        (if (daysLeft > 0) " · " + pluralStringResource(R.plurals.aur_progreso_days_left, daysLeft, daysLeft) else "")
    Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Bottom) {
        Text(formatWeight(total), style = MaterialTheme.typography.displaySmall, fontFamily = FigureFont, fontWeight = FontWeight.Bold)
        Text(caption, Modifier.padding(start = 10.dp, bottom = 6.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    BodyMuscleMap(weekly, target)
    IntensityLegend(target)
}

/** «Series esta semana  0 ▢▢▢▢ 10+»: la escala de color del mapa. */
@Composable
private fun IntensityLegend(target: Int) {
    val colors = intensityColors()
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.aur_progreso_legend), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("0", style = MaterialTheme.typography.labelSmall, fontFamily = FigureFont, color = MaterialTheme.colorScheme.onSurfaceVariant)
        for (i in 0 until INTENSITY_LEVELS) {
            Box(Modifier.padding(start = 4.dp).width(20.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(colors[i]))
        }
        Text("$target+", Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelSmall, fontFamily = FigureFont, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * «Por músculo»: las series de cada músculo frente a tu mínimo semanal, de más a menos avanzado; cumplido en
 * verde con su ✓, y por encima de 20 con el aviso de volumen alto. Debajo, el mínimo que se puede elegir.
 */
@Composable
fun PerMuscleCard(weekly: Map<MuscleGroup, Double>, target: Int, onTarget: (Int) -> Unit) {
    val ranked = LISTED_MUSCLES.sortedByDescending { ((weekly[it] ?: 0.0) / target.coerceAtLeast(1)).coerceAtMost(1.0) * 1000 + (weekly[it] ?: 0.0) }
    ProgressCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.aur_progreso_per_muscle), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.aur_progreso_done_of_target), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            stringResource(R.string.muscle_map_body, target, MuscleTargets.MAX_WEEKLY_SETS.toInt()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ranked.forEach { m -> MuscleProgressRow(m, weekly[m] ?: 0.0, target) }
        WeeklyTargetChips(target, onTarget)
    }
}

/** Un músculo: nombre, lo que falta (o ✓), «hechas/objetivo» y su barra. */
@Composable
private fun MuscleProgressRow(m: MuscleGroup, sets: Double, target: Int) {
    val status = MuscleTargets.status(sets, target.toDouble())
    val met = sets >= target
    val name = m.label()
    val statusText = status.label()
    val setsText = stringResource(R.string.n_sets_value, formatWeight(sets))
    val done = enfoque.done
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$name: $setsText, $statusText" }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            when {
                status == VolumeStatus.HIGH -> Text(statusText, style = MaterialTheme.typography.labelMedium, color = statusColors.bad, maxLines = 1)
                met -> Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = done)
                else -> Text(
                    stringResource(R.string.aur_progreso_missing, formatWeight(target - sets)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Text(
                formatWeight(sets),
                Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.titleSmall,
                fontFamily = FigureFont,
                fontWeight = FontWeight.Bold,
                color = if (met) done else MaterialTheme.colorScheme.onSurface,
            )
            Text("/$target", style = MaterialTheme.typography.labelMedium, fontFamily = FigureFont, color = if (met) done else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val fraction = (sets / target.coerceAtLeast(1)).coerceIn(0.0, 1.0).toFloat()
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).height(8.dp).clip(CircleShape).background(if (met) done else enfoque.action))
        }
    }
}

/** Tu mínimo semanal (también lo usan Inicio y el widget). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyTargetChips(target: Int, onTarget: (Int) -> Unit) {
    // FlowRow: con letra grande los chips bajan de línea en vez de salirse
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.Center) {
        Text(stringResource(R.string.weekly_sets_target), style = MaterialTheme.typography.labelMedium, modifier = Modifier.align(Alignment.CenterVertically))
        for (n in TARGET_CHOICES) {
            val described = stringResource(R.string.n_sets_value, "$n")
            FilterChip(selected = n == target, onClick = { onTarget(n) }, label = { Text("$n") }, modifier = Modifier.semantics { contentDescription = described })
        }
    }
}

/** Mínimos semanales que se pueden elegir. */
private val TARGET_CHOICES = listOf(6, 8, 10, 12, 15)

/** Series por músculo de los últimos 30 días, de más a menos. */
@Composable
private fun Muscles30dContent(muscles: Map<MuscleGroup, Double>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (muscles.isEmpty()) Text(stringResource(R.string.no_data_yet), style = MaterialTheme.typography.bodySmall)
        val max = muscles.values.maxOrNull() ?: 1.0
        muscles.forEach { (m, sets) ->
            Row {
                Text(m.label(), Modifier.weight(0.4f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                LinearProgressIndicator(progress = { (sets / max).toFloat() }, modifier = Modifier.weight(0.45f).padding(top = 8.dp))
                Text(formatWeight(sets), Modifier.weight(0.15f).padding(start = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
