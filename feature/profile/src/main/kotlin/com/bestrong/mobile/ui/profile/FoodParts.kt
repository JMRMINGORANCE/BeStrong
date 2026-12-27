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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.core.nutrition.FoodEntry
import com.bestrong.core.nutrition.Meal
import com.bestrong.core.nutrition.NutritionMath
import com.bestrong.core.nutrition.NutritionTarget
import com.bestrong.core.nutrition.Recommendation
import com.bestrong.core.nutrition.Totals
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.enfoque
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

/*
 * Pestaña Comida (rediseño Aurora): el día en una píldora con flechas, el anillo de kcal con lo que queda y las barras de
 * macros, y las cuatro comidas en una línea de tiempo.
 */

/** Color de la comida en Bento (ámbar); en Aurora, el anillo va en el violeta de acción. */
private val FOOD_COLOR = com.bestrong.designsystem.BeStrongPalette.Amber

private val RING_SIZE = 120.dp

/** ‹ Hoy · jueves, 24 dic › en una píldora: el día que se ve, con flechas (no se pasa de hoy). */
@Composable
internal fun DayHeader(day: Long, onPrev: () -> Unit, onNext: () -> Unit, onToday: () -> Unit) {
    val today = LocalDate.now().toEpochDay()
    val date = LocalDate.ofEpochDay(day)
    val label = when (day) {
        today -> stringResource(R.string.propuesta11_today)
        today - 1 -> stringResource(R.string.propuesta11_yesterday)
        else -> null
    }
    val full = date.format(DateTimeFormatter.ofPattern("EEEE, d MMM"))
    Row(Modifier.fillMaxWidth().card(MaterialTheme.shapes.medium).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.propuesta11_prev_day)) }
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).clip(MaterialTheme.shapes.small).clickable(enabled = day != today, onClick = onToday),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label ?: date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            if (label != null) {
                Text(
                    "  $full",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onNext, enabled = day < today) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.propuesta11_next_day)) }
    }
}

/**
 * Lo comido el día frente al objetivo: el anillo con lo comido de lo que toca, a su lado lo que queda (o lo que sobra)
 * en grande con «Comido» y «Objetivo», y debajo una barra por macro.
 */
@Composable
internal fun TotalsCard(totals: Totals, target: NutritionTarget?, recommendation: Recommendation, custom: Boolean, onEditTarget: () -> Unit) {
    AuroraCard(spacing = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            KcalRing(totals.kcal, target?.kcal)
            KcalSummary(totals.kcal.roundToInt(), target?.kcal, Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (custom) R.string.propuesta11_target_custom else R.string.propuesta11_target_recommended),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onEditTarget) { Icon(Icons.Default.Edit, stringResource(R.string.propuesta11_target_edit), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        val colors = macroColors()
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MacroBar(stringResource(R.string.propuesta11_protein), totals.proteinG, target?.proteinG, colors[0])
            MacroBar(stringResource(R.string.propuesta11_carbs), totals.carbsG, target?.carbsG, colors[1])
            MacroBar(stringResource(R.string.propuesta11_fat), totals.fatG, target?.fatG, colors[2])
        }
        if (!custom) RecommendationNote(recommendation)
    }
}

/** Proteína, hidratos y grasa: en Aurora, violeta claro, violeta y gris; en los demás estilos, el color de la comida. */
@Composable
private fun macroColors(): List<Color> {
    val s = MaterialTheme.colorScheme
    return if (com.bestrong.mobile.ui.theme.isAurora) listOf(s.onPrimaryContainer, s.primary, s.onSurfaceVariant) else List(3) { FOOD_COLOR }
}

/** «QUEDAN 660 kcal» (o «DE MÁS») y debajo lo comido y el objetivo; sin objetivo, solo lo comido. */
@Composable
private fun KcalSummary(eaten: Int, target: Int?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val left = target?.let { it - eaten }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Kicker(
                when {
                    left == null -> stringResource(R.string.aur_profile_eaten)
                    left >= 0 -> stringResource(R.string.food_left_label)
                    else -> stringResource(R.string.food_over_label)
                },
                accent = true,
            )
            BigFigure("%,d".format(kotlin.math.abs(left ?: eaten)), "kcal", size = 34.sp)
        }
        if (target != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SmallFigure(stringResource(R.string.aur_profile_eaten), "%,d".format(eaten))
                SmallFigure(stringResource(R.string.aur_profile_target), "%,d".format(target))
            }
        }
    }
}

