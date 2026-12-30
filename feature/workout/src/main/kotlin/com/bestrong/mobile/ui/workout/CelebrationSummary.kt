package com.bestrong.mobile.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.SessionRating
import com.bestrong.core.stats.formatValue
import com.bestrong.core.util.formatDuration
import com.bestrong.mobile.feature.workout.R as WR
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.exerciseLabel
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.kickerCase
import com.bestrong.mobile.ui.theme.statusColors

/**
 * Resumen de fin de entreno a pantalla completa («Enfoque»): «ENTRENO HECHO», las tres cifras (tiempo, volumen,
 * series), los récords en ámbar, la carga de la próxima vez, las etiquetas y Compartir / Listo. Sin adornos: con
 * récords solo vibra.
 */
@Composable
fun WorkoutSummaryDialog(
    summary: FinishedSummary,
    onSaveRoutine: () -> Unit,
    onDone: () -> Unit,
    onShare: () -> Unit = {},
    onRate: (SessionRating) -> Unit = {},
    onUpdateRoutine: () -> Unit = {},
    onShareText: () -> Unit = {},
    dumbbellTotal: Boolean = false,
    /** Etiquetas del diario («dormí-mal»…); vacío si no se usan. */
    onTags: ((List<String>) -> Unit)? = null,
    tagSuggestions: List<String> = emptyList(),
    /** Compartir la imagen de una subida de rango. */
    onShareRankUp: (com.bestrong.core.stats.RankUp) -> Unit = {},
) {
    val hasRecords = summary.records.isNotEmpty()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) { if (hasRecords || summary.rankUps.isNotEmpty()) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    // Un toque fuera sin querer no se lleva la valoración (Atrás y «Listo» sí cierran)
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false, decorFitsSystemWindows = false)) {
        // Con el brillo de fondo de Aurora (en los demás estilos, el fondo liso de siempre)
        com.bestrong.mobile.ui.theme.ScreenBackdrop {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                SummaryBody(summary, dumbbellTotal, onRate, onTags, tagSuggestions, onSaveRoutine, onUpdateRoutine, onShareText, onShareRankUp, Modifier.weight(1f))
                SummaryActions(onShare, onDone)
            }
        }
    }
}

/** Todo el resumen, desplazable: cabecera, cifras, récords, la próxima vez, cómo te has sentido y el detalle. */
@Composable
private fun SummaryBody(
    summary: FinishedSummary,
    dumbbellTotal: Boolean,
    onRate: (SessionRating) -> Unit,
    onTags: ((List<String>) -> Unit)?,
    tagSuggestions: List<String>,
    onSaveRoutine: () -> Unit,
    onUpdateRoutine: () -> Unit,
    onShareText: () -> Unit,
    onShareRankUp: (com.bestrong.core.stats.RankUp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val w = summary.workout
    val hasRecords = summary.records.isNotEmpty()
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SummaryHeader(summary)
        // Subir de rango es el momento del día: va justo debajo de la cabecera
        RankUpCelebration(summary.rankUps, onShareRankUp)
        GoalsAndAchievements(summary)
        KpiRow(summary)
        if (hasRecords) RecordsCard(summary)
        NextTimeCard(summary, dumbbellTotal)
        // Cómo ha ido: la valoración y las etiquetas para el diario (Historial → Diario), juntas
        SummaryCard {
            SessionRatingPicker(onRate)
            onTags?.let { set ->
                Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                Text(stringResource(R.string.diary_tags).kickerCase(), style = KickerStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                com.bestrong.mobile.ui.components.TagEditor(w.tags, tagSuggestions + com.bestrong.mobile.ui.components.defaultTagSuggestions(), set)
            }
        }
        VolumeComparison(summary)
        // El detalle de siempre: músculos, comparaciones, desequilibrios y RPE
        DetailsCard(summary)
        if (w.notes.isNotBlank()) Text(w.notes, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic)
        RoutineButton(summary, onSaveRoutine, onUpdateRoutine)
        TextButton(onClick = onShareText, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.share_as_text)) }
        // En un buen momento (hito o récord) se pide una idea; si no, solo una línea discreta
        com.bestrong.mobile.community.SummaryProposalPrompt(w.id, hasRecords)
    }
}

