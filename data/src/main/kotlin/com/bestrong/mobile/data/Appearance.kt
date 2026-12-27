package com.bestrong.mobile.data

/** Tipo de letra: la del sistema, Atkinson Hyperlegible (baja visión) u OpenDyslexic (dislexia). */
enum class AppFont { SYSTEM, LEGIBLE, DYSLEXIA }

/**
 * Estilo visual de toda la app (y del reloj): colores, letra y forma de las esquinas. Se elige entre Aurora (el de serie,
 * oscuro o claro, con violeta eléctrico), Bento (oscuro,
 * teselas grafito con lima), Carbono (oscuro, negro mate y rojo racing) y Titanio Blanco (claro, titanio y
 * naranja internacional).
 */
enum class VisualStyle(val dark: Boolean) {
    /** Aurora (el de serie): negro azulado con un brillo violeta, tarjetas muy redondeadas con borde fino y violeta eléctrico. */
    AURORA(true),

    /** Aurora en claro: fondo lavanda muy suave, tarjetas blancas y el mismo violeta. */
    AURORA_CLARO(false),
    BENTO(true),

    /** Bento en claro: fondo hueso, teselas blancas y el mismo lima (con el texto en oscuro). */
    BENTO_CLARO(false),
    CARBONO(true),
    TITANIO_BLANCO(false),
    ;

    /** Las dos variantes de Bento comparten letra, formas, teselas lisas y etiquetas en minúscula. */
    val isBento: Boolean get() = this == BENTO || this == BENTO_CLARO

    /** Las dos variantes de Aurora: brillo de fondo, letra Space Grotesk y etiquetas en mayúsculas. */
    val isAurora: Boolean get() = this == AURORA || this == AURORA_CLARO

    /** Estilos de esquinas muy redondeadas (Bento y Aurora). */
    val isSoft: Boolean get() = isBento || isAurora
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
    val style: VisualStyle = VisualStyle.AURORA,
    val accent: AccentColor = AccentColor.ORIGINAL,
)
