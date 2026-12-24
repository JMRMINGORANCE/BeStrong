package com.bestrong.mobile.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bestrong.mobile.data.AccentColor
import com.bestrong.mobile.data.VisualStyle
import com.bestrong.mobile.shared.R

/**
 * Los estilos visuales que el usuario puede elegir (Ajustes → Apariencia, o al empezar):
 * - Aurora (el de serie, oscuro o claro): violeta eléctrico, brillo de fondo y tarjetas muy redondeadas.
 * - Bento: teselas grafito con lima y récords en violeta.
 * - Carbono: negro mate y rojo de acción.
 * - Titanio Blanco: titanio claro con naranja internacional.
 * En todos el color significa algo: primary = acción, tertiary = hecho, secondary = récord (ver [enfoque]).
 */
internal fun styleScheme(style: VisualStyle): ColorScheme = when (style) {
    VisualStyle.AURORA -> AuroraScheme
    VisualStyle.AURORA_CLARO -> AuroraLightScheme
    VisualStyle.BENTO -> BentoScheme
    VisualStyle.BENTO_CLARO -> BentoLightScheme
    VisualStyle.CARBONO -> darkColorScheme(
        primary = Color(0xFFE10600),
        onPrimary = Color.White,
        primaryContainer = Color(0xFF4A0703),
        onPrimaryContainer = Color(0xFFFFDAD5),
        secondary = Color(0xFFFFB547),
        onSecondary = Color(0xFF2A1A00),
        secondaryContainer = Color(0xFFE10600),
        onSecondaryContainer = Color.White,
        tertiary = Color(0xFF00D26A),
        onTertiary = Color(0xFF00210F),
        tertiaryContainer = Color(0xFF0B3F24),
        onTertiaryContainer = Color(0xFFB8F5D0),
        background = Color(0xFF0B0B0C),
        onBackground = Color(0xFFF4F4F2),
        surface = Color(0xFF0B0B0C),
        onSurface = Color(0xFFF4F4F2),
        surfaceVariant = Color(0xFF1F1F22),
        onSurfaceVariant = Color(0xFFA6A7AB),
        surfaceContainerLowest = Color(0xFF060607),
        surfaceContainerLow = Color(0xFF121214),
        surfaceContainer = Color(0xFF151517),
        surfaceContainerHigh = Color(0xFF1F1F22),
        surfaceContainerHighest = Color(0xFF29292D),
        outline = Color(0xFF3A3A3F),
        outlineVariant = Color(0xFF26262A),
        error = Color(0xFFFF6B6B),
    )
    VisualStyle.TITANIO_BLANCO -> lightColorScheme(
        primary = Color(0xFFD9480F),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDBCA),
        onPrimaryContainer = Color(0xFF3A1000),
        secondary = Color(0xFFB7791F),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD9480F),
        onSecondaryContainer = Color.White,
        tertiary = Color(0xFF2E7D45),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFD3EEDC),
        onTertiaryContainer = Color(0xFF0D3A1B),
        background = Color(0xFFECEBE7),
        onBackground = Color(0xFF1D1F22),
        surface = Color(0xFFECEBE7),
        onSurface = Color(0xFF1D1F22),
        surfaceVariant = Color(0xFFE3E2DE),
        onSurfaceVariant = Color(0xFF55585D),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF4F3F0),
        surfaceContainer = Color(0xFFF9F9F7),
        surfaceContainerHigh = Color(0xFFE3E2DE),
        surfaceContainerHighest = Color(0xFFD9D8D3),
        outline = Color(0xFFB2B1AC),
        outlineVariant = Color(0xFFD3D2CD),
    )
}

/**
 * Aurora: negro azulado con tarjetas casi negras de borde fino; violeta eléctrico para la acción, verde menta para lo
 * hecho y ámbar para los récords. El violeta del botón deja el texto blanco por encima de 4,5:1.
 */
