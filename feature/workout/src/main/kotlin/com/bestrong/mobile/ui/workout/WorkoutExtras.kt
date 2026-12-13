package com.bestrong.mobile.ui.workout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bestrong.core.library.SwapReason
import com.bestrong.core.model.TrackingType
import com.bestrong.core.training.CareZone
import com.bestrong.core.util.formatDuration
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.workout.RestTimerController
import kotlinx.coroutines.delay

/** Aviso de entreno en pausa (el cronómetro no avanza). */
@Composable
fun PausedBanner(onResume: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth().clickable(onClick = onResume)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.workout_paused), Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Icon(Icons.Default.PlayArrow, null)
            Text(stringResource(R.string.workout_resume), Modifier.padding(start = 4.dp))
        }
    }
}

/** Aviso de descanso excesivo: aparece cuando ha pasado más de un minuto desde que acabó el descanso. */
@Composable
fun RestOverrunBanner(endedAt: Long?, onDismiss: () -> Unit) {
    if (endedAt == null) return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(endedAt) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val elapsed = ((now - endedAt) / 1000).coerceAtLeast(0)
    if (elapsed * 1000 < RestTimerController.OVERRUN_ALERT_MS) return
    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().clickable(onClick = onDismiss)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.rest_overrun, formatDuration(elapsed)), Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.rest_overrun_action), style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Cambiar de ejercicio por otro equivalente (mismo músculo) sin perder la progresión, según el motivo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubstituteDialog(vm: ActiveWorkoutViewModel, weId: String, onDismiss: () -> Unit) {
    var reason by rememberSaveable { mutableStateOf(SwapReason.ANY) }
    var zone by rememberSaveable { mutableStateOf<CareZone?>(null) }
    val alternatives = remember(weId, reason, zone) { vm.alternatives(weId, reason, zone) }
    val unit = vm.settings.collectAsState().value.unit
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.substitute_title)) },
        text = {
            Column {
                Text(stringResource(R.string.substitute_body), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SWAP_REASONS.forEach { (r, label) ->
                        FilterChip(selected = reason == r, onClick = { reason = r }, label = { Text(stringResource(label)) })
                    }
                }
                if (reason == SwapReason.DISCOMFORT) {
                    Text(stringResource(R.string.propuesta14_zone_question), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SWAP_ZONES.forEach { (z, label) ->
                            FilterChip(selected = zone == z, onClick = { zone = if (zone == z) null else z }, label = { Text(stringResource(label)) })
                        }
                    }
                    Text(stringResource(R.string.propuesta14_discomfort_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (alternatives.isEmpty()) {
                    Text(stringResource(R.string.propuesta14_empty), Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium)
                }
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(alternatives, key = { it.id }) { ex ->
                        val preview = remember(weId, ex.id) { vm.substitutePreview(weId, ex.id) }
                        val start = preview?.let { p ->
                            when {
                                ex.tracking == TrackingType.WEIGHT_REPS && p.weightKg > 0 -> stringResource(R.string.propuesta14_preview_weight, unit.format(p.weightKg, withUnit = true), p.reps)
                                ex.tracking == TrackingType.WEIGHT_REPS && p.reps > 0 -> stringResource(R.string.propuesta14_first_time, p.reps)
                                ex.tracking == TrackingType.REPS_ONLY && p.reps > 0 -> stringResource(R.string.propuesta14_preview_reps, p.reps)
                                else -> null
                            }
                        }
                        ListItem(
                            headlineContent = { Text(ex.displayName()) },
                            supportingContent = { Text(listOfNotNull(ex.equipment.label(), start).joinToString(" · ")) },
                            leadingContent = { com.bestrong.mobile.ui.components.ExerciseThumb(ex, 44.dp, enlargeOnTap = false) },
                            modifier = Modifier.clickable {
                                vm.substitute(weId, ex.id)
                                onDismiss()
                            },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private val SWAP_REASONS = listOf(
    SwapReason.ANY to R.string.propuesta14_reason_any,
    SwapReason.NO_EQUIPMENT to R.string.propuesta14_reason_equipment,
    SwapReason.DISCOMFORT to R.string.propuesta14_reason_discomfort,
)

private val SWAP_ZONES = listOf(
    CareZone.SHOULDER to R.string.propuesta5_zone_shoulder,
    CareZone.ELBOW to R.string.propuesta5_zone_elbow,
    CareZone.WRIST to R.string.propuesta5_zone_wrist,
    CareZone.NECK to R.string.propuesta5_zone_neck,
    CareZone.LOWER_BACK to R.string.propuesta5_zone_lower_back,
    CareZone.HIP to R.string.propuesta5_zone_hip,
    CareZone.KNEE to R.string.propuesta5_zone_knee,
    CareZone.ANKLE to R.string.propuesta5_zone_ankle,
)
