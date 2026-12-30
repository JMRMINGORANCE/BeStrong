package com.bestrong.mobile.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bestrong.core.io.SharedExercise
import com.bestrong.core.io.SharedProfile
import com.bestrong.core.io.SharedSet
import com.bestrong.core.io.SharedWorkout
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Routine
import com.bestrong.core.util.WeightUnit
import com.bestrong.core.util.formatDuration
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.formatDate
import com.bestrong.mobile.ui.theme.enfoque

/** Perfil de un amigo (solo lectura): cabecera, récords y sus últimos entrenos, que se pueden copiar o empezar. */
internal fun LazyListScope.friendProfileItems(
    profile: SharedProfile,
    modifier: Modifier,
    vm: SocialViewModel,
    onStartRoutine: (Routine) -> Unit,
    /** 0 = su perfil, 1 = comparar contigo (y el reto de la semana). */
    tab: Int = 0,
    onTab: (Int) -> Unit = {},
) {
    item { ProfileHeader(profile, modifier) }
    item {
        com.bestrong.mobile.ui.components.EnfoqueSegments(
            listOf(stringResource(R.string.ch_profile_tab), stringResource(R.string.ch_compare_title)),
            tab,
            onTab,
            modifier.fillMaxWidth(),
        )
    }
    if (tab == 1) {
        compareItems(profile, modifier, vm)
        return
    }
    item { TotalsCard(profile, modifier) }
    if (profile.records.isNotEmpty()) item { RecordsList(profile.records, modifier) }
    item { BlockTitle(stringResource(R.string.social_recent), modifier) }
    if (profile.recent.isEmpty()) item { EmptyText(stringResource(R.string.social_no_recent), modifier) }
    items(profile.recent) { w ->
        SharedWorkoutCard(w, modifier, onCopy = { vm.copyAsRoutine(w) }, onStart = { vm.startWorkout(w, onStartRoutine) })
    }
}

/** Avatar con la inicial, nombre, desde cuándo entrena y el hueco del rango. */
@Composable
internal fun ProfileHeader(profile: SharedProfile, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        InitialAvatar(profile.name, 88.dp)
        Text(profile.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        profile.memberSince?.let {
            Text(stringResource(R.string.social_member_since, monthYear(it)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RankSlot(profile.rankId)
    }
}

/** «marzo de 2025» / «March 2025»: mes y año con el formato del idioma. */
@Composable
private fun monthYear(date: java.time.LocalDate): String {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    return remember(date, locale) {
        date.format(java.time.format.DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMMyyyy"), locale))
    }
}

/** Entrenos, volumen y racha en tres columnas. */
@Composable
internal fun TotalsCard(profile: SharedProfile, modifier: Modifier = Modifier) {
    val unit = LocalWeightUnit.current
    val t = profile.totals
    AuroraCard(modifier, padding = 16.dp) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Total("${t.workouts}", null, stringResource(R.string.aur_profile_workouts), Modifier.weight(1f))
            VerticalLine()
            Total(compactWeight(t.volumeKg, unit), unit.label, stringResource(R.string.social_volume), Modifier.weight(1f))
            VerticalLine()
            Total("${t.streakWeeks}", stringResource(R.string.aur_profile_weeks_unit), stringResource(R.string.aur_profile_streak), Modifier.weight(1f))
        }
    }
}

/** 12 400 kg → «12,4k»: el volumen total crece mucho y no cabe en un tercio de tarjeta. */
internal fun compactWeight(kg: Double, unit: WeightUnit): String {
    val v = unit.fromKg(kg)
    return if (v >= THOUSAND) com.bestrong.core.util.formatWeight(kotlin.math.round(v / THOUSAND * 10) / 10) + "k" else unit.format(kg)
}

private const val THOUSAND = 1000.0

@Composable
private fun VerticalLine() {
    Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 6.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

@Composable
private fun Total(value: String, unit: String?, label: String, modifier: Modifier = Modifier) {
    val spoken = "$label: $value" + unit?.let { " $it" }.orEmpty()
    Column(modifier.clearAndSetSemantics { contentDescription = spoken }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        BigFigure(value, unit, size = 22.sp)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Mejor 1RM estimado de cada básico, en ámbar (el color de los récords). */
@Composable
internal fun RecordsList(records: Map<String, Double>, modifier: Modifier = Modifier, limit: Int = Int.MAX_VALUE) {
    val unit = LocalWeightUnit.current
    AuroraCard(modifier, padding = 16.dp, spacing = 10.dp) {
        Kicker(stringResource(R.string.social_records))
        records.entries.take(limit).forEach { (id, kg) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(ExerciseLibrary.byId(id)?.displayName() ?: id, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BigFigure(unit.format(kg), unit.label, size = 18.sp, color = enfoque.record)
            }
        }
    }
}

@Composable
internal fun EmptyText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.fillMaxWidth().padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Un entreno del amigo: fecha, nombre, duración, ejercicios con sus series y las dos acciones. */
@Composable
private fun SharedWorkoutCard(w: SharedWorkout, modifier: Modifier, onCopy: () -> Unit, onStart: () -> Unit) {
    val unit = LocalWeightUnit.current
    AuroraCard(modifier, padding = 16.dp, spacing = 10.dp) {
        val date = remember(w.epochDay) { w.date.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }
        Kicker(formatDate(date) + " · " + formatDuration(w.durationSec), accent = true)
        Text(w.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        w.exercises.forEach { e -> ExerciseLine(e, unit) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle, null, Modifier.size(16.dp), tint = enfoque.done)
            Text(" " + pluralStringResource(R.plurals.n_sets_count, w.setCount, w.setCount), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Uno encima del otro: los dos textos son largos y en un tercio de pantalla se cortaban
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onCopy, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp))
                ButtonLabel(stringResource(R.string.social_copy_routine))
            }
            OutlinedButton(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                ButtonLabel(stringResource(R.string.social_start))
            }
        }
    }
}

/** «Press banca   3×8 @ 80 kg · 1×6 @ 85 kg»: las series iguales seguidas, juntas. */
@Composable
private fun ExerciseLine(e: SharedExercise, unit: WeightUnit) {
    val name = e.exercise().displayName()
    val sets = remember(e, unit) { setsText(e.sets, unit) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sets, Modifier.weight(1.2f), style = MaterialTheme.typography.bodyMedium, fontFamily = com.bestrong.mobile.ui.theme.FigureFont, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

internal fun setsText(sets: List<SharedSet>, unit: WeightUnit): String {
    val groups = mutableListOf<Pair<SharedSet, Int>>()
    sets.forEach { s -> if (groups.lastOrNull()?.first == s) groups[groups.lastIndex] = s to groups.last().second + 1 else groups += s to 1 }
    return groups.joinToString(" · ") { (s, n) ->
        when {
            s.reps == 0 && s.durationSec > 0 -> "$n×" + formatDuration(s.durationSec.toLong())
            s.weightKg != 0.0 -> "$n×${s.reps} @ " + unit.format(s.weightKg, withUnit = true)
            else -> "$n×${s.reps}"
        }
    }
}