private val AuroraScheme = darkColorScheme(
    primary = Color(0xFF7656F5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2A2142),
    onPrimaryContainer = Color(0xFFD9CFFF),
    secondary = Color(0xFFFFC857),
    onSecondary = Color(0xFF2B1D00),
    secondaryContainer = Color(0xFF7656F5),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF4ADE9A),
    onTertiary = Color(0xFF0B2A1B),
    tertiaryContainer = Color(0xFF10251B),
    onTertiaryContainer = Color(0xFFB9F5D6),
    background = Color(0xFF0B0B12),
    onBackground = Color(0xFFF5F5FA),
    surface = Color(0xFF0B0B12),
    onSurface = Color(0xFFF5F5FA),
    surfaceVariant = Color(0xFF22222F),
    onSurfaceVariant = Color(0xFFA3A3BA),
    surfaceContainerLowest = Color(0xFF07070C),
    surfaceContainerLow = Color(0xFF111119),
    surfaceContainer = Color(0xFF15151F),
    surfaceContainerHigh = Color(0xFF1C1C29),
    surfaceContainerHighest = Color(0xFF26263A),
    outline = Color(0xFF3A3A50),
    outlineVariant = Color(0xFF20202C),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3A0A0A),
)

/** Aurora claro: lavanda muy suave con tarjetas blancas; el mismo violeta, y verde y ámbar oscurecidos para leerse. */
private val AuroraLightScheme = lightColorScheme(
    primary = Color(0xFF6243E8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E3FF),
    onPrimaryContainer = Color(0xFF22126B),
    secondary = Color(0xFF9A6200),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF6243E8),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF13804F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD4F3E3),
    onTertiaryContainer = Color(0xFF053520),
    background = Color(0xFFF4F3FA),
    onBackground = Color(0xFF15141F),
    surface = Color(0xFFF4F3FA),
    onSurface = Color(0xFF15141F),
    surfaceVariant = Color(0xFFE8E6F2),
    onSurfaceVariant = Color(0xFF5A5870),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF9FE),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEEECF7),
    surfaceContainerHighest = Color(0xFFE3E0F0),
    outline = Color(0xFF8E8BA3),
    outlineVariant = Color(0xFFE2E0EC),
    error = Color(0xFFB3261E),
    onError = Color.White,
)

/** Bento: teselas grafito sobre casi negro; lima para la acción y lo hecho, violeta para los récords. */
private val BentoScheme = darkColorScheme(
    primary = Color(0xFFC8F25A),
    onPrimary = Color(0xFF141A00),
    primaryContainer = Color(0xFF26301A),
    onPrimaryContainer = Color(0xFFE2FF9A),
    secondary = Color(0xFFCDBEF7),
    onSecondary = Color(0xFF1E1533),
    secondaryContainer = Color(0xFFC8F25A),
    onSecondaryContainer = Color(0xFF141A00),
    tertiary = Color(0xFFB4E35A),
    onTertiary = Color(0xFF141A00),
    tertiaryContainer = Color(0xFF26301A),
    onTertiaryContainer = Color(0xFFE2FF9A),
    background = Color(0xFF0C0D0F),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF0C0D0F),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF212429),
    onSurfaceVariant = Color(0xFFA1A6AF),
    surfaceContainerLowest = Color(0xFF08090A),
    surfaceContainerLow = Color(0xFF131518),
    surfaceContainer = Color(0xFF17191C),
    surfaceContainerHigh = Color(0xFF212429),
    surfaceContainerHighest = Color(0xFF2B2F35),
    outline = Color(0xFF3A3F46),
    outlineVariant = Color(0xFF2B2F35),
    error = Color(0xFFFF8F8F),
    onError = Color(0xFF3A0A0A),
)

/**
 * Bento claro: fondo hueso con teselas blancas; los bloques de acción en oliva casi negro con el lima como texto (el
 * lima sobre claro no se leería). Lo hecho en verde y los récords en violeta, ambos legibles sobre blanco.
 */
