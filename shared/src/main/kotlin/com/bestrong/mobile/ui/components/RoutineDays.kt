package com.bestrong.mobile.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bestrong.mobile.shared.R

/* Días de la semana de una rutina (ISO: 1 = lunes … 7 = domingo). */

private val DAY_INITIALS = intArrayOf(
    R.string.aur_day_initial_1, R.string.aur_day_initial_2, R.string.aur_day_initial_3, R.string.aur_day_initial_4,
    R.string.aur_day_initial_5, R.string.aur_day_initial_6, R.string.aur_day_initial_7,
)
private val DAY_NAMES = intArrayOf(
    R.string.aur_day_name_1, R.string.aur_day_name_2, R.string.aur_day_name_3, R.string.aur_day_name_4,
    R.string.aur_day_name_5, R.string.aur_day_name_6, R.string.aur_day_name_7,
)

/** Inicial del día ISO [day] («L», «M», «X»…). */
@StringRes
fun dayInitialRes(day: Int): Int = DAY_INITIALS[(day - 1).coerceIn(0, 6)]

/** Nombre completo del día ISO [day] («Lunes»…). */
@StringRes
fun dayNameRes(day: Int): Int = DAY_NAMES[(day - 1).coerceIn(0, 6)]

/** Los días de la rutina en corto para su línea de datos («L · X · V»); null si no tiene. */
@Composable
@ReadOnlyComposable
fun routineDaysLabel(days: List<Int>): String? {
    val sorted = days.filter { it in 1..7 }.distinct().sorted()
    if (sorted.isEmpty()) return null
    val initials = sorted.map { stringResource(dayInitialRes(it)) }
    return initials.joinToString(" · ")
}

/** Fila de los siete días: los asignados en violeta macizo y los demás solo con el borde. */
@Composable
fun RoutineDaysRow(days: List<Int>, onToggle: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        (1..7).forEach { day -> DayToggle(day, day in days) { onToggle(day) } }
    }
}

/** Un día redondo, de 44 dp para que se acierte con el dedo; TalkBack lee «Lunes, asignado». */
@Composable
private fun DayToggle(day: Int, selected: Boolean, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val name = stringResource(dayNameRes(day))
    val spoken = stringResource(if (selected) R.string.aur_day_assigned else R.string.aur_day_unassigned, name)
    Box(
        // Lo que lee TalkBack, con su acción (el «L» suelto y el estado genérico sobran)
        Modifier.clearAndSetSemantics {
            contentDescription = spoken
            role = Role.Button
            this.selected = selected
            onClick { onToggle(); true }
        }
            .size(44.dp).clip(CircleShape)
            .then(if (selected) Modifier.background(scheme.primary) else Modifier.border(1.dp, scheme.outline, CircleShape))
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(dayInitialRes(day)),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
        )
    }
}