@Composable
private fun SmallFigure(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = FigureFont, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Anillo de las kcal del día: lo comido en el centro «de 2.300 kcal»; sin objetivo, lo comido y «kcal». */
@Composable
private fun KcalRing(eaten: Double, target: Int?) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val fill = if (com.bestrong.mobile.ui.theme.isAurora) enfoque.action else FOOD_COLOR
    val left = target?.let { it - eaten.roundToInt() }
    val spokenLabel = when {
        left == null -> "kcal"
        left >= 0 -> stringResource(R.string.food_left_label)
        else -> stringResource(R.string.food_over_label)
    }
    val spoken = "${kotlin.math.abs(left ?: eaten.roundToInt())} kcal $spokenLabel"
    Box(Modifier.size(RING_SIZE).semantics { contentDescription = spoken }, contentAlignment = Alignment.Center) {
        val progress = target?.takeIf { it > 0 }?.let { (eaten / it).toFloat().coerceIn(0f, 1f) } ?: 0f
        Canvas(Modifier.matchParentSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2
            val arc = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            val cap = Stroke(stroke, cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, false, topLeft, arc, style = cap)
            if (progress > 0f) drawArc(fill, -90f, 360f * progress, false, topLeft, arc, style = cap)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("%,d".format(eaten.roundToInt()), fontFamily = FigureFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, maxLines = 1)
            Text(
                target?.let { stringResource(R.string.aur_profile_of_kcal, "%,d".format(it)) } ?: "kcal",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** Un macro: punto de color, nombre, «112 / 160 g» y su barra (sin objetivo, solo los gramos). */
@Composable
private fun MacroBar(label: String, grams: Double, target: Int?, color: Color) {
    val amount = if (target != null) stringResource(R.string.propuesta11_grams_of, grams.roundToInt(), target) else stringResource(R.string.propuesta11_grams, grams.roundToInt())
    Column(Modifier.clearAndSetSemantics { contentDescription = "$label: $amount" }, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(3.dp)).background(color))
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(amount, style = MaterialTheme.typography.bodySmall, fontFamily = FigureFont, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        if (target != null && target > 0) {
            val fraction = (grams / target).toFloat().coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).height(8.dp).clip(CircleShape).background(color))
            }
        }
    }
}

