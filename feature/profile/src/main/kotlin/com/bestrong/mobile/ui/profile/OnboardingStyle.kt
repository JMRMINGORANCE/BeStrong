package com.bestrong.mobile.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.AccentPicker
import com.bestrong.mobile.ui.components.STYLE_CARD_MIN_WIDTH
import com.bestrong.mobile.ui.components.StyleGrid
import com.bestrong.mobile.ui.help.BrandMark
import com.bestrong.mobile.ui.help.onbCard
import com.bestrong.mobile.ui.help.onbGlow
import com.bestrong.mobile.ui.theme.kickerCase

/**
 * Primer arranque, tras los permisos: elegir el estilo visual de la app y del reloj y su color de acento. Al tocar uno la app cambia al
 * momento (se ve cómo queda); se puede cambiar cuando se quiera en Ajustes → Apariencia.
 */
@Composable
fun OnboardingStyleDialog(vm: ProfileViewModel, onDone: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    Dialog(
        onDismissRequest = onDone,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            Modifier.fillMaxSize(),
            color = com.bestrong.mobile.ui.theme.LocalScreenColor.current,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Column(Modifier.fillMaxSize().onbGlow().systemBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp)) {
                androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) { BrandMark() }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    WelcomeBento()
                    // Título grande a la izquierda (rediseño Aurora), como el resto de la bienvenida
                    Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.style_onb_title),
                            style = MaterialTheme.typography.headlineLarge,
                            fontSize = 30.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.8).sp,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            stringResource(R.string.style_onb_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BoxWithConstraints(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                        val columns = (maxWidth / STYLE_CARD_MIN_WIDTH).toInt().coerceIn(2, 3)
                        StyleGrid(settings.appearance.style, { st -> vm.updateSettings { it.copy(appearance = it.appearance.copy(style = st)) } }, columns = columns, accent = settings.appearance.accent)
                    }
                    // Color de la app sobre el estilo elegido
                    Text(
                        stringResource(R.string.propuesta3_accent_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(top = 8.dp).semantics { heading() },
                    )
                    AccentPicker(settings.appearance.style, settings.appearance.accent, { ac -> vm.updateSettings { it.copy(appearance = it.appearance.copy(accent = ac)) } })
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)) {
                    Text(stringResource(R.string.onb_perm_continue), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** Bienvenida del rediseño (Aurora y Bento): qué es nuevo (estilo, cinco pestañas y comunidad) antes de elegir estilo. */
@Composable
private fun WelcomeBento() {
    Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        com.bestrong.mobile.ui.components.HeroBlock(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.welcome_kicker).kickerCase(), style = com.bestrong.mobile.ui.theme.KickerStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(R.string.welcome_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.welcome_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WelcomeTile(R.string.welcome_tabs_title, R.string.welcome_tabs_body, Modifier.weight(1f))
            WelcomeTile(R.string.welcome_community_title, R.string.welcome_community_body, Modifier.weight(1f))
        }
    }
}

@Composable
private fun WelcomeTile(title: Int, body: Int, modifier: Modifier) {
    Column(modifier.fillMaxHeight().onbCard(MaterialTheme.shapes.large)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
