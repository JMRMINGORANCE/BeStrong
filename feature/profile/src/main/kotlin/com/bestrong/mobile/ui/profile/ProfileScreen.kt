package com.bestrong.mobile.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.util.formatWeight
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.SettingsDivider
import com.bestrong.mobile.ui.components.SettingsGroup
import com.bestrong.mobile.ui.components.SettingsNavRow
import com.bestrong.mobile.ui.components.formatDate

/** Lo que se abre dentro de Tú, encima de la lista. */
private enum class YouPage { RECORDS, SETTINGS }

/**
 * Tú (se abre desde el avatar de cualquier pestaña): quién eres en dos líneas, tus cifras del cuerpo y una lista
 * corta con Récords e hitos, Medidas, Ajustes y Comunidad.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    vm: ProfileViewModel,
    onOpenMeasurements: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onBack: () -> Unit,
    /** Página de Ajustes a abrir al llegar (nombre de la página, desde la búsqueda universal). */
    openSettingsPage: String? = null,
    onSettingsPageOpened: () -> Unit = {},
) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val measurements by vm.measurements.collectAsStateWithLifecycle()
    val advanced by vm.advanced.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    // Comunidad (ideas y avisos) y, encima, el buzón abierto en «Proponer» (0) o «Mis propuestas» (1); -1, cerrado
    var showCommunity by rememberSaveable { mutableStateOf(false) }
    var proposalsTab by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(-1) }
    if (showCommunity) CommunityDialog(onPropose = { proposalsTab = 0 }, onMine = { proposalsTab = 1 }) { showCommunity = false }
    if (proposalsTab >= 0) ProposalsDialog(initialTab = proposalsTab) { proposalsTab = -1 }
    // Cada vez que se vuelve a la pantalla (p. ej. tras cambiar permisos en Health Connect)
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        vm.refreshHealthConnect()
        onPauseOrDispose {}
    }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    var page by rememberSaveable { mutableStateOf<YouPage?>(null) }
    // Desde la búsqueda: a Ajustes (la página la abre [SettingsTab])
    LaunchedEffect(openSettingsPage) { if (openSettingsPage != null) page = YouPage.SETTINGS }
    androidx.activity.compose.BackHandler(enabled = page != null) { page = null }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            com.bestrong.mobile.ui.components.BackHeader(
                title = if (page == YouPage.SETTINGS) stringResource(R.string.settings) else null,
                onBack = { if (page != null) page = null else onBack() },
                modifier = Modifier.statusBarsPadding().padding(horizontal = 20.dp),
            ) {
                // Desde Tú, atajo a Ajustes arriba a la derecha (como en el diseño)
                if (page == null) {
                    com.bestrong.mobile.ui.components.SquareIconButton(Icons.Default.Settings, stringResource(R.string.aur_profile_open_settings), { page = YouPage.SETTINGS })
                }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (page) {
                YouPage.RECORDS -> item {
                    RecordsCard(stats.topOneRepMax, advanced, vm::exerciseOf, onOpenExercise)
                }
                YouPage.SETTINGS -> item {
                    SettingsTab(vm, Modifier.widthIn(max = 720.dp), openPage = openSettingsPage, onPageOpened = onSettingsPageOpened)
                }
                null -> youItems(
                    stats,
                    advanced.rank?.overall,
                    measurements,
                    unlocked = advanced.achievements.count { it.unlocked },
                    YouActions(
                        onRecords = { page = YouPage.RECORDS },
                        onMeasurements = onOpenMeasurements,
                        onSettings = { page = YouPage.SETTINGS },
                        onCommunity = { showCommunity = true },
                    ),
                )
            }
        }
    }
}

/** Lo que abre cada fila de Tú. */
private class YouActions(val onRecords: () -> Unit, val onMeasurements: () -> Unit, val onSettings: () -> Unit, val onCommunity: () -> Unit)

/** La portada de Tú: avatar y nombre, tus cifras, tu cuerpo y los dos grupos de filas. */
private fun androidx.compose.foundation.lazy.LazyListScope.youItems(
    stats: ProfileStats,
    rank: com.bestrong.core.stats.Rank?,
    measurements: List<com.bestrong.core.model.BodyMeasurement>,
    unlocked: Int,
    actions: YouActions,
) {
    item { YouHeader(stats.memberSinceEpochMs, rank) }
    item { YouStats(stats, unlocked) }
    item { YouBody(measurements) }
    item { YouMenu(actions) }
}

