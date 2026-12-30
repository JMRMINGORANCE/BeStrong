package com.bestrong.mobile.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bestrong.core.stats.LiftRank
import com.bestrong.core.stats.Rank
import com.bestrong.core.stats.StrengthRankSummary
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.RankBadge
import com.bestrong.mobile.ui.components.RankChip
import com.bestrong.mobile.ui.components.color
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.components.textColor
import com.bestrong.mobile.ui.theme.FigureFont

/**
 * «Tu rango»: el escudo y el nombre del rango global, la barra hasta el siguiente con el básico que más cerca está de
 * subir («Faltan 7,5 kg en Sentadilla para Oro») y, debajo, el rango de cada básico con su barra pequeña.
 */
@Composable
fun StrengthRankCard(rank: StrengthRankSummary) {
    ProgressCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RankHeader(rank)
            RankBar(rank.progress, rank.overall, Modifier.fillMaxWidth(), height = 8.dp)
            RankHint(rank)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Kicker(stringResource(R.string.aur_rank_lifts))
            rank.lifts.forEach { LiftRankRow(it) }
            Text(stringResource(R.string.aur_rank_basis), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Sin peso corporal no hay rango: una fila que lleva a Medidas (o solo el aviso si no hay a dónde ir). */
@Composable
fun RankNeedsWeightCard(onOpenMeasurements: (() -> Unit)?) {
    AuroraCard(padding = 16.dp, onClick = onOpenMeasurements) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.MonitorWeight, null, tint = Rank.HIERRO.color)
            Column(Modifier.weight(1f)) {
                Kicker(stringResource(R.string.aur_rank_title))
                Text(stringResource(R.string.aur_rank_no_weight), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            }
            if (onOpenMeasurements != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RankHeader(rank: StrengthRankSummary) {
    val percent = java.text.NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0])
        .apply { roundingMode = java.math.RoundingMode.FLOOR }.format(rank.progress)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        RankBadge(rank.overall, 60.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Kicker(stringResource(R.string.aur_rank_title))
            Text(rank.overall.label(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, fontFamily = FigureFont, maxLines = 1)
            rank.overall.next?.let {
                Text(stringResource(R.string.aur_rank_next, it.label()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (rank.overall.next != null) {
            Text(percent, style = MaterialTheme.typography.titleLarge, fontFamily = FigureFont, fontWeight = FontWeight.Bold, color = rank.overall.textColor)
        }
    }
}

/** «Faltan 7,5 kg en Sentadilla para Oro» (redondeado hacia arriba a medio kilo) del básico más cerca de subir; en Élite en todo, la enhorabuena. */
@Composable
private fun RankHint(rank: StrengthRankSummary) {
    val unit = LocalWeightUnit.current
    val closest = rank.closest
    val next = closest?.rank?.next
    val text = if (closest?.kgToNext != null && next != null) {
        stringResource(R.string.aur_rank_hint, unit.format(kotlin.math.ceil(closest.kgToNext!! * 2) / 2, withUnit = true), liftName(closest.liftId), next.label())
    } else {
        stringResource(R.string.aur_rank_top)
    }
    Text(
        text,
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 10.dp),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
    )
}

/** Un básico: su nombre, la barra hacia el siguiente rango y el chip del rango; TalkBack lo lee de una vez. */
@Composable
private fun LiftRankRow(lift: LiftRank) {
    val name = liftName(lift.liftId)
    val rankName = lift.rank.label()
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$name: $rankName" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        RankBar(lift.progress, lift.rank, Modifier.width(64.dp), height = 5.dp)
        RankChip(lift.rank)
    }
}

/** Barra redondeada: el tramo hecho va del color del rango al del siguiente. */
@Composable
private fun RankBar(progress: Double, rank: Rank, modifier: Modifier, height: Dp) {
    val next = rank.next ?: rank
    Box(modifier.height(height).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        val fraction = progress.toFloat().coerceIn(0f, 1f)
        if (fraction > 0f) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(CircleShape).background(Brush.horizontalGradient(listOf(rank.color, next.color))))
        }
    }
}