/** Anillos con el trofeo, «ENTRENO HECHO», «¡Entreno completado!» y «Torso A · jueves 24 dic · ♥ 131 de media». */
@Composable
private fun SummaryHeader(summary: FinishedSummary) {
    val w = summary.workout
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val date = remember(w.startedAtEpochMs, locale) {
        java.time.format.DateTimeFormatter.ofPattern("EEEE d MMM", locale)
            .format(java.time.Instant.ofEpochMilli(w.startedAtEpochMs).atZone(java.time.ZoneId.systemDefault()))
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TrophyRings(summary, Modifier.padding(bottom = 10.dp))
        Text(stringResource(R.string.enf_wo_finished).kickerCase(), style = KickerStyle, color = woKickerColor())
        Text(
            stringResource(WR.string.aur_wo_summary_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            listOfNotNull(w.name, date, w.avgHeartRate?.let { stringResource(R.string.enf_wo_avg_hr, it) }).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Trofeo en un círculo violeta rodeado de anillos: violeta (el entreno), verde (series hechas sobre las previstas) y
 * ámbar si hubo récords. Decorativo: las cifras de verdad van debajo.
 */
@Composable
private fun TrophyRings(summary: FinishedSummary, modifier: Modifier = Modifier) {
    val w = summary.workout
    val action = enfoque.action
    val done = enfoque.done
    val record = enfoque.record
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val planned = summary.planned?.totalSetCount?.takeIf { it > 0 } ?: w.totalSetCount.coerceAtLeast(1)
    val doneFraction = (w.completedSetCount.toFloat() / planned).coerceIn(0f, 1f)
    Box(modifier.size(TROPHY_SIZE).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val stroke = RING_WIDTH.toPx()
            fun ring(inset: Float, color: Color, sweep: Float) {
                val topLeft = androidx.compose.ui.geometry.Offset(inset + stroke / 2, inset + stroke / 2)
                val arcSize = androidx.compose.ui.geometry.Size(size.width - 2 * inset - stroke, size.height - 2 * inset - stroke)
                drawArc(track, 0f, 360f, false, topLeft, arcSize, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                drawArc(color, -90f, sweep, false, topLeft, arcSize, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
            val gap = RING_GAP.toPx()
            ring(0f, action, 360f)
            ring(stroke + gap, done, 360f * doneFraction)
            if (summary.records.isNotEmpty()) ring(2 * (stroke + gap), record, RECORD_SWEEP)
        }
        Box(Modifier.size(TROPHY_CORE).clip(CircleShape).background(action), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.EmojiEvents, null, Modifier.size(34.dp), tint = enfoque.onAction)
        }
    }
}

@Composable
private fun GoalsAndAchievements(summary: FinishedSummary) {
    // Píldoras centradas bajo la cabecera: el objetivo de la semana en verde y cada logro en ámbar
    summary.weeklyGoalReached?.let { goal ->
        WoPill(
            pluralStringResource(R.plurals.weekly_goal_reached, goal, goal),
            Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally),
            container = MaterialTheme.colorScheme.tertiaryContainer,
            content = enfoque.done,
            bold = true,
        )
    }
    summary.achievements.forEach { id ->
        com.bestrong.mobile.ui.components.achievementLabelRes(id)?.let { res ->
            WoPill(
                stringResource(R.string.achievement_unlocked, stringResource(res)),
                Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally)
                    .border(1.dp, enfoque.record.copy(alpha = RECORD_LINE), CircleShape),
                container = enfoque.record.copy(alpha = RECORD_TINT),
                content = enfoque.record,
                bold = true,
                icon = Icons.Default.EmojiEvents,
            )
        }
    }
}

/** Tarjeta lisa del resumen: superficie con borde fino. */
@Composable
private fun SummaryCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Bento: tesela lisa (con borde solo si lleva color, p. ej. los récords)
    val bento = com.bestrong.mobile.ui.theme.LocalAppearance.current.style.isSoft
    val aurora = com.bestrong.mobile.ui.theme.isAurora
    val shape = if (bento) MaterialTheme.shapes.extraLarge else RoundedCornerShape(16.dp)
    // Aurora: borde fino en todas; los récords, con su tinte ámbar de fondo
    val border = borderColor ?: MaterialTheme.colorScheme.outlineVariant.takeIf { !bento || aurora }
    Column(
        modifier.fillMaxWidth().clip(shape).background(container)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier).padding(if (bento) 18.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

/** Guardar el entreno libre como rutina, o actualizar la rutina con lo que se hizo. */
@Composable
private fun RoutineButton(summary: FinishedSummary, onSaveRoutine: () -> Unit, onUpdateRoutine: () -> Unit) {
    when {
        summary.workout.routineId == null -> FilledTonalButton(onClick = onSaveRoutine, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.save_as_routine), textAlign = TextAlign.Center)
        }
        summary.routineToUpdate != null -> FilledTonalButton(onClick = onUpdateRoutine, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.update_routine, summary.routineToUpdate.name), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Abajo, siempre a la vista: Compartir y Listo. */
@Composable
private fun SummaryActions(onShare: () -> Unit, onDone: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FilledTonalButton(
            onClick = onShare,
            modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface),
        ) {
            Icon(Icons.Default.Share, null)
            // Hasta dos líneas: «Compartir imagen» ya no se corta en móviles estrechos o con letra grande
            Text(stringResource(R.string.share_workout), Modifier.padding(start = 8.dp), maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
        }
        Button(
            onClick = onDone,
            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = enfoque.action, contentColor = enfoque.onAction),
        ) { Text(stringResource(R.string.action_done), fontWeight = FontWeight.Bold) }
    }
}

/** Doble progresión: qué carga usar la próxima vez (▲ sube, = mantiene, ▼ baja). */
@Composable
private fun NextTimeCard(summary: FinishedSummary, dumbbellTotal: Boolean) {
    if (summary.nextTime.isEmpty()) return
    val unit = LocalWeightUnit.current
    val w = summary.workout
    SummaryCard {
        Text(stringResource(R.string.summary_next_time), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        summary.nextTime.take(6).forEachIndexed { i, n ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
            val arrow = when {
                n.direction > 0 -> "▲"
                n.direction < 0 -> "▼"
                else -> "="
            }
            val ex = w.exercises.firstOrNull { it.exercise.id == n.exerciseId }?.exercise
            val f = if (dumbbellTotal && ex?.equipment == Equipment.DUMBBELL) 2 else 1
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(ExerciseLibrary.byId(n.exerciseId)?.displayName() ?: n.exerciseName, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "$arrow ${unit.format(n.weightKg * f, withUnit = true)} × ${n.reps}",
                    fontFamily = FigureFont,
                    fontWeight = FontWeight.Bold,
                    color = if (n.direction > 0) enfoque.done else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if (summary.nextTime.take(6).any { it.needsRpe }) {
            Text(stringResource(R.string.summary_next_needs_rpe), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Tiempo, volumen y series: tres cifras de un vistazo (el volumen con su cambio frente a la última vez). */
@Composable
private fun KpiRow(summary: FinishedSummary) {
    val w = summary.workout
    val unit = LocalWeightUnit.current
    val volumeDelta = summary.comparisons.sumOf { it.volumeDelta }
    val previousVolume = comparedVolume(summary) - volumeDelta
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Kpi(formatDuration(w.durationSeconds()), stringResource(R.string.enf_wo_time), null, null, Modifier.weight(1f))
        if (w.totalVolume > 0) {
            Kpi(
                unit.formatVolume(w.totalVolume),
                stringResource(R.string.stat_volume),
                previousVolume.takeIf { it > 0 }?.let { pct(volumeDelta / previousVolume) },
                volumeDelta >= 0,
                Modifier.weight(1f),
            )
        }
        Kpi("${w.completedSetCount}", stringResource(R.string.stat_sets), null, true, Modifier.weight(1f))
    }
}

private fun pct(fraction: Double): String = (if (fraction >= 0) "▲ " else "▼ ") + "%d %%".format(kotlin.math.abs(fraction * 100).toInt())

/** Volumen de hoy de los ejercicios que se pueden comparar con la vez anterior. */
private fun comparedVolume(summary: FinishedSummary): Double {
    val ids = summary.comparisons.map { it.exerciseId }.toSet()
    return summary.workout.exercises.filter { it.exercise.id in ids }.sumOf { we -> we.completedSets.sumOf { it.weightKg * it.reps } }
}

@Composable
private fun Kpi(value: String, label: String, sub: String?, up: Boolean?, modifier: Modifier) {
    // Bento: tesela lisa; los demás estilos, con borde fino
    val bento = com.bestrong.mobile.ui.theme.LocalAppearance.current.style.isSoft
    val aurora = com.bestrong.mobile.ui.theme.isAurora
    val shape = if (bento) MaterialTheme.shapes.large else RoundedCornerShape(12.dp)
    Column(
        modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (bento && !aurora) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape))
            .clearAndSetSemantics { contentDescription = listOfNotNull(label, value, sub).joinToString(", ") }
            .padding(if (bento) 14.dp else 10.dp),
    ) {
        if (aurora) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Text(label.kickerCase(), style = KickerStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // Aurora: la cifra grande (encoge si no cabe en tres columnas)
        androidx.compose.foundation.text.BasicText(
            value,
            style = (if (aurora) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium)
                .copy(fontFamily = FigureFont, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, fontFeatureSettings = "tnum"),
            maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                minFontSize = 12.sp,
                maxFontSize = (if (aurora) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium).fontSize,
            ),
            modifier = Modifier.padding(top = 6.dp),
        )
        sub?.let {
            Text(
                it,
                fontFamily = FigureFont,
                style = MaterialTheme.typography.labelSmall,
                color = when (up) {
                    true -> statusColors.good
                    false -> statusColors.bad
                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

/** Récords del día: tarjeta con tinte y borde ámbar, «★ 2 récords nuevos» y cada marca en su recuadro con su cifra. */
@Composable
private fun RecordsCard(summary: FinishedSummary) {
    val unit = LocalWeightUnit.current
    val record = enfoque.record
    val count = summary.records.size
    SummaryCard(
        borderColor = record.copy(alpha = RECORD_LINE),
        container = record.copy(alpha = RECORD_CARD_TINT).compositeOver(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Star, null, tint = record, modifier = Modifier.size(20.dp))
            Text(
                pluralStringResource(R.plurals.rd_summary_records, count, count),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = record,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        summary.records.forEach { pr ->
            // Con «suma de las dos mancuernas», el peso y el 1RM del par (como en las series y el historial)
            val f = if (pr.type == com.bestrong.core.stats.RecordType.HEAVIEST_WEIGHT || pr.type == com.bestrong.core.stats.RecordType.BEST_ONE_REP_MAX) com.bestrong.mobile.ui.components.pairFactor(pr.exerciseId) else 1
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(record.copy(alpha = RECORD_TINT)).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(pr.exerciseLabel(), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(pr.type.label(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(pr.type.formatValue(pr.value * f, unit), fontFamily = FigureFont, fontWeight = FontWeight.Bold, color = record, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Barras «Hoy» frente a «La última vez» con el volumen de los ejercicios repetidos. */
@Composable
private fun VolumeComparison(summary: FinishedSummary) {
    val today = comparedVolume(summary)
    val before = today - summary.comparisons.sumOf { it.volumeDelta }
    if (today <= 0 || before <= 0) return
    val unit = LocalWeightUnit.current
    val max = maxOf(today, before)
    SummaryCard {
        Text(stringResource(R.string.summary_vs_last), fontWeight = FontWeight.Bold)
        Bar(stringResource(R.string.day_today), unit.formatVolume(today), (today / max).toFloat(), androidx.compose.ui.graphics.SolidColor(enfoque.action))
        Bar(stringResource(R.string.rd_summary_last_time), unit.formatVolume(before), (before / max).toFloat(), androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest))
        // Y cada ejercicio, en el mismo apartado (antes salía otro «Frente a la última vez» más abajo)
        SummaryComparisons(summary, withTitle = false)
    }
}

@Composable
private fun Bar(label: String, value: String, fraction: Float, brush: Brush) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clearAndSetSemantics { contentDescription = "$label: $value" }) {
        Text(label, Modifier.width(96.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.weight(1f).height(10.dp)) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape).background(brush))
        }
        Text(value, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

/** Todo el detalle del resumen clásico. */
@Composable
private fun DetailsCard(summary: FinishedSummary) {
    val w = summary.workout
    val unit = LocalWeightUnit.current
    SummaryCard {
        // Las series ya van en las cifras de arriba: aquí solo cuántos ejercicios
        Text(pluralStringResource(R.plurals.exercise_count, w.exercises.size, w.exercises.size), fontWeight = FontWeight.Bold)
        w.avgHeartRate?.let { Text(stringResource(R.string.summary_hr, it, w.maxHeartRate?.toString() ?: "--"), style = MaterialTheme.typography.bodySmall) }
        remember(w) { com.bestrong.core.stats.RestStats.summary(w) }?.let { r ->
            Text(
                stringResource(R.string.rest_real_avg, formatDuration(r.realSeconds.toLong()), formatDuration(r.plannedSeconds.toLong())),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        com.bestrong.mobile.ui.components.WorkoutMuscleChips(w)
        // Si no hubo barras de volumen (ejercicios sin peso), las comparaciones van aquí
        if (comparedVolume(summary) <= 0 || comparedVolume(summary) - summary.comparisons.sumOf { it.volumeDelta } <= 0) SummaryComparisons(summary)
        RpeVsTargetLines(w)
        summary.imbalances.forEach { (id, ratio) ->
            Text(
                stringResource(R.string.summary_imbalance, ExerciseLibrary.byId(id)?.displayName() ?: id, (ratio * 100).toInt()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** Medidas de los anillos del trofeo. */
private val TROPHY_SIZE = 150.dp
private val TROPHY_CORE = 72.dp
private val RING_WIDTH = 7.dp
private val RING_GAP = 5.dp
private const val RECORD_SWEEP = 200f

/** Tintes ámbar de los récords y logros: fondo de la tarjeta, de cada recuadro y del borde. */
private const val RECORD_CARD_TINT = 0.08f
private const val RECORD_TINT = 0.16f
private const val RECORD_LINE = 0.45f
