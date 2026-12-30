package com.bestrong.wear.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import com.bestrong.wear.R
import com.bestrong.wear.WearContainer
import com.bestrong.wear.session.StemAction

/**
 * Ajustes del reloj (al final de Inicio): lo que solo tiene sentido en la muñeca. Todo se guarda en el reloj y se aplica
 * ya; la unidad y el objetivo semanal llegan del móvil y aquí solo se enseñan.
 */
@Composable
fun WatchSettingsScreen(container: WearContainer) {
    val store = container.store
    val session = container.session
    val listState = rememberScalingLazyListState()
    val settings by store.settings.collectAsStateWithLifecycle()
    val stem by session.stemAction.collectAsStateWithLifecycle()
    val repCounting by session.repCounting.collectAsStateWithLifecycle()
    val lowPower by session.lowPower.collectAsStateWithLifecycle()
    var setHaptic by remember { mutableStateOf(store.setDoneHaptic) }
    var recoveredHaptic by remember { mutableStateOf(store.recoveredHaptic) }
    var maxHr by remember { mutableIntStateOf(session.maxHeartRate) }

    ScreenScaffold(scrollState = listState) { contentPadding ->
        ScalingLazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxWidth()) {
            item { ScreenTitle(stringResource(R.string.watch_settings)) }
            item {
                SettingSwitch(setHaptic, stringResource(R.string.watch_settings_set_haptic), stringResource(R.string.watch_settings_set_haptic_sub)) {
                    setHaptic = it
                    store.setDoneHaptic = it
                }
            }
            item {
                SettingSwitch(recoveredHaptic, stringResource(R.string.watch_settings_recovered), stringResource(R.string.watch_settings_recovered_sub)) {
                    recoveredHaptic = it
                    store.recoveredHaptic = it
                }
            }
            item {
                SettingButton(
                    stringResource(R.string.stem_button),
                    stringResource(
                        when (stem) {
                            StemAction.COMPLETE_SET -> R.string.stem_complete
                            StemAction.SKIP_REST -> R.string.stem_skip_rest
                            StemAction.NEXT_EXERCISE -> R.string.stem_next
                        },
                    ),
                    session::cycleStemAction,
                )
            }
            if (session.repCounter.isAvailable) {
                item { SettingSwitch(repCounting, stringResource(R.string.count_reps), stringResource(R.string.with_accelerometer), session::setRepCounting) }
            }
            item { SettingButton(stringResource(R.string.max_hr), stringResource(R.string.max_hr_value, maxHr)) { maxHr = session.cycleMaxHeartRate() } }
            item { SettingSwitch(lowPower, stringResource(R.string.low_power), stringResource(R.string.low_power_sub), session::setLowPower) }
            item { ScreenTitle(stringResource(R.string.watch_settings_from_phone)) }
            item { InfoLine(stringResource(R.string.watch_settings_unit, settings.unit.label)) }
            item { InfoLine(stringResource(R.string.watch_settings_goal, settings.weeklyGoal)) }
            item {
                Text(
                    stringResource(R.string.watch_settings_phone_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingSwitch(checked: Boolean, label: String, secondary: String, onChange: (Boolean) -> Unit) {
    SwitchButton(
        checked = checked,
        onCheckedChange = onChange,
        label = { Text(label, maxLines = 3) },
        secondaryLabel = { Text(secondary, maxLines = 3) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SettingButton(label: String, secondary: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        label = { Text(label, maxLines = 2) },
        secondaryLabel = { Text(secondary, maxLines = 2) },
        colors = cardColors(),
        border = CardBorder,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun InfoLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp))
}
