package com.bestrong.mobile.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bestrong.mobile.shared.R

/**
 * Contenido de «Comunidad» (Perfil): BeStrong se hace con las ideas de quien la usa (nació en Forocoches).
 * Explica cómo aportar y lleva al buzón de propuestas.
 */
@Composable
fun CommunitySection(onPropose: () -> Unit, onMine: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Aurora: proponer, lo más importante, en una tarjeta con la bombilla en violeta y el botón ancho
        AuroraCard(spacing = 14.dp) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Lightbulb, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.community_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(stringResource(R.string.community_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Button(onClick = onPropose, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = MaterialTheme.shapes.large) {
                Icon(Icons.Default.Lightbulb, null, Modifier.size(20.dp))
                Text(stringResource(R.string.proposals_open), Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onMine, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = MaterialTheme.shapes.large) {
                Text(stringResource(R.string.proposals_tab_mine), color = androidx.compose.material3.LocalContentColor.current)
            }
        }
        AuroraCard(spacing = 14.dp) {
            Text(
                stringResource(R.string.community_how),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Step(Icons.Default.Lightbulb, R.string.community_step1)
            Step(Icons.Default.Forum, R.string.community_step2)
            Step(Icons.Default.RocketLaunch, R.string.community_step3)
            Step(Icons.Default.TrackChanges, R.string.community_step4)
        }
    }
}

@Composable
private fun Step(icon: ImageVector, text: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        com.bestrong.mobile.ui.components.IconTile(icon, androidx.compose.ui.graphics.Color.Unspecified)
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/**
 * Pantalla «Comunidad» (desde la fila de Perfil): cómo aportar, el buzón de ideas y los avisos del equipo.
 * Los avisos son los últimos que trajo [AnnouncementsWorker][com.bestrong.mobile.notify.AnnouncementsWorker]:
 * abrirla no pide nada a la red.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CommunityDialog(onPropose: () -> Unit, onMine: () -> Unit, onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val announcements = androidx.compose.runtime.remember { com.bestrong.mobile.notify.AnnouncementsWorker.cached(context) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        // Fondo opaco: el tema deja transparente el de Scaffold y se veía la pantalla de detrás
        com.bestrong.mobile.ui.theme.ScreenBackdrop {
            androidx.compose.material3.Scaffold(
                topBar = {
                    com.bestrong.mobile.ui.components.BackHeader(
                        stringResource(R.string.community_tab),
                        onDismiss,
                        Modifier.statusBarsPadding().padding(horizontal = 20.dp),
                        backIcon = Icons.Default.Close,
                        backLabel = stringResource(R.string.action_close),
                    )
                },
            ) { padding ->
                Box(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.widthIn(max = 720.dp).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CommunitySection(onPropose, onMine)
                        CommunityIdeasPanel()
                        AnnouncementsPanel(announcements)
                    }
                }
            }
        }
    }
}

/** Avisos del equipo, el más reciente primero; sin ninguno, se explica dónde llegarán. */
@Composable
internal fun AnnouncementsPanel(list: List<com.bestrong.mobile.notify.Announcement>) {
    AuroraCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                com.bestrong.mobile.ui.components.IconTile(Icons.Default.Campaign, androidx.compose.ui.graphics.Color.Unspecified)
                Text(
                    stringResource(R.string.community_announcements),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() },
                )
            }
            if (list.isEmpty()) {
                Text(stringResource(R.string.community_announcements_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            list.forEach { a ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(a.title.ifEmpty { stringResource(R.string.notif_announcement_title) }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(a.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
