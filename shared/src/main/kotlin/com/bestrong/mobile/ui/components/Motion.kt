package com.bestrong.mobile.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Si el sistema tiene las animaciones quitadas («Quitar animaciones» de accesibilidad o la escala de animación a 0):
 * entonces las microanimaciones se saltan y se ve directamente el estado final.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
}

/**
 * Barrido de brillo de una sola pasada: cada vez que [trigger] pasa de false a true (no al aparecer ya en true) el
 * valor va de 0 a 1 en [durationMs]; fuera del barrido vale -1 (nada que dibujar). Con animaciones quitadas, nunca.
 */
@Composable
fun rememberSweepOnce(trigger: Boolean, key: Any? = null, durationMs: Int = SWEEP_MS): Float {
    val reduced = rememberReducedMotion()
    val sweep = remember(key) { Animatable(-1f) }
    var seen by remember(key) { mutableStateOf(trigger) }
    LaunchedEffect(trigger, key) {
        if (trigger && !seen && !reduced) {
            sweep.snapTo(0f)
            sweep.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
            sweep.snapTo(-1f)
        }
        seen = trigger
    }
    return sweep.value
}

/** Dibuja encima una banda diagonal de [color] en la posición [progress] (0..1) del barrido; con -1, nada. */
fun Modifier.sweepHighlight(progress: Float, color: Color): Modifier = drawWithContent {
    drawContent()
    if (progress in 0f..1f) {
        val band = size.width * BAND_FRACTION
        val x = -band + (size.width + band * 2) * progress
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, color, Color.Transparent),
                start = Offset(x - band, 0f),
                end = Offset(x + band, size.height),
            ),
        )
    }
}

private const val SWEEP_MS = 400
private const val BAND_FRACTION = 0.35f
