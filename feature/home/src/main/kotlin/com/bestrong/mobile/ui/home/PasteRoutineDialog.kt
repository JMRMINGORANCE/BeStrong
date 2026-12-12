package com.bestrong.mobile.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bestrong.core.model.TrackingType
import com.bestrong.core.util.formatDuration
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.displayName

/** Pegar una rutina como texto (de las notas, un mensaje u otra app): se ve qué se ha entendido antes de guardarla. */
@Composable
fun PasteRoutineDialog(vm: HomeViewModel, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val parsed = remember(text) { if (text.isBlank()) emptyList() else vm.parseRoutineText(text) }
    val unit = vm.settings.collectAsState().value.unit
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.propuesta13_title)) },
        text = {
            Column {
                Text(stringResource(R.string.propuesta13_body), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(MAX_TEXT) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 120.dp),
                    placeholder = { Text(stringResource(R.string.propuesta13_placeholder)) },
                    minLines = 4,
                    maxLines = 8,
                )
                if (text.isNotBlank() && parsed.isEmpty()) {
                    Text(stringResource(R.string.propuesta13_nothing), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    parsed.forEach { p ->
                        item { Text(p.name, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
                        items(p.lines) { line ->
                            val ex = line.exercise
                            val first = ex.sets.first()
                            val amount = when (ex.exercise.tracking) {
                                TrackingType.DURATION, TrackingType.CARDIO -> formatDuration(first.durationSec.toLong())
                                else -> first.reps.toString()
                            }
                            val weight = if (first.weightKg > 0) " · " + unit.format(first.weightKg, withUnit = true) else ""
                            val created = if (line.created) " · " + stringResource(R.string.propuesta13_new_exercise) else ""
                            Text(
                                "${ex.exercise.displayName()} ${ex.sets.size}×$amount$weight$created",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (line.created) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = parsed.isNotEmpty(),
                onClick = {
                    vm.importRoutineText(text)
                    onDismiss()
                },
            ) { Text(if (parsed.isEmpty()) stringResource(R.string.propuesta13_import) else pluralStringResource(R.plurals.propuesta13_import_count, parsed.size, parsed.size)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private const val MAX_TEXT = 20_000