/** Por qué no hay objetivo recomendado, o el aviso de que es orientativo. */
@Composable
private fun RecommendationNote(recommendation: Recommendation) {
    val text = when (recommendation) {
        Recommendation.NeedsWeight -> stringResource(R.string.propuesta11_needs_weight)
        Recommendation.AskProfessional -> stringResource(R.string.propuesta11_ask_professional)
        is Recommendation.Target -> stringResource(
            if (recommendation.olderAdult) R.string.propuesta11_disclaimer_older else R.string.propuesta11_disclaimer,
            recommendation.maintenanceKcal,
        )
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * Desayuno, comida, merienda y cena en una línea de tiempo: un punto verde en las que ya tienen algo apuntado y uno
 * discontinuo en las que no; [left] (kcal que quedan) se enseña en la primera vacía.
 */
@Composable
internal fun MealTimeline(entries: List<FoodEntry>, left: Int?, onAdd: (Meal) -> Unit, onDelete: (FoodEntry) -> Unit) {
    val firstEmpty = Meal.entries.firstOrNull { m -> entries.none { it.meal == m } }
    Column {
        Meal.entries.forEachIndexed { i, meal ->
            val list = entries.filter { it.meal == meal }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TimelineRail(done = list.isNotEmpty(), first = i == 0, last = i == Meal.entries.lastIndex)
                Box(Modifier.weight(1f).padding(bottom = if (i == Meal.entries.lastIndex) 0.dp else 10.dp)) {
                    if (list.isEmpty()) {
                        EmptyMeal(meal, left?.takeIf { meal == firstEmpty && it > 0 }) { onAdd(meal) }
                    } else {
                        MealCard(meal, list, onAdd = { onAdd(meal) }, onDelete = onDelete)
                    }
                }
            }
        }
    }
}

private val DOT = 24.dp
private val DOT_TOP = 22.dp

/** La columna de la línea de tiempo: la línea fina y el punto de la comida (verde con ✓ si tiene algo). */
@Composable
private fun TimelineRail(done: Boolean, first: Boolean, last: Boolean) {
    val line = MaterialTheme.colorScheme.surfaceContainerHighest
    val outline = MaterialTheme.colorScheme.outline
    Box(
        Modifier.width(DOT).fillMaxHeight().drawBehind {
            // La línea va de punto a punto, sin pasar por dentro de ellos
            val x = size.width / 2
            val dotTop = DOT_TOP.toPx()
            val dotBottom = (DOT_TOP + DOT).toPx()
            val w = 2.dp.toPx()
            if (!first) drawLine(line, Offset(x, 0f), Offset(x, dotTop), strokeWidth = w)
            if (!last) drawLine(line, Offset(x, dotBottom), Offset(x, size.height), strokeWidth = w)
        },
    ) {
        val dot = Modifier.padding(top = DOT_TOP).size(DOT).clip(CircleShape)
        if (done) {
            Box(dot.background(MaterialTheme.colorScheme.tertiaryContainer).border(1.dp, enfoque.done, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Check, null, Modifier.size(14.dp), tint = enfoque.done)
            }
        } else {
            Box(dot.background(MaterialTheme.colorScheme.surface).dashedBorder(outline, DOT / 2, 2.dp))
        }
    }
}

/** Borde discontinuo con esquinas [radius] (comidas sin apuntar). */
private fun Modifier.dashedBorder(color: Color, radius: Dp, width: Dp = 1.dp): Modifier = drawBehind {
    val stroke = width.toPx()
    drawRoundRect(
        color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
    )
}

/** Una comida con algo apuntado: nombre, su total, el botón de añadir y cada alimento con su botón de quitar. */
@Composable
private fun MealCard(meal: Meal, entries: List<FoodEntry>, onAdd: () -> Unit, onDelete: (FoodEntry) -> Unit) {
    val label = stringResource(MEAL_LABELS.getValue(meal))
    Column(Modifier.fillMaxWidth().card(MaterialTheme.shapes.large).padding(start = 16.dp, top = 10.dp, end = 10.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                MealTitle(label, NutritionMath.mealTime(entries))
                Text(
                    stringResource(R.string.propuesta11_kcal, NutritionMath.totals(entries).kcal.roundToInt()),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FigureFont,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            com.bestrong.mobile.ui.components.SquareIconButton(Icons.Default.Add, stringResource(R.string.propuesta11_add_to, label), onAdd)
        }
        entries.forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.propuesta11_entry_detail, e.grams.roundToInt(), e.kcal.roundToInt(), e.proteinG.roundToInt()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { onDelete(e) }) { Icon(Icons.Default.Close, stringResource(R.string.propuesta11_remove, e.name), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

/** Nombre de la comida y, al lado, la hora del primero de sus alimentos con hora («Comida · 14:05»). */
@Composable
private fun MealTitle(label: String, time: Long?) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        if (time != null) {
            Text(
                remember(time) { android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(time)) },
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FigureFont,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Comida sin apuntar: tarjeta discontinua con «Quedan 660 kcal» (si toca) y el botón «Añadir». */
@Composable
private fun EmptyMeal(meal: Meal, left: Int?, onAdd: () -> Unit) {
    val label = stringResource(MEAL_LABELS.getValue(meal))
    val addLabel = stringResource(R.string.propuesta11_add_to, label)
    Row(
        Modifier.fillMaxWidth().dashedBorder(MaterialTheme.colorScheme.outline, 24.dp).padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.semantics { heading() })
            left?.let { Text(stringResource(R.string.aur_profile_kcal_left, "%,d".format(it)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        androidx.compose.material3.FilledTonalButton(
            onClick = onAdd,
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = addLabel },
            shape = MaterialTheme.shapes.small,
            colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        ) {
            Icon(Icons.Default.Add, null, Modifier.size(18.dp))
            Text(stringResource(R.string.aur_profile_add), Modifier.padding(start = 6.dp), fontWeight = FontWeight.SemiBold)
        }
    }
}
