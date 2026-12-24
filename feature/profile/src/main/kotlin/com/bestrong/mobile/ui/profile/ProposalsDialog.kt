package com.bestrong.mobile.ui.profile

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bestrong.mobile.community.ProposalCategory
import com.bestrong.mobile.community.ProposalsInbox
import com.bestrong.mobile.shared.R
import kotlinx.coroutines.launch

/**
 * Buzón de ideas: proponer una mejora y ver las respuestas (se abre desde la pestaña Ideas, Perfil › Comunidad, el
 * resumen del entreno o las pantallas vacías). [initialCategory] e [initialTitle] dejan la propuesta empezada.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProposalsDialog(
    initialTab: Int = 0,
    initialCategory: ProposalCategory? = null,
    initialTitle: String = "",
    onDismiss: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Fondo opaco: el tema deja transparente el de Scaffold y se veía la pantalla de detrás
        com.bestrong.mobile.ui.theme.ScreenBackdrop {
            Scaffold(
                topBar = {
                    com.bestrong.mobile.ui.components.BackHeader(
                        stringResource(R.string.proposals_title),
                        onDismiss,
                        Modifier.statusBarsPadding().padding(horizontal = 20.dp),
                        backIcon = Icons.Default.Close,
                        backLabel = stringResource(R.string.action_close),
                    )
                },
            ) { padding ->
                Column(Modifier.padding(padding).fillMaxSize()) {
                    com.bestrong.mobile.ui.components.EnfoqueSegments(
                        listOf(stringResource(R.string.proposals_tab_new), stringResource(R.string.proposals_tab_mine)),
                        tab,
                        { tab = it },
                        Modifier.padding(horizontal = 20.dp),
                    )
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        val content = Modifier.widthIn(max = 720.dp).fillMaxWidth()
                        if (tab == 0) NewProposal(content, initialCategory, initialTitle, onSent = { tab = 1 }) else MyProposals(content)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewProposal(modifier: Modifier, initialCategory: ProposalCategory?, initialTitle: String, onSent: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    var title by rememberSaveable { mutableStateOf(initialTitle.take(80)) }
    var what by rememberSaveable { mutableStateOf("") }
    var how by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Column(modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Lightbulb, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
            }
            Text(stringResource(R.string.proposals_intro), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
        // De qué trata, con un toque (opcional): ayuda a entenderla y cambia el ejemplo del título
        Kicker(stringResource(R.string.ideas_cat_label))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ProposalCategory.entries.forEach { c ->
                val on = category == c
                FilterChip(
                    selected = on,
                    onClick = { category = if (on) null else c },
                    label = { Text(stringResource(c.label)) },
                    leadingIcon = if (on) {
                        { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }
                    } else {
                        null
                    },
                    shape = CircleShape,
                )
            }
        }
        OutlinedTextField(
            title,
            { title = it.take(80) },
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            label = { Text(stringResource(R.string.proposals_field_title)) },
            placeholder = { Text(stringResource(exampleTitle(category))) },
            singleLine = true,
        )
        OutlinedTextField(
            what,
            { what = it.take(3000) },
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            label = { Text(stringResource(R.string.proposals_field_what)) },
            placeholder = { Text(stringResource(R.string.ideas_example_what)) },
            minLines = 4,
        )
        OutlinedTextField(how, { how = it.take(3000) }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, label = { Text(stringResource(R.string.proposals_field_how)) }, minLines = 3)
        Text(stringResource(R.string.ideas_no_account), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Shield, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.proposals_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        error?.let { Text(errorText(it), color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                sending = true
                error = null
                scope.launch {
                    // La categoría va como primera línea del texto (el buzón no tiene un campo para ella)
                    val text = category?.let { "Tipo: ${it.tag}\n\n$what" } ?: what
                    val result = ProposalsApi.send(context, title, text, how)
                    sending = false
                    if (result.ok) {
                        title = ""
                        what = ""
                        how = ""
                        category = null
                        android.widget.Toast.makeText(context, R.string.proposals_sent, android.widget.Toast.LENGTH_LONG).show()
                        onSent()
                    } else {
                        error = result.error
                    }
                }
            },
            enabled = !sending && title.trim().length >= 4 && what.trim().length >= 10,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.large,
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(18.dp))
            Text(stringResource(R.string.proposals_send), Modifier.padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MyProposals(modifier: Modifier) {
    val context = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var proposals by remember { mutableStateOf<List<Proposal>?>(emptyList()) }
    LaunchedEffect(reload) {
        loading = true
        proposals = ProposalsApi.list(context)
        loading = false
        // Abiertas: las respuestas del equipo quedan vistas (se apaga el punto de la pestaña Ideas)
        proposals?.let { list -> ProposalsInbox.markSeen(context, list.associate { p -> p.number to p.messages.count { !it.fromUser } }) }
    }
    val list = proposals
    when {
        loading -> CircularProgressIndicator(Modifier.padding(32.dp))
        list == null -> Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.proposals_load_error))
            TextButton(onClick = { reload++ }) { Text(stringResource(R.string.proposals_retry)) }
        }
        list.isEmpty() -> Text(stringResource(R.string.proposals_empty), Modifier.padding(32.dp))
        else -> LazyColumn(modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list, key = { it.number }) { ProposalCard(it, onReplied = { reload++ }) }
        }
    }
}

@Composable
private fun ProposalCard(proposal: Proposal, onReplied: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reply by rememberSaveable(proposal.number) { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AuroraCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(proposal.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                StatusPill(proposal.status)
            }
            proposal.messages.forEach { m ->
                Text(
                    stringResource(if (m.fromUser) R.string.proposals_from_you else R.string.proposals_from_team),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (m.fromUser) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                )
                Text(m.text)
            }
            if (proposal.status == "necesita-info") {
                OutlinedTextField(reply, { reply = it.take(3000) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.proposals_reply_hint)) }, minLines = 2)
                error?.let { Text(errorText(it), color = MaterialTheme.colorScheme.error) }
                Button(
                    onClick = {
                        sending = true
                        error = null
                        scope.launch {
                            val result = ProposalsApi.reply(context, proposal.number, reply)
                            sending = false
                            if (result.ok) {
                                reply = ""
                                onReplied()
                            } else {
                                error = result.error
                            }
                        }
                    },
                    enabled = !sending && reply.trim().length >= 2,
                    modifier = Modifier.align(Alignment.End),
                ) { Text(stringResource(R.string.proposals_reply_send)) }
            }
        }
    }
}

/** Estado de una propuesta en una píldora: verde si ya está en la app, violeta si va adelante, gris si no. */
@Composable
private fun StatusPill(status: String) {
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = when (status) {
        "implementada" -> scheme.tertiaryContainer to com.bestrong.mobile.ui.theme.enfoque.done
        "aceptada", "en-desarrollo", "necesita-info" -> scheme.primaryContainer to scheme.onPrimaryContainer
        else -> scheme.surfaceContainerHigh to scheme.onSurfaceVariant
    }
    Text(
        statusText(status),
        Modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = fg,
        maxLines = 1,
    )
}

@StringRes
private fun exampleTitle(category: ProposalCategory?): Int = when (category) {
    ProposalCategory.EXERCISE -> R.string.ideas_example_exercise
    ProposalCategory.PROGRAM -> R.string.ideas_example_program
    ProposalCategory.DESIGN -> R.string.ideas_example_design
    ProposalCategory.BUG -> R.string.ideas_example_bug
    ProposalCategory.OTHER, null -> R.string.ideas_example_other
}

@Composable
private fun errorText(code: String): String = stringResource(
    when (code) {
        "limite" -> R.string.proposals_error_limit
        "corta" -> R.string.proposals_error_short
        else -> R.string.proposals_error_network
    },
)

@Composable
private fun statusText(status: String): String = stringResource(
    when (status) {
        "necesita-info" -> R.string.proposals_status_necesita_info
        "aceptada" -> R.string.proposals_status_aceptada
        "en-desarrollo" -> R.string.proposals_status_en_desarrollo
        "implementada" -> R.string.proposals_status_implementada
        "descartada" -> R.string.proposals_status_descartada
        "revision-humana" -> R.string.proposals_status_revision_humana
        else -> R.string.proposals_status_recibida
    },
)
