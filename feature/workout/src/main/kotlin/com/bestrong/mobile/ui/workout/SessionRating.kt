package com.bestrong.mobile.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bestrong.core.model.SessionRating
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.enfoque

/** Valoración rápida al terminar: energía, dolor y motivación (1–5), con recuadros grandes que se tocan sin mirar. */
@Composable
fun SessionRatingPicker(onRate: (SessionRating) -> Unit) {
    var rating by remember { mutableStateOf(SessionRating()) }
    // Nada marcado hasta que se toca (si no, parece que ya se respondió); los valores por defecto siguen ahí
    var picked by remember { mutableStateOf(setOf<Int>()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.rating_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.rating_scale), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        RatingRow(stringResource(R.string.rating_energy), rating.energy.takeIf { 0 in picked }) { rating = rating.copy(energy = it); picked = picked + 0; onRate(rating) }
        RatingRow(stringResource(R.string.rating_pain), rating.pain.takeIf { 1 in picked }) { rating = rating.copy(pain = it); picked = picked + 1; onRate(rating) }
        RatingRow(stringResource(R.string.rating_motivation), rating.motivation.takeIf { 2 in picked }) { rating = rating.copy(motivation = it); picked = picked + 2; onRate(rating) }
    }
}

@Composable
private fun RatingRow(label: String, value: Int?, onChange: (Int) -> Unit) {
    // La etiqueta encima y los cinco valores a todo el ancho: con letra grande nada se aprieta
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        // Opciones excluyentes: TalkBack dice cuál está elegida
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { n -> RatingBox(n, n == value, "$label $n", Modifier.weight(1f)) { onChange(n) } }
        }
    }
}

/** Un valor de la escala: recuadro de 48 dp de alto, violeta el elegido. */
@Composable
private fun RatingBox(n: Int, selected: Boolean, description: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.heightIn(min = 48.dp).clip(shape)
            .background(if (selected) enfoque.action else MaterialTheme.colorScheme.surfaceContainerHigh)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$n",
            fontFamily = FigureFont,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) enfoque.onAction else MaterialTheme.colorScheme.onSurface,
        )
    }
}
