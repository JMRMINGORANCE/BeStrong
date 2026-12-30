package com.bestrong.wear.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.bestrong.core.stats.Rank
import com.bestrong.wear.R

/** Color de cada rango: los mismos que la insignia del móvil (RankBadge). */
internal val Rank.color: Color
    get() = when (this) {
        Rank.HIERRO -> Color(0xFF8A9099)
        Rank.BRONCE -> Color(0xFFC07A45)
        Rank.PLATA -> Color(0xFFC3CAD3)
        Rank.ORO -> Color(0xFFE9B93A)
        Rank.PLATINO -> Color(0xFF4FC2B3)
        Rank.DIAMANTE -> Color(0xFF7FD4F8)
        Rank.ELITE -> Color(0xFFA27BFF)
    }

@get:StringRes
internal val Rank.labelRes: Int
    get() = when (this) {
        Rank.HIERRO -> R.string.wear_rank_iron
        Rank.BRONCE -> R.string.wear_rank_bronze
        Rank.PLATA -> R.string.wear_rank_silver
        Rank.ORO -> R.string.wear_rank_gold
        Rank.PLATINO -> R.string.wear_rank_platinum
        Rank.DIAMANTE -> R.string.wear_rank_diamond
        Rank.ELITE -> R.string.wear_rank_elite
    }

/** Píldora pequeña con un punto del color del rango y su nombre, sobre su color muy suave (como en el perfil del móvil). */
@Composable
internal fun RankChip(rank: Rank, modifier: Modifier = Modifier) {
    val name = stringResource(rank.labelRes)
    val description = stringResource(R.string.wear_rank_cd, name)
    Row(
        modifier
            .clearAndSetSemantics { contentDescription = description }
            .clip(CircleShape)
            .background(rank.color.copy(alpha = RANK_BG_ALPHA))
            .border(1.dp, rank.color.copy(alpha = RANK_EDGE_ALPHA), CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(rank.color))
        Spacer(Modifier.width(5.dp))
        Text(
            name,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val RANK_BG_ALPHA = 0.16f
private const val RANK_EDGE_ALPHA = 0.45f
