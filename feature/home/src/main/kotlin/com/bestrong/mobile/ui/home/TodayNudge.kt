package com.bestrong.mobile.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bestrong.core.training.Nudge
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.labelRes
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.enfoque
import com.bestrong.mobile.ui.theme.kickerCase

/**
 * Aviso inteligente de Hoy (el mismo que la notificación de la mañana): tarjeta pequeña con su icono teñido (ámbar el
 * récord, violeta el objetivo, verde el músculo), el aviso, una línea de detalle y la cruz para descartarlo hoy.
 */
@Composable
internal fun NudgeCard(nudge: Nudge, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val (icon, tint) = when (nudge) {
        is Nudge.NearRecord -> Icons.Default.EmojiEvents to enfoque.record
        is Nudge.OneSessionLeft -> Icons.Default.Flag to enfoque.action
        is Nudge.MuscleGap -> Icons.Default.FitnessCenter to enfoque.done
    }
    Row(
        modifier.fillMaxWidth().cardSurface().padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(22.dp), tint = tint)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.nudge_kicker).kickerCase(), style = KickerStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(nudgeTitle(nudge), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(nudgeBody(nudge), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, stringResource(R.string.nudge_dismiss), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun nudgeTitle(nudge: Nudge): String = when (nudge) {
    is Nudge.NearRecord -> stringResource(R.string.nudge_record, LocalWeightUnit.current.format(nudge.gapKg, withUnit = true), nudge.exercise.displayName())
    is Nudge.OneSessionLeft -> stringResource(R.string.nudge_goal)
    is Nudge.MuscleGap -> {
        val locale = LocalConfiguration.current.locales[0]
        val label = stringResource(nudge.muscle.labelRes())
        // En alemán los nombres van con mayúscula (y la frase empieza por el músculo)
        pluralStringResource(R.plurals.nudge_muscle, nudge.days, nudge.days, if (locale.language == "de") label else label.lowercase(locale))
    }
}

@Composable
private fun nudgeBody(nudge: Nudge): String = when (nudge) {
    is Nudge.NearRecord -> stringResource(R.string.nudge_record_body)
    is Nudge.OneSessionLeft -> stringResource(R.string.nudge_goal_body, nudge.done, nudge.goal)
    is Nudge.MuscleGap -> stringResource(R.string.nudge_muscle_body)
}
