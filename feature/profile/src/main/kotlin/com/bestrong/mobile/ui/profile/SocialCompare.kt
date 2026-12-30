package com.bestrong.mobile.ui.profile

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.io.SharedProfile
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.social.CompareMetric
import com.bestrong.core.social.FriendCompare
import com.bestrong.core.social.FriendComparison
import com.bestrong.core.social.Leader
import com.bestrong.core.social.SideBySide
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.enfoque

/*
 * «Comparar» en el perfil de un amigo, sin servidor: tú (historial del móvil) frente a lo que trae su enlace, esta semana
 * y las cuatro últimas, los básicos y el reto de la semana para compartir. Si sus datos son de otro día, se dice.
 */

internal fun LazyListScope.compareItems(profile: SharedProfile, modifier: Modifier, vm: SocialViewModel) {
    // Una tarjeta por elemento: la lista se desplaza hasta cualquiera de ellas
    item { comparison(profile, vm)?.let { Freshness(it, modifier) } }
    item { comparison(profile, vm)?.let { ChallengeCard(it, profile.name, vm, modifier) } }
    item { comparison(profile, vm)?.let { PeriodCard(stringResource(R.string.ch_this_week), it.thisWeek, profile.name, modifier) } }
    item { comparison(profile, vm)?.let { PeriodCard(stringResource(R.string.ch_four_weeks), it.lastFourWeeks, profile.name, modifier) } }
    item { comparison(profile, vm)?.takeIf { it.lifts.isNotEmpty() }?.let { LiftsCard(it, profile.name, modifier) } }
}

/** Tú frente a [profile], con tu historial de ahora (se recalcula solo si cambia algo). */
@Composable
private fun comparison(profile: SharedProfile, vm: SocialViewModel): FriendComparison? {
    val history by vm.history.collectAsStateWithLifecycle()
    return remember(history, profile) { FriendCompare.compare(history, profile, java.time.LocalDate.now(), java.time.ZoneId.systemDefault()) }
}