/** Avatar grande con su aro y «Tú» debajo, centrados; luego tu rango de fuerza y desde cuándo entrenas. */
@Composable
private fun YouHeader(memberSince: Long?, rank: com.bestrong.core.stats.Rank?) {
    val scheme = MaterialTheme.colorScheme
    val aurora = com.bestrong.mobile.ui.theme.isAurora
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Aurora: aro violeta que se desvanece alrededor de un círculo oscuro; los demás estilos, el círculo de acción
        val ring = if (aurora) {
            Modifier.border(4.dp, Brush.sweepGradient(listOf(scheme.primary, scheme.onPrimaryContainer, scheme.primary.copy(alpha = 0.15f), scheme.primary)), CircleShape)
                .padding(10.dp).clip(CircleShape).background(scheme.surfaceContainerHigh)
        } else {
            Modifier.clip(CircleShape).background(scheme.primary)
        }
        Box(Modifier.size(AVATAR).then(ring), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Person, null, Modifier.size(44.dp), tint = if (aurora) scheme.onSurface else scheme.onPrimary)
        }
        Text(
            stringResource(R.string.nav_you),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        if (memberSince != null || rank != null) {
            Row(
                Modifier.offset(y = (-6).dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rank?.let { com.bestrong.mobile.ui.components.RankChip(it) }
                if (memberSince != null) {
                    Text(
                        stringResource(R.string.aur_extra_member_since, memberSinceText(memberSince)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** «marzo de 2025» / «March 2025»: mes y año con el formato del idioma. */
@Composable
private fun memberSinceText(epochMs: Long): String {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    return remember(epochMs, locale) {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMMyyyy")
        java.time.Instant.ofEpochMilli(epochMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
            .format(java.time.format.DateTimeFormatter.ofPattern(pattern, locale))
    }
}

private val AVATAR = 112.dp

/** Entrenos, racha y logros en una tarjeta con tres columnas separadas por líneas finas. */
@Composable
private fun YouStats(stats: ProfileStats, unlocked: Int) {
    if (!stats.loaded) return
    AuroraCard(padding = 16.dp) {
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            YouStat("${stats.totalWorkouts}", null, stringResource(R.string.aur_profile_workouts), Modifier.weight(1f))
            StatDivider()
            YouStat("${stats.weeklyStreak}", stringResource(R.string.aur_profile_weeks_unit), stringResource(R.string.aur_profile_streak), Modifier.weight(1f))
            StatDivider()
            YouStat("$unlocked", null, stringResource(R.string.achievements), Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatDivider() {
    Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 6.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/** Una cifra de la tarjeta: el número grande (con unidad) y su nombre debajo; TalkBack lo lee de una vez. */
@Composable
private fun YouStat(value: String, unit: String?, label: String, modifier: Modifier = Modifier) {
    val spoken = "$label: $value" + unit?.let { " $it" }.orEmpty()
    Column(modifier.clearAndSetSemantics { contentDescription = spoken }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        BigFigure(value, unit, size = 24.sp)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** «Tu cuerpo»: peso, grasa y cintura de la medida más reciente de cada uno, con el cambio frente a la anterior. */
@Composable
private fun YouBody(list: List<com.bestrong.core.model.BodyMeasurement>) {
    val unit = com.bestrong.mobile.ui.components.LocalBodyUnit.current
    val latest = list.maxByOrNull { it.dateEpochMs }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BlockTitle(stringResource(R.string.aur_profile_your_body), trailing = latest?.let { com.bestrong.mobile.ui.components.formatShortDate(it.dateEpochMs) })
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val tile = Modifier.weight(1f).fillMaxHeight()
            BodyFigure(stringResource(R.string.enf_you_weight), list, { it.weightKg }, unit.label, { unit.format(it) }, tile)
            BodyFigure(stringResource(R.string.enf_you_fat), list, { it.bodyFatPct }, "%", ::formatWeight, tile)
            BodyFigure(stringResource(R.string.enf_you_waist), list, { it.waistCm }, "cm", ::formatWeight, tile)
        }
    }
}

/** Una tesela de «Tu cuerpo»: el último dato (o «—») y cuánto ha cambiado frente al anterior. */
@Composable
private fun BodyFigure(
    label: String,
    list: List<com.bestrong.core.model.BodyMeasurement>,
    field: (com.bestrong.core.model.BodyMeasurement) -> Double?,
    unit: String,
    format: (Double) -> String,
    modifier: Modifier = Modifier,
) {
    val values = list.sortedByDescending { it.dateEpochMs }.mapNotNull(field)
    val value = values.firstOrNull()
    val change = values.getOrNull(1)?.let { prev -> value!! - prev }
    val changeText = change?.let { c ->
        if (format(kotlin.math.abs(c)) == "0") stringResource(R.string.aur_profile_stable) else (if (c > 0) "↑ +" else "↓ −") + format(kotlin.math.abs(c)) + " " + unit
    }
    val spoken = "$label: " + (value?.let { format(it) + " " + unit } ?: "—") + changeText?.let { ", $it" }.orEmpty()
    Column(
        modifier.clearAndSetSemantics { contentDescription = spoken }.card(MaterialTheme.shapes.large).padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        BigFigure(value?.let(format) ?: "—", value?.let { unit }, size = 22.sp)
        changeText?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** Las filas de Tú en dos grupos: lo tuyo (récords y medidas) y la app (ideas y ajustes). */
@Composable
private fun YouMenu(actions: YouActions) {
    val none = androidx.compose.ui.graphics.Color.Unspecified
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsGroup(null) {
            // Récords en ámbar: el color de los récords
            SettingsNavRow(stringResource(R.string.records_milestones), Icons.Default.EmojiEvents, com.bestrong.mobile.ui.theme.enfoque.record, actions.onRecords, stringResource(R.string.enf_you_records_sub))
            SettingsDivider()
            SettingsNavRow(stringResource(R.string.measurements), Icons.Default.Straighten, none, actions.onMeasurements, stringResource(R.string.enf_you_measures_sub))
        }
        // Social sin servidor: tu perfil por enlace o QR (en violeta, la acción) y los perfiles de tus amigos
        val openSocial = LocalOpenSocial.current
        SettingsGroup(null) {
            SettingsNavRow(stringResource(R.string.social_share_profile), Icons.Default.QrCode2, MaterialTheme.colorScheme.primary, { openSocial(SocialPages.SHARE) }, stringResource(R.string.social_share_profile_sub))
            SettingsDivider()
            SettingsNavRow(stringResource(R.string.social_friends), Icons.Default.Group, none, { openSocial(SocialPages.FRIENDS) }, stringResource(R.string.social_friends_sub))
        }
        SettingsGroup(null) {
            SettingsNavRow(stringResource(R.string.community_tab), Icons.Default.Lightbulb, none, actions.onCommunity, stringResource(R.string.community_row_body))
            SettingsDivider()
            SettingsNavRow(stringResource(R.string.settings), Icons.Default.Settings, none, actions.onSettings, stringResource(R.string.enf_you_settings_sub))
        }
    }
}

/** Más días que esto sin copia (es semanal) es que algo falla: se avisa en rojo. */
private const val BACKUP_STALE_DAYS = 14L

/** Estado de la copia automática: apagada, carpeta perdida, última copia (en rojo si es vieja) o pendiente. */
@Composable
internal fun AutoBackupStatus(settings: com.bestrong.mobile.data.UserSettings) {
    val staleBefore = System.currentTimeMillis() - BACKUP_STALE_DAYS * 86_400_000L
    val error = MaterialTheme.colorScheme.error
    when {
        settings.backupFolderUri == null && settings.backupFolderLost -> Text(stringResource(R.string.auto_backup_lost), color = error)
        settings.backupFolderUri == null -> Text(stringResource(R.string.auto_backup_off))
        settings.lastBackupEpochMs in 1 until staleBefore -> Text(stringResource(R.string.auto_backup_stale, formatDate(settings.lastBackupEpochMs)), color = error)
        settings.lastBackupEpochMs > 0 -> Text(stringResource(R.string.auto_backup_last, formatDate(settings.lastBackupEpochMs)))
        else -> Text(stringResource(R.string.auto_backup_on))
    }
}

private val BACKUP_LIST_MAX_HEIGHT = 360.dp

/** Las copias automáticas de la carpeta (la más reciente primero): elegir una la lleva a la vista previa. */
@Composable
internal fun AutoBackupPicker(vm: ProfileViewModel) {
    val list by vm.autoBackups.collectAsStateWithLifecycle()
    val copies = list ?: return
    AlertDialog(
        onDismissRequest = { vm.autoBackups.value = null },
        title = { Text(stringResource(R.string.restore_latest)) },
        text = {
            Column(Modifier.heightIn(max = BACKUP_LIST_MAX_HEIGHT).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                copies.forEach { c ->
                    TextButton(onClick = { vm.autoBackups.value = null; vm.restoreBackup(c.uri) }, modifier = Modifier.fillMaxWidth()) {
                        // «2026-10-12 (1)»: copia repetida del mismo día, se enseña la fecha
                        val date = c.date.substringBefore(" (")
                        Text(c.workouts?.let { stringResource(R.string.auto_backup_item, date, it) } ?: date, Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.autoBackups.value = null }) { Text(stringResource(R.string.action_cancel)) } },
    )
}