private val BentoLightScheme = lightColorScheme(
    primary = Color(0xFF2B3700),
    onPrimary = Color(0xFFC8F25A),
    primaryContainer = Color(0xFFE6F7B8),
    onPrimaryContainer = Color(0xFF1F2A00),
    secondary = Color(0xFF5B3FC4),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC8F25A),
    onSecondaryContainer = Color(0xFF141A00),
    tertiary = Color(0xFF3F6A00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDDF3A8),
    onTertiaryContainer = Color(0xFF1F2A00),
    background = Color(0xFFF2F1EC),
    onBackground = Color(0xFF141414),
    surface = Color(0xFFF2F1EC),
    onSurface = Color(0xFF141414),
    surfaceVariant = Color(0xFFE6E5DF),
    onSurfaceVariant = Color(0xFF55575B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F7F3),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFECEBE5),
    surfaceContainerHighest = Color(0xFFE2E1DA),
    outline = Color(0xFF8E9094),
    outlineVariant = Color(0xFFDCDBD4),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
)

/** Tonos de un acento: el color, el texto encima, su contenedor y el texto del contenedor. */
private class AccentTones(val main: Long, val on: Long, val container: Long, val onContainer: Long)

/** Tonos del acento para el estilo oscuro (Carbono) o claro (Titanio Blanco); null = el del estilo. */
private fun accentTones(accent: AccentColor, dark: Boolean): AccentTones? = when (accent) {
    AccentColor.ORIGINAL -> null
    AccentColor.AZUL -> if (dark) AccentTones(0xFF2F80FF, 0xFFFFFFFF, 0xFF0A2A5C, 0xFFD6E3FF) else AccentTones(0xFF1F5FD6, 0xFFFFFFFF, 0xFFD8E2FF, 0xFF001A41)
    AccentColor.VERDE -> if (dark) AccentTones(0xFF00C46A, 0xFF00210F, 0xFF0B3F24, 0xFFB8F5D0) else AccentTones(0xFF1E8E4E, 0xFFFFFFFF, 0xFFD3EEDC, 0xFF0D3A1B)
    AccentColor.MORADO -> if (dark) AccentTones(0xFF9B5CFF, 0xFFFFFFFF, 0xFF2E1260, 0xFFEBDDFF) else AccentTones(0xFF6B3FD4, 0xFFFFFFFF, 0xFFE8DDFF, 0xFF21005D)
    AccentColor.ROSA -> if (dark) AccentTones(0xFFFF3D8B, 0xFFFFFFFF, 0xFF5C0A2E, 0xFFFFD9E4) else AccentTones(0xFFC2185B, 0xFFFFFFFF, 0xFFFFD9E2, 0xFF3E001D)
}

/**
 * La paleta del estilo con el acento elegido: cambia la acción (primary y sus contenedores) y deja igual récord y
 * fondo. Con el acento verde, «hecho» (tertiary, verde) pasa a azul cian para que acción y hecho no se confundan.
 */
internal fun styleScheme(style: VisualStyle, accent: AccentColor): ColorScheme {
    val base = styleScheme(style)
    val t = accentTones(accent, style.dark) ?: return base
    val withAccent = base.copy(
        primary = Color(t.main),
        onPrimary = Color(t.on),
        primaryContainer = Color(t.container),
        onPrimaryContainer = Color(t.onContainer),
        secondaryContainer = Color(t.main),
        onSecondaryContainer = Color(t.on),
    )
    return when {
        accent != AccentColor.VERDE -> withAccent
        style.dark -> withAccent.copy(tertiary = Color(0xFF3DB8FF), onTertiary = Color(0xFF00213A), tertiaryContainer = Color(0xFF0A3550), onTertiaryContainer = Color(0xFFCDEBFF))
        else -> withAccent.copy(tertiary = Color(0xFF0B6E99), onTertiary = Color.White, tertiaryContainer = Color(0xFFCDE8F5), onTertiaryContainer = Color(0xFF00293D))
    }
}

/** Color con el que se pinta cada acento en el selector (el del estilo para [AccentColor.ORIGINAL]). */
fun accentSwatch(style: VisualStyle, accent: AccentColor): Color = styleScheme(style, accent).primary

