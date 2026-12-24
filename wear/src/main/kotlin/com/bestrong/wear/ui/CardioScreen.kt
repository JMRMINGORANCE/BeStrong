package com.bestrong.wear.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.bestrong.core.util.formatDuration
import com.bestrong.wear.R
import com.bestrong.wear.session.CardioSession
import com.bestrong.wear.session.CardioType

/** Cardio libre con GPS: elegir tipo, ver distancia/ritmo/pulso y guardar. */
@Composable
fun CardioScreen(cardio: CardioSession, history: List<com.bestrong.core.model.Workout> = emptyList(), onDone: () -> Unit) {
    val state by cardio.state.collectAsStateWithLifecycle()
    val finished by cardio.finished.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<CardioType?>(null) }
    var noGps by remember { mutableStateOf(false) }
    var noSensors by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        noGps = granted[Manifest.permission.ACCESS_FINE_LOCATION] != true
        // Sin pulso ni actividad física el reloj no mide nada: una carrera de 0 km se guardaba sin avisar
        noSensors = !com.bestrong.wear.health.ExerciseService.hasSensorPermission(context)
        if (!noSensors) pending?.let(cardio::start)
        pending = null
    }
    val s = state
    val f = finished
    when {
        f != null -> {
            val set = f.exercises.firstOrNull()?.sets?.firstOrNull()
            val listState = rememberScalingLazyListState()
            ScreenScaffold(scrollState = listState, edgeButton = { EdgeButton(onClick = { cardio.dismissFinished(); onDone() }) { EdgeLabel(stringResource(R.string.done)) } }) { padding ->
                ScalingLazyColumn(state = listState, contentPadding = padding, modifier = Modifier.fillMaxWidth()) {
                    item { ScreenTitle(f.name, color = Brand) }
                    item {
                        Text(
                            stringResource(R.string.cardio_saved, "%.2f".format((set?.distanceM ?: 0.0) / 1000), formatDuration(f.durationSeconds())),
                            textAlign = TextAlign.Center,
                        )
                    }
                    f.avgHeartRate?.let { item { Text(stringResource(R.string.summary_hr, it, f.maxHeartRate?.toString() ?: "--"), color = HeartRed) } }
                    f.calories?.let { item { Text(stringResource(R.string.summary_kcal, it)) } }
                }
            }
        }
        s == null -> CardioPicker(history, noSensors) { type ->
            pending = type
            permission.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    com.bestrong.wear.health.ExerciseService.HEART_RATE_PERMISSION,
                    Manifest.permission.ACTIVITY_RECOGNITION,
                ),
            )
        }
        else -> {
            val now = rememberVisibleNow(1_000)
            val scroll = rememberScrollState()
            // Con letra grande o en esferas pequeñas la hora deja su sitio a los datos de la carrera
            val hideTime = compactScreen
            ScreenScaffold(scrollState = scroll, timeText = timeUnless(hideTime)) {
                RoundScreenColumn(scroll = scroll, top = topSpace(hideTime), bottom = edgeSpace) {
                    AuroraKicker(cardioLabel(s.type))
                    Text(formatDuration((now - s.startedAtEpochMs) / 1000), style = FigureStyle, fontSize = fixedSp(32f), fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(stringResource(R.string.cardio_distance, "%.2f".format(s.distanceM / 1000)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (s.type == CardioType.CYCLING) {
                        Text(stringResource(R.string.cardio_speed, "%.1f".format(s.speedMps * 3.6)), style = MaterialTheme.typography.labelMedium)
                    } else {
                        val pace = s.paceSecPerKm(now)
                        Text(stringResource(R.string.cardio_pace, if (pace in 1 until 3600) formatDuration(pace) else "--"), style = MaterialTheme.typography.labelMedium)
                    }
                    HeartRate("${s.heartRate ?: "--"}")
                    if (noGps) Text(stringResource(R.string.cardio_no_gps), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                }
                EdgeButton(onClick = cardio::finish, buttonSize = edgeSize, modifier = Modifier.align(Alignment.BottomCenter)) { EdgeLabel(stringResource(R.string.finish)) }
            }
        }
    }
}

@Composable
fun cardioLabel(type: CardioType): String = stringResource(
    when (type) {
        CardioType.RUNNING -> R.string.cardio_running
        CardioType.WALKING -> R.string.cardio_walking
        CardioType.CYCLING -> R.string.cardio_cycling
    },
)

@androidx.annotation.DrawableRes
private fun cardioIcon(type: CardioType): Int = when (type) {
    CardioType.RUNNING -> R.drawable.ic_aur_run
    CardioType.WALKING -> R.drawable.ic_aur_walk
    CardioType.CYCLING -> R.drawable.ic_aur_bike
}

/** Un cardio con GPS guardado por el reloj: un solo ejercicio de carrera, caminata o bici. */
private fun isCardio(w: com.bestrong.core.model.Workout): Boolean =
    w.exercises.singleOrNull()?.exercise?.id in CardioType.entries.map { it.exerciseId }

/** «Última · 5,2 km · 28:40». */
@Composable
private fun LastCardioLine(w: com.bestrong.core.model.Workout) {
    val km = (w.exercises.firstOrNull()?.sets?.firstOrNull()?.distanceM ?: 0.0) / 1000
    Text(
        stringResource(R.string.aur_wear_last_cardio, "%.1f".format(km), formatDuration(w.durationSeconds())),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = androidx.compose.ui.Modifier.padding(top = 4.dp),
    )
}

/** Elegir el tipo de cardio (Aurora): carrera, la más habitual, en el color de acción; caminata y bici en píldoras oscuras. */
@Composable
private fun CardioPicker(history: List<com.bestrong.core.model.Workout>, noSensors: Boolean, onPick: (CardioType) -> Unit) {
    val listState = rememberScalingLazyListState()
    val lastCardio = remember(history) { history.firstOrNull(::isCardio) }
    ScreenScaffold(scrollState = listState) { padding ->
        ScalingLazyColumn(state = listState, contentPadding = padding, modifier = Modifier.fillMaxWidth()) {
            item { ScreenTitle(stringResource(R.string.cardio)) }
            if (noSensors) {
                item { Text(stringResource(R.string.cardio_needs_sensors), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
            }
            items(CardioType.entries) { type ->
                PillButton(cardioLabel(type), onClick = { onPick(type) }, icon = cardioIcon(type), primary = type == CardioType.RUNNING)
            }
            lastCardio?.let { item { LastCardioLine(it) } }
        }
    }
}
