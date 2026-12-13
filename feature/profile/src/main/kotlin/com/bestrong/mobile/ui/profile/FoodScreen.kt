package com.bestrong.mobile.ui.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.EnfoqueHeader

/**
 * Pestaña Comida (rediseño Bento): lo que comes frente a tu objetivo diario, con su propio sitio en el menú en vez de
 * ir escondido como un segmento de Progreso.
 */
@Composable
fun FoodScreen(vm: NutritionViewModel, profileVm: ProfileViewModel, onOpenProfile: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        EnfoqueHeader(
            stringResource(R.string.food_kicker),
            stringResource(R.string.propuesta11_segment),
            onOpenProfile,
            Modifier.padding(horizontal = 20.dp),
        )
        NutritionSection(vm, profileVm)
    }
}
