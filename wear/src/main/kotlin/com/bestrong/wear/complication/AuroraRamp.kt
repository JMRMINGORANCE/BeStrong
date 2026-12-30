package com.bestrong.wear.complication

import androidx.wear.watchface.complications.data.ColorRamp

/**
 * Colores Aurora para las barras de progreso de las complicaciones: del violeta de progreso al verde de hecho. Las
 * esferas que no admiten colores propios siguen con los suyos.
 */
internal val AuroraRamp = ColorRamp(intArrayOf(0xFF7656F5.toInt(), 0xFF4ADE9A.toInt()), true)