/** «Datos de hoy» o, si su enlace es de otro día, cuántos y que te pase uno nuevo (en ámbar). */
@Composable
private fun Freshness(c: FriendComparison, modifier: Modifier) {
    val age = c.friendDataAgeDays
    val stale = c.friendDataStale
    val text = when {
        !stale -> stringResource(R.string.ch_fresh)
        age == null -> stringResource(R.string.ch_stale_unknown)
        else -> pluralStringResource(R.plurals.ch_stale, age, age)
    }
    val color = if (stale) enfoque.record else MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(if (stale) Icons.Default.History else Icons.Default.Update, null, Modifier.size(18.dp), tint = color)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

/** Cabecera de columnas: «Tú» en violeta y el amigo. */
@Composable
private fun SidesHeader(friendName: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1.4f))
        Text(stringResource(R.string.ch_you), Modifier.weight(0.9f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, textAlign = TextAlign.End, maxLines = 1)
        Text(friendName, Modifier.weight(0.9f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Sesiones y volumen de un periodo, tú frente a tu amigo; quien va delante, en el color de hecho. */
@Composable
private fun PeriodCard(title: String, side: SideBySide, friendName: String, modifier: Modifier) {
    val unit = LocalWeightUnit.current
    val prefix = if (side.friendPartial) "≥ " else ""
    AuroraCard(modifier, padding = 16.dp, spacing = 10.dp) {
        Kicker(title)
        SidesHeader(friendName)
        CompareRow(stringResource(R.string.ch_sessions), "${side.me.sessions}", prefix + side.friend.sessions, side.leader(CompareMetric.SESSIONS))
        CompareRow(
            stringResource(R.string.ch_volume),
            compactWeight(side.me.volumeKg, unit) + " " + unit.label,
            prefix + compactWeight(side.friend.volumeKg, unit) + " " + unit.label,
            side.leader(CompareMetric.VOLUME),
        )
        if (side.friendPartial) Text(stringResource(R.string.ch_partial), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Una fila: qué se compara, lo tuyo y lo suyo; [leader] marca en verde y negrita al que va delante. */
@Composable
private fun CompareRow(label: String, mine: String, theirs: String, leader: Leader, highlight: Color = enfoque.done) {
    val spoken = "$label: $mine · $theirs"
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1.4f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Figure(mine, leader == Leader.ME, highlight, Modifier.weight(0.9f))
        Figure(theirs, leader == Leader.FRIEND, highlight, Modifier.weight(0.9f))
    }
}

@Composable
private fun Figure(text: String, ahead: Boolean, highlight: Color, modifier: Modifier) {
    Text(
        text,
        modifier,
        fontFamily = FigureFont,
        fontWeight = if (ahead) FontWeight.Bold else FontWeight.Normal,
        fontSize = 17.sp,
        color = if (ahead) highlight else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.End,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Mejor 1RM estimado de los básicos (de siempre: es lo que trae su enlace), en ámbar el mayor. */
@Composable
private fun LiftsCard(c: FriendComparison, friendName: String, modifier: Modifier) {
    val unit = LocalWeightUnit.current
    AuroraCard(modifier, padding = 16.dp, spacing = 10.dp) {
        Kicker(stringResource(R.string.ch_best_lifts))
        SidesHeader(friendName)
        c.lifts.forEach { lift ->
            val mine = lift.mine ?: 0.0
            val theirs = lift.friend ?: 0.0
            val leader = when {
                kotlin.math.abs(mine - theirs) < 0.5 -> Leader.TIE
                mine > theirs -> Leader.ME
                else -> Leader.FRIEND
            }
            CompareRow(
                ExerciseLibrary.byId(lift.exerciseId)?.displayName() ?: lift.exerciseId,
                lift.mine?.let { unit.format(kotlin.math.round(it * 10) / 10) } ?: "—",
                lift.friend?.let { unit.format(it) } ?: "—",
                leader,
                highlight = enfoque.record,
            )
        }
    }
}

/**
 * Reto de la semana: se elige sesiones o volumen, se ve quién va delante y el marcador, y «Compartir reto» manda tu
 * enlace de perfil con el reto (tu amigo lo abre, te guarda y te devuelve el suyo).
 */
@Composable
private fun ChallengeCard(c: FriendComparison, friendName: String, vm: SocialViewModel, modifier: Modifier) {
    val unit = LocalWeightUnit.current
    var metricName by rememberSaveable { mutableStateOf(CompareMetric.SESSIONS.name) }
    val metric = CompareMetric.valueOf(metricName)
    val week = c.thisWeek
    val leader = week.leader(metric)
    val (a, b) = when (metric) {
        CompareMetric.SESSIONS -> week.me.sessions.toDouble() to week.friend.sessions.toDouble()
        CompareMetric.VOLUME -> week.me.volumeKg to week.friend.volumeKg
    }
    val format = { v: Double -> if (metric == CompareMetric.SESSIONS) "${v.toInt()}" else compactWeight(v, unit) }
    AuroraCard(modifier, padding = 18.dp, spacing = 14.dp) {
        Kicker(stringResource(R.string.ch_challenge_title), accent = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompareMetric.entries.forEach { m ->
                FilterChip(
                    selected = m == metric,
                    onClick = { metricName = m.name },
                    label = { Text(stringResource(if (m == CompareMetric.SESSIONS) R.string.ch_sessions else R.string.ch_volume)) },
                )
            }
        }
        Text(
            when (leader) {
                Leader.ME -> stringResource(R.string.ch_leader_me)
                Leader.FRIEND -> stringResource(R.string.ch_leader_friend, friendName)
                Leader.TIE -> stringResource(R.string.ch_leader_tie)
            },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = if (leader == Leader.ME) enfoque.done else MaterialTheme.colorScheme.onSurface,
        )
        Scoreboard(a to b, format(a) to format(b), friendName, leader, if (metric == CompareMetric.VOLUME) unit.label else null)
        ShareChallenge(metric, week, vm)
    }
}

/** «Compartir reto»: tu enlace de perfil con el reto de la semana; sin nombre puesto, desactivado y con la pista. */
@Composable
private fun ShareChallenge(metric: CompareMetric, week: SideBySide, vm: SocialViewModel) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val unit = LocalWeightUnit.current
    val me by vm.myProfile.collectAsStateWithLifecycle()
    val profile = me
    val shareText = profile?.let {
        when (metric) {
            CompareMetric.SESSIONS -> stringResource(R.string.ch_share_sessions, week.me.sessions, it.link)
            CompareMetric.VOLUME -> stringResource(R.string.ch_share_volume, unit.formatVolume(week.me.volumeKg, locale), it.link)
        }
    }
    val chooserTitle = stringResource(R.string.ch_share)
    Button(
        onClick = {
            shareText?.let { text ->
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                runCatching { context.startActivity(Intent.createChooser(send, chooserTitle)) }
            }
        },
        enabled = shareText != null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Default.Share, null, Modifier.size(18.dp))
        ButtonLabel(stringResource(R.string.ch_share))
    }
    if (shareText == null) Text(stringResource(R.string.ch_need_name), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** «3 — 2» grande con los nombres debajo y una barra que reparte el total entre los dos. */
@Composable
private fun Scoreboard(values: Pair<Double, Double>, texts: Pair<String, String>, friendName: String, leader: Leader, unit: String?) {
    val (mine, theirs) = texts
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BigFigure(mine, unit, size = 30.sp, color = if (leader == Leader.ME) enfoque.done else Color.Unspecified)
                Text(stringResource(R.string.ch_you), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                BigFigure(theirs, unit, size = 30.sp, color = if (leader == Leader.FRIEND) enfoque.done else Color.Unspecified)
                Text(friendName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val (a, b) = values
        val share = if (a + b > 0) (a / (a + b)).toFloat().coerceIn(0.05f, 0.95f) else 0.5f
        Row(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            Box(Modifier.weight(share).height(8.dp).background(MaterialTheme.colorScheme.primary))
            Box(Modifier.weight(1f - share).height(8.dp))
        }
    }
}
