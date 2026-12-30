package com.bestrong.mobile.ui.profile

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.model.Routine
import com.bestrong.mobile.data.Friend
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.BackHeader
import com.bestrong.mobile.ui.components.SquareIconButton
import com.bestrong.mobile.ui.components.formatShortDate

/** Abre una página social ([SocialPages]) desde Tú; la app la conecta con su navegación. */
val LocalOpenSocial = compositionLocalOf<(String) -> Unit> { {} }

/**
 * Social sin servidor: «Compartir mi perfil» (tarjeta, QR, enlace e imagen), la lista de Amigos y el perfil de un amigo
 * (abierto desde la lista o desde un enlace [link] bestrong://profile?d=…).
 */
@Composable
fun SocialScreen(vm: SocialViewModel, page: String, link: String?, onBack: () -> Unit, onStartRoutine: (Routine) -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val friends by vm.friends.collectAsStateWithLifecycle()
    val openKey by vm.openFriend.collectAsStateWithLifecycle()
    val friend = friends.firstOrNull { it.key == openKey }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(link) { link?.let(vm::importLink) }
    androidx.activity.compose.BackHandler(enabled = friend != null && page == SocialPages.FRIENDS) { vm.openFriend.value = null }
    var confirmRemove by remember { mutableStateOf<Friend?>(null) }
    // Perfil o Comparar: cada amigo se abre en su perfil
    var friendTab by androidx.compose.runtime.saveable.rememberSaveable(openKey) { androidx.compose.runtime.mutableIntStateOf(0) }
    confirmRemove?.let { f -> RemoveFriendDialog(f, onConfirm = { vm.removeFriend(f.key); confirmRemove = null }, onDismiss = { confirmRemove = null }) }
    val title = when {
        page == SocialPages.SHARE -> stringResource(R.string.social_share_profile)
        friend != null -> stringResource(R.string.social_profile_of, friend.profile.name)
        else -> stringResource(R.string.social_friends)
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            BackHeader(title, onBack = { if (friend != null && page == SocialPages.FRIENDS) vm.openFriend.value = null else onBack() }, Modifier.statusBarsPadding().padding(horizontal = 20.dp)) {
                if (friend != null && page == SocialPages.FRIENDS) SquareIconButton(Icons.Default.PersonRemove, stringResource(R.string.social_remove), { confirmRemove = friend })
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val wide = Modifier.widthIn(max = 640.dp)
            when {
                page == SocialPages.SHARE -> shareProfileItems(vm, wide)
                friend != null -> friendProfileItems(friend.profile, wide, vm, onStartRoutine, friendTab) { friendTab = it }
                else -> friendsItems(friends, wide, onOpen = { vm.openFriend.value = it.key }, onLink = vm::importLink)
            }
        }
    }
}

@Composable
private fun RemoveFriendDialog(friend: Friend, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.social_remove)) },
        text = { Text(stringResource(R.string.social_remove_confirm, friend.profile.name)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.social_remove)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Amigos: escanear un QR o pegar un enlace, y los perfiles guardados (el último abierto primero). */
private fun LazyListScope.friendsItems(friends: List<Friend>, modifier: Modifier, onOpen: (Friend) -> Unit, onLink: (String) -> Unit) {
    item { AddFriendButtons(modifier, onLink) }
    if (friends.isEmpty()) {
        item {
            Text(
                stringResource(R.string.social_friends_empty),
                modifier.fillMaxWidth().padding(vertical = 24.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    items(friends, key = { it.key }) { f -> FriendRow(f, modifier) { onOpen(f) } }
}

@Composable
private fun AddFriendButtons(modifier: Modifier, onLink: (String) -> Unit) {
    val context = LocalContext.current
    val scan = qrScanner(onLink)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BlockTitle(stringResource(R.string.social_add_friend))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = scan, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.QrCodeScanner, null, Modifier.size(18.dp))
                ButtonLabel(stringResource(R.string.social_scan))
            }
            OutlinedButton(onClick = { clipboardText(context)?.let(onLink) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.ContentPaste, null, Modifier.size(18.dp))
                ButtonLabel(stringResource(R.string.social_paste))
            }
        }
    }
}

/** El texto del portapapeles (un enlace de perfil copiado de un chat), si hay. */
private fun clipboardText(context: Context): String? =
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.primaryClip?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)?.coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }

/**
 * El escáner de QR de Google Play services (el mismo que el de códigos de barras de Comida): abre su propia cámara y
 * solo devuelve el texto, sin permiso de cámara.
 */
@Composable
private fun qrScanner(onText: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    return {
        val options = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE)
            .build()
        com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { code -> code.rawValue?.let(onText) }
    }
}

/** Un amigo en la lista: inicial, nombre, entrenos y cuándo se actualizó. */
@Composable
private fun FriendRow(friend: Friend, modifier: Modifier, onClick: () -> Unit) {
    val p = friend.profile
    AuroraCard(modifier, padding = 14.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialAvatar(p.name, 48.dp)
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val updated = stringResource(R.string.social_updated, formatShortDate(p.createdAtEpochMs.takeIf { it > 0 } ?: friend.openedAtEpochMs))
                Text(
                    pluralStringResource(R.plurals.social_workouts_count, p.totals.workouts, p.totals.workouts) + " · " + updated,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RankSlot(p.rankId)
        }
    }
}

/** Círculo con la inicial del nombre y el aro violeta de Aurora (como el avatar de Tú). */
@Composable
internal fun InitialAvatar(name: String, size: Dp) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(size)
            .border(2.dp, Brush.sweepGradient(listOf(scheme.primary, scheme.onPrimaryContainer, scheme.primary.copy(alpha = 0.15f), scheme.primary)), CircleShape)
            .padding(4.dp).clip(CircleShape).background(scheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.trim().take(1).uppercase(), fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp, color = scheme.onSurface)
    }
}

/** El rango por levantamientos del perfil compartido, con su insignia; sin rango (o de una versión futura) no ocupa nada. */
@Composable
internal fun RankSlot(rankId: String?, modifier: Modifier = Modifier) {
    val rank = com.bestrong.core.stats.Rank.fromId(rankId) ?: return
    com.bestrong.mobile.ui.components.RankChip(rank, modifier)
}

/** Texto de un botón con icono: separado del icono, en una línea. */
@Composable
internal fun ButtonLabel(text: String) {
    androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
    // Dos líneas con letra grande: «Escanear QR» no se queda en «Escane…»
    Text(text, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}
