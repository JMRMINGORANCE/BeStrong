package com.bestrong.mobile.ui.workout

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.Workout
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.core.training.PlateCalculator
import com.bestrong.core.util.formatDuration
import com.bestrong.core.util.formatWeight
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.RestState
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.rememberSecondsLeft
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.kickerCase

/**
 * Descanso del modo gimnasio (rediseño Aurora): «DESCANSO», un anillo grande con la cuenta atrás, −15 s, +15 s y
 * Saltar; abajo, la tarjeta «Siguiente» con la serie que viene y, con barra, los discos por lado.
 */
@Composable
internal fun GymRestView(w: Workout, rest: RestState, vm: ActiveWorkoutViewModel, inputs: GymInputs, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        // Lo de abajo, abajo del todo si cabe; con letra grande o pantalla baja, todo se desplaza
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            LastDonePill(w, inputs.dumbbellTotal)
            Text(stringResource(R.string.enf_wo_rest).kickerCase(), style = KickerStyle, color = woKickerColor())
            RestRing(rest)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                RestButton("−15 s", stringResource(R.string.enf_wo_rest_less), Modifier.weight(1f)) { vm.adjustRest(-REST_STEP) }
                RestButton("+15 s", stringResource(R.string.enf_wo_rest_more), Modifier.weight(1f)) { vm.adjustRest(REST_STEP) }
                RestButton(stringResource(R.string.enf_wo_skip), null, Modifier.weight(1f), primary = true) { vm.skipRest() }
            }
            Spacer(Modifier.weight(1f))
            NextSetCard(w, inputs)
            Text(
                stringResource(R.string.enf_wo_auto_next),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
        }
    }
}

/** «✓ Serie 5 hecha · 82,5 × 5» de la última serie marcada, con su ejercicio. */
@Composable
private fun LastDonePill(w: Workout, dumbbellTotal: Boolean) {
    val unit = LocalWeightUnit.current
    val last = w.exercises.flatMap { we -> we.sets.mapIndexed { i, s -> Triple(we, i, s) } }
        .filter { it.third.completed }
        .maxByOrNull { it.third.completedAtEpochMs ?: 0L } ?: return
    val (we, index, set) = last
    val factor = if (dumbbellTotal && we.exercise.equipment == Equipment.DUMBBELL) 2 else 1
    Row(
        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Check, null, tint = enfoque.done, modifier = Modifier.size(16.dp))
        Text(
            we.exercise.displayName() + " · " + stringResource(R.string.enf_wo_set_done, index + 1, describeSet(set, we.exercise, unit, factor)),
            fontFamily = FigureFont,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = enfoque.done,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

/** El anillo grande que se vacía con la cuenta atrás (violeta; los últimos 10 s, en verde: ya casi). */
@Composable
private fun RestRing(rest: RestState) {
    val left = rememberSecondsLeft(rest.endsAtEpochMs)
    val total = rest.totalSeconds.coerceAtLeast(1)
    val fraction = (left.toFloat() / total).coerceIn(0f, 1f)
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val arc = if (left <= WARN_SECONDS) enfoque.done else enfoque.action
    val leftText = formatDuration(left)
    Box(
        Modifier.size(RING_SIZE).semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            val stroke = RING_STROKE.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(arc, -90f, 360f * fraction, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Encoge para caber dentro del anillo también con letra grande
            BasicText(
                leftText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 72.sp),
                modifier = Modifier.width(RING_SIZE * RING_TEXT_FRACTION),
            )
            Text(
                stringResource(R.string.enf_wo_rest_of, formatDuration(rest.totalSeconds.toLong())),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** −15 s, +15 s (tonales) y Saltar (claro, el que más se usa). */
@Composable
private fun RestButton(text: String, description: String?, modifier: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit) {
    val bg = if (primary) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (primary) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.onSurface
    Box(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        // «Überspringen» y otras palabras largas encogen la letra antes de cortarse
        val style = MaterialTheme.typography.titleMedium
        androidx.compose.foundation.text.BasicText(
            text,
            style = style.copy(color = fg, fontFamily = FigureFont, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = style.fontSize),
        )
    }
}

/** «SIGUIENTE · Press banca · serie 4», la carga × reps y, con barra, los discos por lado dibujados. */
@Composable
private fun NextSetCard(w: Workout, inputs: GymInputs) {
    val unit = LocalWeightUnit.current
    val (i, set) = WorkoutEditor.upcomingSet(w) ?: return
    val we = w.exercises[i]
    val factor = if (inputs.dumbbellTotal && we.exercise.equipment == Equipment.DUMBBELL) 2 else 1
    WoCard(padding = 18.dp, spacing = 6.dp) {
        Text(stringResource(R.string.rd_focus_next).kickerCase(), style = KickerStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(we.exercise.displayName(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            stringResource(R.string.enf_wo_next_line, describeSet(set, we.exercise, unit, factor), we.sets.indexOf(set) + 1, we.sets.size),
            fontFamily = FigureFont,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val barbell = we.exercise.equipment == Equipment.BARBELL || we.exercise.equipment == Equipment.SMITH
        if (barbell && we.exercise.tracking == TrackingType.WEIGHT_REPS && set.weightKg > 0) {
            val bar = inputs.barKgFor(we.exercise.id)?.let { unit.fromKg(it) } ?: PlateCalculator.defaultBar(unit)
            val load = PlateCalculator.calculate(unit.fromKg(set.weightKg), unit, bar)
            val text = if (load.perSide.isEmpty()) stringResource(R.string.rd_plates_empty) else load.perSide.joinToString(" + ") { formatWeight(it) }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.rd_plates_title), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                BarbellDrawing(load.perSide, Modifier.padding(horizontal = 12.dp).width(96.dp).height(44.dp).clearAndSetSemantics { })
                Text(text, fontFamily = FigureFont, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** El modo gimnasio ocupa la pantalla cuando no hay más hueco que una columna. */
@Composable
internal fun GymRestOrSet(
    w: Workout,
    rest: RestState?,
    vm: ActiveWorkoutViewModel,
    inputs: GymInputs,
    onFinish: () -> Unit,
    onShowList: () -> Unit,
) {
    val ownRest = rest?.takeIf { it.workoutId == null || it.workoutId == w.id }
    if (ownRest != null) {
        GymRestView(w, ownRest, vm, inputs, Modifier.fillMaxSize())
    } else {
        FocusSetView(w, vm, inputs, onFinish, onShowList, Modifier.fillMaxSize())
    }
}

private const val REST_STEP = 15
private const val WARN_SECONDS = 10
private val RING_SIZE = 260.dp
private val RING_STROKE = 14.dp
private const val RING_TEXT_FRACTION = 0.7f
