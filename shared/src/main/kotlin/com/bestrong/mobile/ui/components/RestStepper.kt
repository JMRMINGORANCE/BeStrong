package com.bestrong.mobile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bestrong.core.util.formatDuration
import com.bestrong.mobile.shared.R

/** Descanso de 15 en 15 segundos, igual que en el temporizador del entreno (propuesta #17). */
const val REST_STEP_SECONDS = 15

/** Tope del ajuste fino: 10 minutos. */
const val REST_MAX_SECONDS = 600

/** Atajos de descanso habituales; el resto se ajusta con [RestStepper]. */
val REST_PRESETS = listOf(0, 30, 45, 60, 90, 120, 150, 180, 240, 300)

/** Sube o baja el descanso de 15 en 15 s (p. ej. 1:45), para lo que no está en los atajos. */
@Composable
fun RestStepper(seconds: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = { onChange((seconds - REST_STEP_SECONDS).coerceAtLeast(0)) }, enabled = seconds > 0) {
                Icon(Icons.Default.Remove, stringResource(R.string.enf_wo_rest_less))
            }
            Text(
                if (seconds == 0) stringResource(R.string.no_rest) else formatDuration(seconds.toLong()),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            FilledTonalIconButton(
                onClick = { onChange((seconds + REST_STEP_SECONDS).coerceAtMost(REST_MAX_SECONDS)) },
                enabled = seconds < REST_MAX_SECONDS,
            ) {
                Icon(Icons.Default.Add, stringResource(R.string.enf_wo_rest_more))
            }
        }
        Text(stringResource(R.string.propuesta17_step_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
