package com.bestrong.mobile.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bestrong.mobile.shared.R
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Calendario mensual con los días entrenados marcados; tocar uno filtra el historial por ese día y tocar un día
 * pasado sin entreno ([onEmptyDay]) deja apuntar el que se hizo sin registrar.
 */
@Composable
fun CalendarMonth(
    trainingDays: Set<LocalDate>,
    modifier: Modifier = Modifier,
    selected: LocalDate? = null,
    onEmptyDay: ((LocalDate) -> Unit)? = null,
    onSelect: (LocalDate?) -> Unit = {},
    /** Días con algún récord: en ámbar (el resto de días entrenados, en el color de acción). */
    recordDays: Set<LocalDate> = emptySet(),
) {
    var monthOffset by rememberSaveable { mutableStateOf(0L) }
    val month = YearMonth.now().plusMonths(monthOffset)
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val today = LocalDate.now()
    val count = trainingDays.count { YearMonth.from(it) == month }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CalendarHeader(month, count, recordDays.count { YearMonth.from(it) == month }, monthOffset < 0, { monthOffset-- }, { monthOffset++ })
        Row(Modifier.fillMaxWidth()) {
            java.time.DayOfWeek.entries.map { it.getDisplayName(TextStyle.NARROW_STANDALONE, locale) }.forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val firstDow = month.atDay(1).dayOfWeek.value - 1 // lunes = 0
        val cells = firstDow + month.lengthOfMonth()
        val rows = (cells + 6) / 7
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val day = r * 7 + c - firstDow + 1
                    if (day in 1..month.lengthOfMonth()) {
                        val date = month.atDay(day)
                        val trained = date in trainingDays
                        val onClick: (() -> Unit)? = when {
                            trained -> ({ onSelect(if (date == selected) null else date) })
                            onEmptyDay != null && !date.isAfter(today) -> ({ onEmptyDay(date) })
                            else -> null
                        }
                        DayCell(date, DayMark.of(date, trainingDays, recordDays), DayState(date == selected, date == today, date.isAfter(today)), locale, Modifier.weight(1f), onClick)
                    } else {
                        Box(Modifier.weight(1f).aspectRatio(1f))
                    }
                }
            }
        }
    }
}

/**
 * «Diciembre · 11 entrenos · ★ 2 récords» y las flechas de mes. TalkBack lee el título de siempre
 * («Diciembre 2026 · 11 entrenos»).
 */
@Composable
private fun CalendarHeader(month: YearMonth, count: Int, records: Int, canGoNext: Boolean, onPrevious: () -> Unit, onNext: () -> Unit) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.uppercase() }
    val spoken = pluralStringResource(R.plurals.calendar_title, count, name, month.year, count)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken }) {
            Text(
                if (month.year == YearMonth.now().year) name else "$name ${month.year}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row {
                Text(pluralStringResource(R.plurals.n_workouts_count, count, count), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (records > 0) {
                    Text(" · ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(pluralStringResource(R.plurals.n_records, records, records), style = MaterialTheme.typography.bodySmall, color = com.bestrong.mobile.ui.theme.enfoque.record)
                }
            }
        }
        IconButton(onClick = onPrevious) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.month_previous)) }
        IconButton(onClick = onNext, enabled = canGoNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.month_next)) }
    }
}

/** Si el día es el elegido para filtrar, hoy o aún no ha llegado. */
private data class DayState(val selected: Boolean, val today: Boolean, val future: Boolean)

/** Cómo se marca un día: sin entreno, entrenado (color de acción) o con récord (ámbar). */
private enum class DayMark {
    NONE,
    DONE,
    RECORD,
    ;

    companion object {
        fun of(date: LocalDate, trained: Set<LocalDate>, records: Set<LocalDate>) = when (date) {
            in records -> RECORD
            in trained -> DONE
            else -> NONE
        }
    }
}

/**
 * Un día del mes: una casilla redondeada (violeta entrenado, ámbar con récord, gris sin entreno y solo el borde
 * los que aún no han llegado). Toda la celda es la zona táctil y TalkBack dice la fecha y si se entrenó;
 * [onClick] null = día sin acción (futuro o sin poder apuntar).
 */
@Composable
private fun DayCell(date: LocalDate, mark: DayMark, state: DayState, locale: Locale, modifier: Modifier, onClick: (() -> Unit)?) {
    val trained = mark != DayMark.NONE
    val (fill, ink) = dayColors(mark, state)
    // El elegido para filtrar y hoy, con borde del color de acción; los días por llegar, con un borde fino
    val ring = when {
        state.selected -> com.bestrong.mobile.ui.theme.enfoque.action to 2.dp
        state.today -> (if (trained) MaterialTheme.colorScheme.onSurface else com.bestrong.mobile.ui.theme.enfoque.action) to 2.dp
        state.future -> MaterialTheme.colorScheme.outlineVariant to 1.dp
        else -> null
    }
    val longDate = date.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG).withLocale(locale))
    val description = if (trained) stringResource(R.string.calendar_day_trained, longDate) else longDate
    val label = stringResource(if (trained) R.string.calendar_day_filter else R.string.log_past_title)
    Box(
        modifier.aspectRatio(1f)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = label, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                selected = state.selected
            }
            .padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        val shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
        Box(
            Modifier.fillMaxSize().clip(shape)
                .background(fill)
                .then(ring?.let { (color, width) -> Modifier.border(width, color, shape) } ?: Modifier)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${date.dayOfMonth}",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = com.bestrong.mobile.ui.theme.FigureFont,
                fontWeight = if (state.today || trained) FontWeight.Bold else FontWeight.Normal,
                color = ink,
            )
        }
    }
}

/** Fondo y letra de un día: ámbar con récord, color de acción entrenado, hueco los que no han llegado y gris el resto. */
@Composable
private fun dayColors(mark: DayMark, state: DayState): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    val colors = com.bestrong.mobile.ui.theme.enfoque
    val scheme = MaterialTheme.colorScheme
    return when {
        mark == DayMark.RECORD -> colors.record to colors.onRecord
        mark == DayMark.DONE -> colors.action to colors.onAction
        state.today || state.future -> androidx.compose.ui.graphics.Color.Transparent to scheme.onSurfaceVariant
        else -> scheme.surfaceContainerHighest to scheme.onSurfaceVariant
    }
}
