package com.bestrong.mobile.ui.workout

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.stats.RankUp
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.RankBadge
import com.bestrong.mobile.ui.components.RankChip
import com.bestrong.mobile.ui.components.RankProgressBar
import com.bestrong.mobile.ui.components.color
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.components.rememberReducedMotion
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.kickerCase

/**
 * El momento de subir de rango en el resumen: el escudo grande que entra creciendo con su halo, «¡Has subido a Oro!»
 * (o «Press banca sube a Platino»), lo andado hacia el siguiente, las demás subidas en chips y «Compartir».
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RankUpCelebration(rankUps: List<RankUp>, onShare: (RankUp) -> Unit, modifier: Modifier = Modifier) {
    val main = rankUps.firstOrNull() ?: return
    val others = rankUps.drop(1)
    val color = main.to.color
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.fillMaxWidth().clip(shape)
            .background(color.copy(alpha = CARD_TINT).compositeOver(MaterialTheme.colorScheme.surfaceContainer))
            .border(1.dp, color.copy(alpha = CARD_LINE), shape)
            .padding(horizontal = 18.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.rankup_kicker).kickerCase(), style = KickerStyle, color = color)
        GlowingBadge(main)
        Text(
            rankUpTitle(main),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.rankup_from, main.from.label()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val next = main.to.next
        if (next != null) {
            RankProgressBar(main.progress, main.to, Modifier.fillMaxWidth().padding(top = 4.dp), height = 8.dp)
            val percent = java.text.NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0])
                .apply { roundingMode = java.math.RoundingMode.FLOOR }.format(main.progress)
            Text(stringResource(R.string.rankup_progress, percent, next.label()), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(stringResource(R.string.rankup_top), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = color)
        }
        if (others.isNotEmpty()) {
            Text(stringResource(R.string.rankup_also).kickerCase(), style = KickerStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                others.forEach { up ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RankChip(up.to)
                        Text(up.liftId?.let { liftLabel(it) } ?: stringResource(R.string.aur_rank_title), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Button(
            onClick = { onShare(main) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 4.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
        ) {
            Icon(Icons.Default.Share, null, Modifier.size(18.dp))
            Text(stringResource(R.string.rankup_share), Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold)
        }
    }
}

/** Escudo de 112 dp que entra creciendo con un pequeño rebote y un halo de su color que se enciende y se queda suave. */
@Composable
private fun GlowingBadge(up: RankUp) {
    val reduced = rememberReducedMotion()
    val scale = remember { Animatable(if (reduced) 1f else ENTER_SCALE) }
    val glow = remember { Animatable(if (reduced) GLOW_REST else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    LaunchedEffect(Unit) {
        if (!reduced) {
            glow.animateTo(1f, tween(GLOW_IN_MS))
            glow.animateTo(GLOW_REST, tween(GLOW_OUT_MS))
        }
    }
    val color = up.to.color
    Box(
        Modifier.size(GLOW_BOX).drawBehind {
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = GLOW_ALPHA * glow.value), Color.Transparent)), radius = size.minDimension / 2)
        },
        contentAlignment = Alignment.Center,
    ) {
        RankBadge(
            up.to,
            BADGE,
            Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = scale.value.coerceIn(0f, 1f)
            },
        )
    }
}

@Composable
private fun rankUpTitle(up: RankUp): String {
    val lift = up.liftId
    return if (lift == null) {
        stringResource(R.string.rankup_overall_title, up.to.label())
    } else {
        stringResource(R.string.rankup_lift_title, liftLabel(lift), up.to.label())
    }
}

@Composable
private fun liftLabel(id: String): String = ExerciseLibrary.byId(id)?.displayName() ?: id

private val BADGE = 112.dp
private val GLOW_BOX = 168.dp
private const val ENTER_SCALE = 0.4f
private const val GLOW_ALPHA = 0.55f
private const val GLOW_REST = 0.55f
private const val GLOW_IN_MS = 350
private const val GLOW_OUT_MS = 400
private const val CARD_TINT = 0.10f
private const val CARD_LINE = 0.5f
