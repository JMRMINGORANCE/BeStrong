package com.bestrong.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Typography
import com.bestrong.core.util.WeightUnit
import com.bestrong.designsystem.BeStrongPalette
import com.bestrong.wear.R

/** Acento del estilo elegido en el móvil (violeta en Aurora, lima en Bento, rojo en Carbono, naranja en Titanio Blanco). */
val Brand: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.primary

/** «Enfoque»: el color significa algo. Verde = hecho, ámbar = récord, el acento = acción. */
val Done = Color(0xFF4ADE9A)
val Record = Color(0xFFFFC857)
val HeartRed = BeStrongPalette.Heart

/**
 * Space Grotesk, la letra de Aurora en el móvil: títulos y cifras grandes (el cuerpo sigue con la del sistema, más
 * legible en la esfera). Solo trae hasta negrita: los pesos más gruesos usan la negrita.
 */
val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk_regular, FontWeight.Normal),
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_bold, FontWeight.SemiBold),
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
    Font(R.font.space_grotesk_bold, FontWeight.ExtraBold),
    Font(R.font.space_grotesk_bold, FontWeight.Black),
)

/** Cifras (peso, reps, tiempos): tabulares para que no bailen al girar la corona. */
val FigureStyle = androidx.compose.ui.text.TextStyle(
    fontFamily = SpaceGrotesk,
    fontWeight = FontWeight.Black,
    fontFeatureSettings = "tnum",
)

/** Etiqueta pequeña en mayúsculas con aire («HOY TOCA», «SIGUIENTE»): Aurora, letra de palo seco y espaciada. */
val KickerStyle = androidx.compose.ui.text.TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 11.sp,
    letterSpacing = 1.3.sp,
)

/** Aurora: violeta claro de las etiquetas, el acento aclarado (se lee bien sobre negro con cualquier acento). */
val KickerTint: Color
    @Composable @ReadOnlyComposable
    get() = androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.primary, Color.White, KICKER_LIGHTEN)

/** Aurora: borde fino de las tarjetas y píldoras (blanco al 7 %). */
val CardEdge = Color.White.copy(alpha = 0.07f)

/** Aurora: pista apagada de anillos y arcos, y fondo de los círculos sin hacer. */
val TrackColor: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.onSurface.copy(alpha = TRACK_ALPHA)

private const val KICKER_LIGHTEN = 0.45f
private const val TRACK_ALPHA = 0.12f

/** Unidad de peso elegida en el móvil. */
val LocalWeightUnit = staticCompositionLocalOf { WeightUnit.KG }

/**
 * Colores del reloj para cada estilo del móvil. El fondo sigue negro (pantalla OLED, batería) también en los estilos
 * claros: del estilo se toman el acento y los contenedores.
 */
private fun wearColors(style: String, accent: String): ColorScheme {
    fun scheme(primary: Long, onPrimary: Long, container: Long, onContainer: Long, secondary: Long, onSecondary: Long, surface: Long) = ColorScheme(
        primary = Color(primary),
        onPrimary = Color(onPrimary),
        primaryContainer = Color(container),
        onPrimaryContainer = Color(onContainer),
        secondary = Color(secondary),
        onSecondary = Color(onSecondary),
        tertiary = Done,
        onTertiary = Color.Black,
        surfaceContainer = Color(surface),
    )
    val titanio = style == "TITANIO_BLANCO"
    // El reloj siempre es oscuro: Bento claro se ve como Bento
    val bento = style == "BENTO" || style == "BENTO_CLARO"
    // Aurora (el de serie, también si llega un nombre desconocido): violeta eléctrico sobre negro azulado
    val aurora = style == "AURORA" || style == "AURORA_CLARO" || style !in KnownStyles
    val surface = surfaceFor(aurora, titanio, bento)
    // Acento elegido en el móvil (con fondo negro siempre se usan sus tonos oscuros). El verde no se aplica en el
    // reloj: es el color de «hecho» y en la pantalla pequeña acción y hecho se confundirían
    return when (accent) {
        "AZUL" -> scheme(0xFF2F80FF, 0xFFFFFFFF, 0xFF0A2A5C, 0xFFD6E3FF, 0xFFFFB547, 0xFF2A1A00, surface)
        "MORADO" -> scheme(0xFF9B5CFF, 0xFFFFFFFF, 0xFF2E1260, 0xFFEBDDFF, 0xFFFFB547, 0xFF2A1A00, surface)
        "ROSA" -> scheme(0xFFFF3D8B, 0xFFFFFFFF, 0xFF5C0A2E, 0xFFFFD9E4, 0xFFFFB547, 0xFF2A1A00, surface)
        else -> if (aurora) {
            scheme(0xFF7656F5, 0xFFFFFFFF, 0xFF2A2142, 0xFFD9CFFF, 0xFFFFC857, 0xFF2B1D00, surface)
        } else if (bento) {
            // Bento: lima y récords en violeta, como en el móvil
            scheme(0xFFC8F25A, 0xFF141A00, 0xFF26301A, 0xFFE2FF9A, 0xFFCDBEF7, 0xFF1E1533, surface)
        } else if (titanio) {
            scheme(0xFFD9480F, 0xFFFFFFFF, 0xFF6B2A0A, 0xFFFFDBCA, 0xFFFFB547, 0xFF2A1A00, surface)
        } else {
            // Carbono
            scheme(0xFFE10600, 0xFFFFFFFF, 0xFF4A0703, 0xFFFFDAD5, 0xFFFFB547, 0xFF2A1A00, surface)
        }
    }
}

/** Fondo de tarjetas y botones de cada estilo. */
private fun surfaceFor(aurora: Boolean, titanio: Boolean, bento: Boolean): Long = when {
    aurora -> 0xFF15151F
    titanio -> 0xFF222326
    bento -> 0xFF17191C
    else -> 0xFF151517
}

/** Nombres de estilo que conoce el reloj; uno nuevo del móvil se ve como Aurora. */
private val KnownStyles = setOf("AURORA", "AURORA_CLARO", "BENTO", "BENTO_CLARO", "CARBONO", "TITANIO_BLANCO")

/** Material 3 para Wear OS con los colores del estilo elegido en el móvil. */
@Composable
fun BeStrongWearTheme(style: String = "AURORA", accent: String = "ORIGINAL", content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = wearColors(style, accent), typography = AuroraTypography, content = content)
}

/** Tipografía de Material para Wear con Space Grotesk en los títulos, las cifras y los textos curvos. */
private val AuroraTypography: Typography = Typography().run {
    fun TextStyle.g() = copy(fontFamily = SpaceGrotesk)
    copy(
        displayLarge = displayLarge.g(),
        displayMedium = displayMedium.g(),
        displaySmall = displaySmall.g(),
        titleLarge = titleLarge.g(),
        titleMedium = titleMedium.g(),
        titleSmall = titleSmall.g(),
        numeralExtraLarge = numeralExtraLarge.g(),
        numeralLarge = numeralLarge.g(),
        numeralMedium = numeralMedium.g(),
        numeralSmall = numeralSmall.g(),
        numeralExtraSmall = numeralExtraSmall.g(),
    )
}
