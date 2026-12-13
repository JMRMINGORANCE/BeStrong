package com.bestrong.mobile.data

/** Tipo de letra: la del sistema, Atkinson Hyperlegible (baja visión) u OpenDyslexic (dislexia). */
enum class AppFont { SYSTEM, LEGIBLE, DYSLEXIA }

/**
 * Estilo visual de toda la app (y del reloj): colores, letra y forma de las esquinas. Se elige entre Bento (oscuro,
 * teselas grafito con lima; el de serie), Carbono (oscuro, negro mate y rojo racing) y Titanio Blanco (claro, titanio y
 * naranja internacional).
 */
enum class VisualStyle(val dark: Boolean) {
    BENTO(true),

    /** Bento en claro: fondo hueso, teselas blancas y el mismo lima (con el texto en oscuro). */
    BENTO_CLARO(false),
    CARBONO(true),
    TITANIO_BLANCO(false),
    ;

    /** Las dos variantes de Bento comparten letra, formas, teselas lisas y etiquetas en minúscula. */
    val isBento: Boolean get() = this == BENTO || this == BENTO_CLARO
}

/**
 * Color de acento sobre el estilo elegido (botones, acción en curso, selección). [ORIGINAL] deja el del estilo (rojo en
 * Carbono, naranja en Titanio Blanco); los demás lo cambian manteniendo el resto de la paleta.
 */
enum class AccentColor { ORIGINAL, AZUL, VERDE, MORADO, ROSA }

/** Opciones de apariencia y accesibilidad (Perfil → Apariencia). */
data class Appearance(
    val amoled: Boolean = false,
    val highContrast: Boolean = false,
    val colorblind: Boolean = false,
    val font: AppFont = AppFont.SYSTEM,
    val style: VisualStyle = VisualStyle.BENTO,
    val accent: AccentColor = AccentColor.ORIGINAL,
)
