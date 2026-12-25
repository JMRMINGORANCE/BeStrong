package com.bestrong.mobile.ui.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bestrong.core.model.Routine
import com.bestrong.core.model.RoutineExercise
import com.bestrong.core.model.SetType
import com.bestrong.core.model.TrackingType
import com.bestrong.core.training.RoutineTime
import com.bestrong.core.util.formatDuration
import com.bestrong.core.util.formatRpe
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.isAurora

/*
 * Piezas del editor de rutinas con el rediseño Aurora: cabecera con Volver cuadrado, barra de abajo con
 * «Añadir ejercicios» y «Guardar», tarjetas con borde fino, número del ejercicio en su recuadro, descanso como chip y
 * la tabla de series con campos compactos.
 */

/** Cabecera: Volver cuadrado, «Editar rutina» en el centro y «más» (borrar) a la derecha. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RoutineEditorTopBar(title: String, onBack: () -> Unit, menuItems: (@Composable ColumnScope.(close: () -> Unit) -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(TopAppBarDefaults.windowInsets).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RtSquareButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_cancel), onBack)
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (menuItems != null) {
            Box {
                var open by remember { mutableStateOf(false) }
                RtSquareButton(Icons.Default.MoreHoriz, stringResource(R.string.more_options)) { open = true }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) { menuItems { open = false } }
            }
        } else {
            Spacer(Modifier.size(48.dp))
        }
    }
}

/** Abajo, siempre a mano: «+ Añadir ejercicios» (si no se ve ya la biblioteca) y «Guardar» en violeta. */
@Composable
internal fun RoutineEditorBottomBar(showAdd: Boolean, onAdd: () -> Unit, onSave: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val shape = RoundedCornerShape(20.dp)
        if (showAdd) {
            Button(
                onClick = onAdd,
                shape = shape,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.weight(1f).heightIn(min = 56.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
            ) {
                Icon(Icons.Default.Add, null)
                Text(stringResource(R.string.add_exercises), Modifier.padding(start = 6.dp), fontWeight = FontWeight.SemiBold, maxLines = 2, textAlign = TextAlign.Center)
            }
        }
        Button(onClick = onSave, shape = shape, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
            Text(stringResource(R.string.action_save), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** «5 ejercicios · ≈ 55 min»: cambia al momento al añadir o quitar. */
@Composable
internal fun RoutineMetaLine(routine: Routine, modifier: Modifier = Modifier) {
    if (routine.exercises.isEmpty()) return
    val minutes = remember(routine) { RoutineTime.estimateMinutes(routine) }
    Text(
        pluralStringResource(R.plurals.exercise_count, routine.exercises.size, routine.exercises.size) + " · " + stringResource(R.string.routine_estimated, minutes),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** Tarjeta del editor: esquinas grandes, superficie y borde fino (violeta si se marca). */
@Composable
internal fun RtCard(modifier: Modifier = Modifier, highlighted: Boolean = false, padding: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    val aurora = isAurora
    val shape = MaterialTheme.shapes.large
    val border = when {
        highlighted -> MaterialTheme.colorScheme.primary.copy(alpha = HIGHLIGHT_BORDER)
        aurora -> MaterialTheme.colorScheme.outlineVariant
        else -> null
    }
    Column(
        modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/** Número del ejercicio en la rutina, en su recuadro violeta. */
@Composable
internal fun ExerciseNumberTile(number: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text("$number", fontFamily = FigureFont, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

/** «4 × 6–8 · RPE 8»: las series normales, su rango de reps y el RPE objetivo. */
@Composable
internal fun routineExerciseSummary(re: RoutineExercise): String {
    val working = re.sets.filter { it.type != SetType.WARMUP }
    if (working.isEmpty()) return ""
    val reps = working.map { it.reps }.filter { it > 0 }
    val repsText = when {
        re.exercise.tracking != TrackingType.WEIGHT_REPS && re.exercise.tracking != TrackingType.REPS_ONLY -> null
        reps.isEmpty() -> null
        reps.min() == reps.max() -> "${reps.min()}"
        else -> "${reps.min()}–${reps.max()}"
    }
    return listOfNotNull(
        repsText?.let { "${working.size} × $it" } ?: stringResource(R.string.n_sets, "${working.size}"),
        re.targetRpe?.let { "RPE " + formatRpe(it) },
    ).joinToString(" · ")
}

/** Chip del descanso («⏱ 2:30»): tocarlo lo cambia. */
@Composable
internal fun RestChip(seconds: Int, onClick: () -> Unit) {
    val description = stringResource(R.string.rest_value, formatDuration(seconds.toLong()))
    Row(
        Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(onClickLabel = stringResource(R.string.rest), role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Default.Timer, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatDuration(seconds.toLong()), fontFamily = FigureFont, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Cabecera de la tabla de series: SERIE · KG · REPS (o minutos / segundos según el ejercicio). */
@Composable
internal fun RoutineSetHeader(re: RoutineExercise, removeSlot: Dp) {
    val unit = LocalWeightUnit.current
    val columns = when (re.exercise.tracking) {
        TrackingType.CARDIO -> listOf(stringResource(R.string.set_minutes))
        TrackingType.DURATION -> listOf(stringResource(R.string.seconds_short))
        TrackingType.DISTANCE -> listOf(unit.label)
        else -> listOf(unit.label, stringResource(R.string.reps_short))
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HeaderLabel(stringResource(R.string.set_col_set), Modifier.size(width = SET_LABEL_WIDTH, height = 20.dp))
        columns.forEach { HeaderLabel(it.uppercase(), Modifier.weight(1f)) }
        Spacer(Modifier.size(removeSlot))
    }
}

@Composable
private fun RowScope.HeaderLabel(text: String, modifier: Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * Campo numérico compacto de la tabla de series (Aurora): el número centrado en su recuadro; la etiqueta, para TalkBack.
 * Mantiene su propio texto («82,» no se convierte en «82» mientras se escribe).
 */
@Composable
internal fun CompactNumberField(label: String, value: String, modifier: Modifier, decimal: Boolean = false, onChange: (String) -> Unit) {
    var text by remember { mutableStateOf(value.takeUnless { it == "0" }.orEmpty()) }
    BasicTextField(
        value = text,
        onValueChange = { new ->
            val f = new.filter { it.isDigit() || (decimal && (it == '.' || it == ',')) }.take(6)
            text = if (f.count { it == '.' || it == ',' } > 1) text else f
            onChange(text)
        },
        singleLine = true,
        textStyle = TextStyle(
            textAlign = TextAlign.Center,
            fontFamily = FigureFont,
            fontWeight = FontWeight.Bold,
            fontSize = MaterialTheme.typography.titleMedium.fontSize,
            color = MaterialTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .semantics { contentDescription = label },
        decorationBox = { inner ->
            Box(Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                if (text.isEmpty()) {
                    Text(
                        "0",
                        style = TextStyle(fontFamily = FigureFont, fontSize = MaterialTheme.typography.titleMedium.fontSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                inner()
            }
        },
    )
}

/** «+ Añadir serie»: recuadro discontinuo a todo el ancho. */
@Composable
internal fun AddSetDashed(onClick: () -> Unit) {
    val outline = MaterialTheme.colorScheme.outline
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
            .drawBehind {
                val px = 1.dp.toPx()
                drawRoundRect(
                    outline,
                    topLeft = Offset(px / 2, px / 2),
                    size = Size(size.width - px, size.height - px),
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
                )
            }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.add_set),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (isAurora) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun RtSquareButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(48.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(22.dp)) }
}

/** Ancho de la columna «SERIE» de la tabla. */
internal val SET_LABEL_WIDTH = 48.dp

/** Opacidad del borde violeta de una tarjeta marcada. */
private const val HIGHLIGHT_BORDER = 0.6f
