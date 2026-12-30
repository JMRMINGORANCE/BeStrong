package com.bestrong.mobile.ui.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.mobile.share.ProfileShare
import com.bestrong.mobile.share.RoutineShare
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.formatShortDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** «Compartir mi perfil»: tu nombre (la primera vez), la tarjeta tal y como la verán, el QR y los dos botones. */
internal fun LazyListScope.shareProfileItems(vm: SocialViewModel, modifier: Modifier) {
    item { ShareProfileBody(vm, modifier) }
}

@Composable
private fun ShareProfileBody(vm: SocialViewModel, modifier: Modifier) {
    val name by vm.name.collectAsStateWithLifecycle()
    val mine by vm.myProfile.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (name.isBlank() || editing) {
            NameCard(name) { vm.setName(it); editing = false }
            return@Column
        }
        val me = mine ?: return@Column
        PreviewCard(me.profile, onEditName = { editing = true })
        QrCard(me.link)
        ShareButtons(me)
    }
}

/** «Tu nombre»: así te verán tus amigos (se guarda en Ajustes y viaja en las copias). */
@Composable
private fun NameCard(current: String, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(current) }
    AuroraCard(spacing = 12.dp) {
        Text(stringResource(R.string.social_name_needed), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(NAME_MAX) },
            label = { Text(stringResource(R.string.social_your_name)) },
            supportingText = { Text(stringResource(R.string.social_name_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { onSave(text) }, enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.social_save)) }
    }
}

private const val NAME_MAX = 40
private const val PREVIEW_RECORDS = 3
private const val PREVIEW_WORKOUTS = 3

/** La tarjeta que verán: nombre, rango, totales, los mejores récords y los últimos entrenos. */
@Composable
private fun PreviewCard(profile: com.bestrong.core.io.SharedProfile, onEditName: () -> Unit) {
    Box {
        ProfileHeader(profile)
        IconButton(onClick = onEditName, modifier = Modifier.align(Alignment.TopEnd)) { Icon(Icons.Default.Edit, stringResource(R.string.social_edit_name)) }
    }
    TotalsCard(profile)
    if (profile.records.isNotEmpty()) RecordsList(profile.records, limit = PREVIEW_RECORDS)
    if (profile.recent.isNotEmpty()) {
        AuroraCard(padding = 16.dp, spacing = 8.dp) {
            Kicker(stringResource(R.string.social_recent))
            profile.recent.take(PREVIEW_WORKOUTS).forEach { w ->
                val date = w.date.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(w.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatShortDate(date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** El QR grande sobre blanco (se lee mejor), con cómo escanearlo debajo. */
@Composable
private fun QrCard(link: String) {
    val qr by produceState<ImageBitmap?>(null, link) { value = withContext(Dispatchers.Default) { RoutineShare.qr(link).asImageBitmap() } }
    AuroraCard(padding = 18.dp, spacing = 12.dp) {
        Box(
            Modifier.align(Alignment.CenterHorizontally).widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f)
                .background(Color.White, MaterialTheme.shapes.large).padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            qr?.let { Image(it, stringResource(R.string.social_qr_desc), Modifier.fillMaxWidth().aspectRatio(1f)) }
        }
        Text(
            stringResource(R.string.social_qr_hint),
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** «Compartir enlace» (violeta, la acción principal) y «Compartir imagen» (tarjeta + QR en PNG). */
@Composable
private fun ShareButtons(me: MyProfile) {
    val context = LocalContext.current
    val unit = LocalWeightUnit.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { ProfileShare.shareLink(context, me.profile) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Share, null, Modifier.size(18.dp))
            ButtonLabel(stringResource(R.string.social_share_link))
        }
        OutlinedButton(onClick = { ProfileShare.shareImage(context, me.profile, unit) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Image, null, Modifier.size(18.dp))
            ButtonLabel(stringResource(R.string.social_share_image))
        }
    }
}