/** Letra de los títulos y las cifras grandes de cada estilo (el cuerpo sigue con la del sistema, más legible). */
internal fun styleDisplayFont(style: VisualStyle): FontFamily = when (style) {
    VisualStyle.AURORA, VisualStyle.AURORA_CLARO, VisualStyle.BENTO, VisualStyle.BENTO_CLARO -> BentoFont
    VisualStyle.CARBONO -> FontFamily(Font(R.font.style_carbono_bold, FontWeight.Bold), Font(R.font.style_carbono_black, FontWeight.Black))
    VisualStyle.TITANIO_BLANCO -> FontFamily(Font(R.font.style_titanio_semibold, FontWeight.SemiBold), Font(R.font.style_titanio_extrabold, FontWeight.ExtraBold))
}

/** Space Grotesk: la letra de Bento y Aurora, en títulos y también en el cuerpo (grotesca geométrica, cifras claras). */
private val BentoFont = FontFamily(
    Font(R.font.style_bento_regular, FontWeight.Normal),
    Font(R.font.style_bento_medium, FontWeight.Medium),
    Font(R.font.style_bento_bold, FontWeight.SemiBold),
    Font(R.font.style_bento_bold, FontWeight.Bold),
    Font(R.font.style_bento_bold, FontWeight.ExtraBold),
    Font(R.font.style_bento_bold, FontWeight.Black),
)

/** Letra del cuerpo del estilo: Bento y Aurora llevan la suya en todo; los demás, la del sistema (null). */
internal fun styleBodyFont(style: VisualStyle): FontFamily? = if (style.isSoft) BentoFont else null

/** Pone la letra del estilo en los títulos (display, headline y title). */
internal fun Typography.withDisplayFont(family: FontFamily?): Typography {
    if (family == null) return this
    fun TextStyle.f() = copy(fontFamily = family)
    return copy(
        displayLarge = displayLarge.f(),
        displayMedium = displayMedium.f(),
        displaySmall = displaySmall.f(),
        headlineLarge = headlineLarge.f(),
        headlineMedium = headlineMedium.f(),
        headlineSmall = headlineSmall.f(),
        titleLarge = titleLarge.f(),
    )
}

/** Esquinas: Aurora y Bento muy redondeadas (teselas); Carbono más secas (instrumento); Titanio Blanco algo más suaves. */
internal fun styleShapes(style: VisualStyle): Shapes = when (style) {
    VisualStyle.AURORA, VisualStyle.AURORA_CLARO -> shapes(12, 16, 20, 24, 28)
    VisualStyle.BENTO, VisualStyle.BENTO_CLARO -> shapes(10, 14, 18, 24, 28)
    VisualStyle.CARBONO -> shapes(6, 8, 10, 12, 16)
    VisualStyle.TITANIO_BLANCO -> shapes(8, 10, 14, 18, 24)
}

private fun shapes(xs: Int, s: Int, m: Int, l: Int, xl: Int) = Shapes(
    extraSmall = RoundedCornerShape(xs.dp),
    small = RoundedCornerShape(s.dp),
    medium = RoundedCornerShape(m.dp),
    large = RoundedCornerShape(l.dp),
    extraLarge = RoundedCornerShape(xl.dp),
)

/** Muestra de colores para el selector de estilo: fondo, tarjeta, acento y texto. */
data class StyleSwatch(val background: Color, val card: Color, val accent: Color, val text: Color, val muted: Color)

fun styleSwatch(style: VisualStyle, accent: AccentColor = AccentColor.ORIGINAL): StyleSwatch {
    val s = styleScheme(style, accent)
    return StyleSwatch(s.background, s.surfaceContainer, s.primary, s.onSurface, s.onSurfaceVariant)
}

/** La letra de títulos del estilo (para enseñar el nombre de cada uno con la suya en el selector). */
fun styleTitleFont(style: VisualStyle): FontFamily = styleDisplayFont(style)
