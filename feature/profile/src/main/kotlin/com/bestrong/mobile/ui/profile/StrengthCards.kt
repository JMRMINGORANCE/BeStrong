package com.bestrong.mobile.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bestrong.core.model.Exercise
import com.bestrong.core.stats.Achievement
import com.bestrong.core.stats.PersonalRecord
import com.bestrong.core.util.formatDuration
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.exerciseLabel
import com.bestrong.mobile.ui.components.formatShortDate
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.kickerCase

/**
 * «Tu reto»: el próximo 1RM redondo del básico más hecho, en grande sobre el color de acción, el anillo con lo
 * que llevas y, debajo, tu 1RM de ahora, lo que falta y la fecha estimada.
 */
@Composable
fun ChallengeHero(challenge: Triple<String, Double, Long>, best: List<PersonalRecord>) {
    val (lift, target, eta) = challenge
    val unit = LocalWeightUnit.current
    val current = best.firstOrNull { it.exerciseId == lift }?.value
    com.bestrong.mobile.ui.components.HeroCard(Modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.aur_progreso_challenge).kickerCase(), style = KickerStyle, color = LocalContentColor.current.copy(alpha = 0.8f))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(unit.format(target), style = MaterialTheme.typography.displaySmall, fontFamily = FigureFont, fontWeight = FontWeight.Bold)
                    Text(unit.label, Modifier.padding(start = 6.dp, bottom = 6.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(stringResource(R.string.aur_progreso_challenge_lift, liftName(lift)), style = MaterialTheme.typography.bodyMedium)
            }
            if (current != null && target > 0) ProgressRing((current / target).toFloat().coerceIn(0f, 1f))
        }
        Row(
            Modifier.padding(top = 10.dp).fillMaxWidth().clip(MaterialTheme.shapes.small).background(LocalContentColor.current.copy(alpha = 0.14f)).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (current != null) {
                Text(stringResource(R.string.aur_progreso_challenge_now, unit.format(current, withUnit = true)), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f).width(8.dp))
            }
            val left = if (current != null) unit.format((target - current).coerceAtLeast(0.0), withUnit = true) else unit.format(target, withUnit = true)
            Text(stringResource(R.string.aur_progreso_challenge_left, left, formatShortDate(eta)), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
        }
    }
}

