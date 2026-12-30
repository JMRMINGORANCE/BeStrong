package com.bestrong.wear.tile

import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.material.ChipColors

/** Colores Aurora de las tiles (los mismos que la app del reloj y el móvil). */
internal object AuroraTile {
    /** Fondo azul noche. */
    const val BG = 0xFF0B0B12.toInt()

    /** Violeta de acción y progreso. */
    const val VIOLET = 0xFF7656F5.toInt()

    /** Violeta claro de las etiquetas («HOY TOCA», «BESTRONG»). */
    const val KICKER = 0xFFB3A2F9.toInt()

    /** Verde de lo hecho (objetivo de la semana cumplido). */
    const val DONE = 0xFF4ADE9A.toInt()

    /** Texto principal y secundario. */
    const val TEXT = 0xFFFFFFFF.toInt()
    const val MUTED = 0xFFA6A6B8.toInt()

    /** Píldora de acción: violeta con texto blanco. */
    val chipColors = ChipColors(VIOLET, TEXT)

    /** La tile entera sobre el fondo Aurora. */
    fun background(content: LayoutElementBuilders.LayoutElement): LayoutElementBuilders.LayoutElement =
        LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setModifiers(ModifiersBuilders.Modifiers.Builder().setBackground(ModifiersBuilders.Background.Builder().setColor(argb(BG)).build()).build())
            .addContent(content)
            .build()
}