/** Anillo con el % del reto en el centro. */
@Composable
private fun ProgressRing(progress: Float) {
    val color = LocalContentColor.current
    val percent = java.text.NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0])
        .apply { roundingMode = java.math.RoundingMode.FLOOR }.format(progress)
    Box(Modifier.padding(start = 12.dp).size(92.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(92.dp)) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(color.copy(alpha = 0.25f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(color, -90f, 360f * progress, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text(percent, style = MaterialTheme.typography.titleLarge, fontFamily = FigureFont, fontWeight = FontWeight.Bold)
    }
}

/** «Mejores 1RM estimados»: uno por ejercicio con su fecha; tocarlo abre su detalle (donde están las demás marcas). */
@Composable
fun BestOneRmCard(
    best: List<PersonalRecord>,
    exerciseOf: (String) -> Exercise?,
    onOpenExercise: (String) -> Unit,
    trends: Map<String, List<Double>> = emptyMap(),
) {
    ProgressCard(contentPadding = 16.dp) {
        Text(stringResource(R.string.best_1rm), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (best.isEmpty()) Text(stringResource(R.string.complete_sets_for_records), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        best.forEachIndexed { i, pr ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // Con mancuernas como total del par, el mismo número que en el detalle del ejercicio (también los propios)
            val pair = (exerciseOf(pr.exerciseId) ?: com.bestrong.core.library.ExerciseLibrary.byId(pr.exerciseId))
                ?.let { com.bestrong.mobile.ui.components.pairFactor(it) } ?: 1
            BestRow(pr, pair, trends[pr.exerciseId].orEmpty()) { onOpenExercise(pr.exerciseId) }
        }
    }
}

@Composable
private fun BestRow(pr: PersonalRecord, pair: Int, trend: List<Double>, onClick: () -> Unit) {
    val unit = LocalWeightUnit.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(MaterialTheme.shapes.extraSmall).clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(MaterialTheme.shapes.extraSmall).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.FitnessCenter, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(pr.exerciseLabel(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(formatShortDate(pr.dateEpochMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trend.size >= 2) OneRmTrendColumn(trend.map { it * pair })
        Text(unit.format(pr.value * pair), style = MaterialTheme.typography.titleLarge, fontFamily = FigureFont, fontWeight = FontWeight.Bold)
        Text(unit.label, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Mini gráfica de los últimos 1RM y el cambio desde el primero («+4 kg»: verde si sube, apagado si no). */
@Composable
private fun OneRmTrendColumn(trend: List<Double>) {
    val unit = LocalWeightUnit.current
    // En unidades enteras: un 1RM estimado tiene decimales que aquí solo serían ruido («+3,33 kg»)
    val steps = kotlin.math.round(unit.fromKg(com.bestrong.core.stats.OneRmTrend.delta(trend) ?: 0.0))
    val up = steps > 0
    val sign = when {
        up -> "+"
        steps < 0 -> "\u2212"
        else -> ""
    }
    Column(Modifier.padding(end = 12.dp), horizontalAlignment = Alignment.End) {
        Sparkline(trend, MaterialTheme.colorScheme.primary)
        Text(
            sign + unit.format(unit.toKg(kotlin.math.abs(steps)), withUnit = true),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (up) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Sparkline(values: List<Double>, color: androidx.compose.ui.graphics.Color) {
    Canvas(Modifier.size(64.dp, 24.dp).clearAndSetSemantics {}) {
        val min = values.min()
        val range = (values.max() - min).takeIf { it > 0 } ?: 1.0
        val stroke = 2.dp.toPx()
        val stepX = (size.width - stroke) / (values.size - 1)
        val h = size.height - stroke
        fun point(i: Int) = Offset(stroke / 2 + i * stepX, stroke / 2 + (h * (1 - (values[i] - min) / range)).toFloat())
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(point(0).x, point(0).y)
            for (i in 1 until values.size) point(i).let { lineTo(it.x, it.y) }
        }
        drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawCircle(color, stroke * 1.4f, point(values.size - 1))
    }
}

/** Logros por fila en la rejilla. */
private const val ACHIEVEMENTS_PER_ROW = 4

/** «Logros · 4 de 12»: los conseguidos en ámbar, los que faltan con candado (el más cercano, con su %). */
@Composable
fun AchievementsCard(all: List<Achievement>) {
    val unlocked = all.filter { it.unlocked }
    val locked = all.filter { !it.unlocked }.sortedByDescending { it.progress }
    val closest = locked.firstOrNull()
    ProgressCard(contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.achievements), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.achievements_count, unlocked.size, all.size), style = MaterialTheme.typography.labelLarge, fontFamily = FigureFont, color = enfoque.record)
        }
        (unlocked + locked).chunked(ACHIEVEMENTS_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { a -> AchievementTile(a, a == closest, Modifier.weight(1f)) }
                repeat(ACHIEVEMENTS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun AchievementTile(a: Achievement, closest: Boolean, modifier: Modifier) {
    val name = com.bestrong.mobile.ui.components.achievementLabelRes(a.id)?.let { stringResource(it) } ?: a.id
    val record = enfoque.record
    val shape = RoundedCornerShape(16.dp)
    // El % con el formato del idioma («45 %» / «45%»)
    val percent = java.text.NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0])
        .apply { roundingMode = java.math.RoundingMode.FLOOR }.format(a.progress)
    val spoken = if (a.unlocked) stringResource(R.string.aur_progreso_achievement_done, name) else stringResource(R.string.aur_progreso_achievement_locked, name, percent)
    Column(modifier.clearAndSetSemantics { contentDescription = spoken }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(52.dp).clip(shape)
                .background(if (a.unlocked) record.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, if (a.unlocked) record.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (a.unlocked) Icons.Default.EmojiEvents else Icons.Default.Lock, null, Modifier.size(22.dp), tint = if (a.unlocked) record else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            name,
            style = MaterialTheme.typography.labelSmall,
            color = if (a.unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (closest) Text(percent, style = MaterialTheme.typography.labelSmall, fontFamily = FigureFont, color = MaterialTheme.colorScheme.primary)
    }
}

/** Entrenos, racha, volumen y tiempo totales en una rejilla de 2 × 2, y cómo es un entreno típico. */
@Composable
fun StrengthTotalsCard(stats: ProfileStats) {
    val unit = LocalWeightUnit.current
    val divider = MaterialTheme.colorScheme.outlineVariant
    ProgressCard(contentPadding = 0.dp) {
        Column {
            Row(Modifier.height(IntrinsicSize.Min)) {
                TotalCell(stringResource(R.string.stat_workouts), "${stats.totalWorkouts}", null, Modifier.weight(1f))
                VerticalDivider(color = divider)
                TotalCell(stringResource(R.string.stat_streak), "${stats.weeklyStreak}", stringResource(R.string.aur_progreso_weeks_short), Modifier.weight(1f))
            }
            HorizontalDivider(color = divider)
            Row(Modifier.height(IntrinsicSize.Min)) {
                TotalCell(stringResource(R.string.stat_total_volume), unit.formatVolume(stats.totalVolume), null, Modifier.weight(1f))
                VerticalDivider(color = divider)
                TotalCell(stringResource(R.string.stat_time), formatDuration(stats.totalDurationSec), null, Modifier.weight(1f))
            }
            if (stats.totalWorkouts > 0) {
                val n = stats.totalWorkouts
                HorizontalDivider(color = divider)
                Text(
                    stringResource(R.string.stat_average_workout, formatDuration(stats.totalDurationSec / n), stats.totalSets / n, unit.formatVolume(stats.totalVolume / n)),
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TotalCell(label: String, value: String, suffix: String?, modifier: Modifier) {
    val spoken = listOfNotNull(value, suffix).joinToString(" ")
    Column(modifier.clearAndSetSemantics { contentDescription = "$label: $spoken" }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.Bottom) {
            androidx.compose.foundation.text.BasicText(
                value,
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FigureFont, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface),
                maxLines = 1,
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = MaterialTheme.typography.labelMedium.fontSize, maxFontSize = MaterialTheme.typography.headlineSmall.fontSize),
            )
            suffix?.let { Text(it, Modifier.padding(start = 4.dp, bottom = 3.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
