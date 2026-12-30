package com.bestrong.mobile.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.SportsGymnastics
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.library.TrainingProgram
import com.bestrong.core.model.Routine
import com.bestrong.core.training.BodyFocus
import com.bestrong.core.training.CareZone
import com.bestrong.core.training.FocusArea
import com.bestrong.core.training.Goal
import com.bestrong.core.training.HomeGear
import com.bestrong.core.training.HomeGearRules
import com.bestrong.core.training.PeriodizedProgram
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.ExerciseThumbStrip
import com.bestrong.mobile.ui.components.MetaPill
import com.bestrong.mobile.ui.components.Panel
import com.bestrong.mobile.ui.components.SectionHeader
import com.bestrong.mobile.ui.components.brandGradient
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.KickerStyle
import com.bestrong.mobile.ui.theme.kickerCase

/** Cada objetivo con su icono, nombre y explicación corta. */
private data class GoalOption(val goal: Goal, val icon: ImageVector, val title: Int, val body: Int)

private val GOALS = listOf(
    GoalOption(Goal.HYPERTROPHY, Icons.Default.FitnessCenter, R.string.goal_muscle, R.string.goal_hypertrophy_desc),
    // Ganar músculo y perder grasa a la vez, justo después de ganar músculo (el más parecido)
    GoalOption(Goal.RECOMPOSITION, Icons.Default.Balance, R.string.goal_recomposition, R.string.goal_recomposition_desc),
    GoalOption(Goal.STRENGTH, Icons.Default.SportsGymnastics, R.string.goal_strength, R.string.goal_strength_desc),
    GoalOption(Goal.FAT_LOSS, Icons.Default.LocalFireDepartment, R.string.goal_fat_loss, R.string.goal_fat_loss_desc),
    GoalOption(Goal.ENDURANCE, Icons.AutoMirrored.Filled.DirectionsRun, R.string.goal_endurance, R.string.goal_endurance_desc),
    GoalOption(Goal.GENERAL, Icons.Default.Favorite, R.string.goal_general, R.string.goal_general_desc),
)

private const val CLASSICS_KEY = "classics"
private const val MAX_SCROLL_STEPS = 40
private const val SCROLL_STEP_PX = 1500f

// Las mismas opciones que en Planificar
private val MINUTES = listOf(30, 45, 60, 75, 90)

/**
 * «Crea tu programa»: el objetivo, los días por semana, el material y el tiempo, y el programa a medida al momento;
 * debajo, los programas clásicos ordenados por lo cerca que están de esos días.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramBuilderScreen(
    vm: HomeViewModel,
    onPickPeriodized: (PeriodizedProgram) -> Unit,
    onPickClassic: (TrainingProgram) -> Unit,
    onDismiss: () -> Unit,
    /** Abre ya desplazado a «Programas clásicos» (desde «Programas listos» de la Biblioteca). */
    startAtClassics: Boolean = false,
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // Los clásicos van al final, tras el programa a medida: se baja hasta que su título aparece y se coloca arriba
    LaunchedEffect(startAtClassics) {
        if (!startAtClassics) return@LaunchedEffect
        repeat(MAX_SCROLL_STEPS) {
            listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == CLASSICS_KEY }?.let { listState.scrollToItem(it.index); return@LaunchedEffect }
            if (!listState.canScrollForward) return@LaunchedEffect
            listState.scrollBy(SCROLL_STEP_PX)
        }
    }
    // Empieza con lo que se dijo en la bienvenida: objetivo, días y dónde se entrena
    val settings by vm.settings.collectAsStateWithLifecycle()
    var goal by rememberSaveable { mutableStateOf(settings.trainingGoal) }
    var days by rememberSaveable { mutableIntStateOf(settings.weeklyGoal.coerceIn(DAY_OPTIONS.first(), DAY_OPTIONS.last())) }
    var kit by rememberSaveable { mutableStateOf(defaultKit(settings.activeGym.equipment)) }
    var minutes by rememberSaveable { mutableIntStateOf(60) }
    // Sin entrenos todavía (recién llegado), de partida el nivel principiante
    var level by rememberSaveable {
        mutableStateOf(if (vm.history.value.none { it.isFinished }) com.bestrong.core.training.Level.BEGINNER else com.bestrong.core.training.Level.INTERMEDIATE)
    }
    // Zonas a cuidar y a reforzar (propuesta #5): solo para este programa, no se guardan
    var careNames by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var focusNames by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val care = remember(careNames) { careNames.mapTo(HashSet()) { CareZone.valueOf(it) } }
    val focus = remember(focusNames) { focusNames.mapTo(HashSet()) { FocusArea.valueOf(it) } }
    // Material concreto (propuesta #9): de partida, lo que se deduce del gimnasio activo
    var gearNames by rememberSaveable { mutableStateOf(HomeGearRules.fromEquipment(settings.activeGym.equipment).map { it.name }) }
    val gear = remember(gearNames) { gearNames.mapTo(HashSet()) { HomeGear.valueOf(it) } }
    // Vuelta tras un parón o una lesión (propuesta #10): programa de adaptación
    var comeback by rememberSaveable { mutableStateOf(false) }
    val program = remember(goal, days, kit, minutes, level, care, focus, gear, comeback) {
        vm.buildProgram(days, goal, kit, minutes, level, care, focus, gear, comeback)
    }
    val lang = com.bestrong.mobile.ui.components.appLanguage()
    BackHandler(onBack = onDismiss)
    Scaffold(
        topBar = { BuilderTopBar(onDismiss) },
        bottomBar = {
            Button(
                onClick = { vm.addGenerated(program, goal); onDismiss() },
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 58.dp),
                shape = RoundedCornerShape(20.dp),
            ) {
                Text(stringResource(R.string.builder_create), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.padding(start = 10.dp))
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize().testTag("programs_list"),
            state = listState,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { BuilderIntro() }
            item { SectionHeader(stringResource(R.string.builder_goal), large = true) }
            // De dos en dos, en teselas (rediseño Aurora): la elegida con el borde del color de acción y la marca
            items(GOALS.chunked(2), key = { row -> row.first().goal.name }) { row ->
                GoalRow(row, goal) { goal = it }
            }
            // Cuántos días a la semana (sin calendario: las rutinas se hacen en orden, la que toca la propone Inicio)
            item {
                SectionHeader(stringResource(R.string.builder_which_days), large = true) {
                    MetaPill(pluralStringResource(R.plurals.days_count, days, days))
                }
            }
            item { DayPicker(days) { days = it } }
            item { SectionHeader(stringResource(R.string.builder_level), large = true) }
            item {
                val levels = com.bestrong.core.training.Level.entries
                Segmented(
                    listOf(stringResource(R.string.level_beginner), stringResource(R.string.level_intermediate), stringResource(R.string.level_advanced)),
                    levels.indexOf(level),
                ) { level = levels[it] }
            }
            item { SectionHeader(stringResource(R.string.builder_equipment), large = true) }
            item { KitPicker(kit) { kit = it } }
            if (kit == Kit.CUSTOM) {
                item {
                    ZoneChips(
                        hint = stringResource(R.string.propuesta9_gear_hint),
                        options = HomeGear.entries.map { it.name to stringResource(GEAR_LABELS.getValue(it)) },
                        selected = gearNames,
                        max = HomeGear.entries.size,
                    ) { gearNames = it }
                }
            }
            item { SectionHeader(stringResource(R.string.builder_minutes), large = true) }
            item { Segmented(MINUTES.map { "$it min" }, MINUTES.indexOf(minutes)) { minutes = MINUTES[it] } }
            item { SectionHeader(stringResource(R.string.propuesta10_title), large = true) }
            item { ComebackToggle(comeback) { comeback = it } }
            item { SectionHeader(stringResource(R.string.propuesta5_care_title), large = true) }
            item {
                ZoneChips(
                    hint = stringResource(R.string.propuesta5_care_hint),
                    options = CareZone.entries.map { it.name to stringResource(CARE_LABELS.getValue(it)) },
                    selected = careNames,
                    max = CareZone.entries.size,
                ) { careNames = it }
            }
            item { SectionHeader(stringResource(R.string.propuesta5_focus_title), large = true) }
            item {
                ZoneChips(
                    hint = stringResource(R.string.propuesta5_focus_hint),
                    options = FocusArea.entries.map { it.name to stringResource(FOCUS_LABELS.getValue(it)) },
                    selected = focusNames,
                    max = BodyFocus.MAX_FOCUS,
                ) { focusNames = it }
            }
            if (care.isNotEmpty() || focus.isNotEmpty() || comeback) {
                item {
                    Text(
                        stringResource(R.string.propuesta5_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { SectionHeader(stringResource(R.string.builder_preview), large = true) }
            item { ProgramHeader(program.name, program.description) }
            items(program.routines.size, key = { "gen-$it" }) { i -> GeneratedRoutineCard(program.routines[i]) }
            // Los clásicos: primero los de esos días
            item(key = CLASSICS_KEY) { SectionHeader(stringResource(R.string.programs_classic), large = true) }
            val periodized = vm.periodizedPrograms.sortedBy { kotlin.math.abs(it.daysPerWeek - days) }
            items(periodized, key = { "p-" + it.id }) { p ->
                ClassicCard(p.name(lang), p.description(lang), p.daysPerWeek, stringResource(R.string.programs_periodized)) { onPickPeriodized(p) }
            }
            val classics = vm.programs.sortedBy { kotlin.math.abs(it.daysPerWeek - days) }
            items(classics, key = { it.id }) { p ->
                ClassicCard(p.name(lang), p.description(lang), p.daysPerWeek, null) { onPickClassic(p) }
            }
        }
    }
}

/** Barra de arriba: el botón cuadrado de volver (como el resto de pantallas interiores de Aurora). */
@Composable
private fun BuilderTopBar(onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).cardSurface(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
        }
    }
}

/** «TU PROGRAMA» pequeño, «Crea tu programa» grande y para qué sirve. */
@Composable
private fun BuilderIntro() {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.builder_preview).kickerCase(), style = KickerStyle, color = accentText)
        Text(
            stringResource(R.string.builder_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineLarge,
            fontSize = 30.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
        )
        Text(stringResource(R.string.builder_subtitle), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Una fila de dos objetivos. */
@Composable
private fun GoalRow(row: List<GoalOption>, selected: Goal, onPick: (Goal) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        row.forEach { g -> GoalTile(g, selected = selected == g.goal, modifier = Modifier.weight(1f).fillMaxHeight()) { onPick(g.goal) } }
        if (row.size == 1) Spacer(Modifier.weight(1f))
    }
}

/**
 * Tesela de un objetivo: icono en su cuadro arriba y, abajo, el nombre y para qué sirve. La elegida, con el fondo
 * violeta suave, el borde del color de acción y la marca redonda arriba a la derecha.
 */
@Composable
private fun GoalTile(option: GoalOption, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .heightIn(min = 122.dp)
            .then(if (selected) Modifier.clip(shape).background(scheme.primaryContainer).border(2.dp, scheme.primary, shape) else Modifier.cardSurface(shape))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(if (selected) scheme.primary.copy(alpha = 0.24f) else scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(option.icon, null, Modifier.size(20.dp), tint = if (selected) accentText else scheme.onSurfaceVariant)
            }
            Spacer(Modifier.weight(1f))
            if (selected) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(scheme.primary), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = scheme.onPrimary)
                }
            }
        }
        Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
        Text(stringResource(option.title), style = MaterialTheme.typography.titleMedium, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(stringResource(option.body), Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

/** Días por semana en botones grandes: el número y «días» debajo; el elegido, en el color de acción. */
@Composable
private fun DayPicker(days: Int, onPick: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DAY_OPTIONS.forEach { n ->
            val on = n == days
            // «4 días» → «días»: la palabra del plural en el idioma de la app, sin el número
            val word = pluralStringResource(R.plurals.days_count, n, n).replace("$n", "").trim()
            Column(
                Modifier.weight(1f).heightIn(min = 60.dp)
                    .then(if (on) Modifier.clip(shape).background(scheme.primary) else Modifier.cardSurface(shape))
                    .selectable(selected = on, role = Role.RadioButton) { onPick(n) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("$n", fontFamily = FigureFont, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (on) scheme.onPrimary else scheme.onSurface)
                Text(word, style = MaterialTheme.typography.labelSmall, color = if (on) scheme.onPrimary.copy(alpha = 0.86f) else scheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** Relleno de lo elegido: el color de acción liso en Aurora, el degradado de marca en los demás estilos. */
@Composable
private fun selectedBrush(): androidx.compose.ui.graphics.Brush = if (com.bestrong.mobile.ui.theme.isAurora) SolidColor(MaterialTheme.colorScheme.primary) else brandGradient()

/** Material: gimnasio, mancuernas, nada o el que tengas (elegido pieza a pieza), en dos filas de dos. */
@Composable
private fun KitPicker(kit: Kit, onPick: (Kit) -> Unit) {
    val options = listOf(
        Triple(Kit.GYM, Icons.Default.Store, R.string.builder_gym),
        Triple(Kit.DUMBBELLS, Icons.Default.FitnessCenter, R.string.builder_dumbbells),
        Triple(Kit.BODYWEIGHT, Icons.Default.Home, R.string.builder_bodyweight),
        Triple(Kit.CUSTOM, Icons.Default.Tune, R.string.propuesta9_kit_custom),
    )
    // selectableGroup: TalkBack dice «1 de 4»
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.chunked(2).forEach { row -> KitRow(row, kit, onPick) }
    }
}

@Composable
private fun KitRow(options: List<Triple<Kit, ImageVector, Int>>, kit: Kit, onPick: (Kit) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { (k, icon, label) ->
            val on = k == kit
            Column(
                Modifier.weight(1f).fillMaxHeight()
                    .then(if (on) Modifier.clip(MaterialTheme.shapes.large).background(selectedBrush()) else Modifier.cardSurface())
                    .selectable(selected = on, role = Role.RadioButton) { onPick(k) }
                    .padding(vertical = 14.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(icon, null, tint = if (on) scheme.onPrimary else scheme.primary)
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (on) scheme.onPrimary else scheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

/** Interruptor de la vuelta tras un parón: qué cambia y el interruptor a la derecha (toda la fila se puede tocar). */
@Composable
private fun ComebackToggle(on: Boolean, onChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().cardSurface()
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(R.string.propuesta10_switch), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.propuesta10_hint, com.bestrong.core.training.Comeback.WEEKS), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        // La fila hace de interruptor: el Switch solo lo enseña
        Switch(checked = on, onCheckedChange = null)
    }
}

/**
 * Chips de varias zonas con su explicación. Con [max] ya elegidas, las demás se desactivan (reforzar: como mucho 2).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZoneChips(hint: String, options: List<Pair<String, String>>, selected: List<String>, max: Int, onChange: (List<String>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (key, label) ->
                val on = key in selected
                FilterChip(
                    selected = on,
                    onClick = { onChange(if (on) selected - key else selected + key) },
                    enabled = on || selected.size < max,
                    label = { Text(label) },
                    leadingIcon = if (on) {
                        { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

private val CARE_LABELS = mapOf(
    CareZone.SHOULDER to R.string.propuesta5_zone_shoulder,
    CareZone.ELBOW to R.string.propuesta5_zone_elbow,
    CareZone.WRIST to R.string.propuesta5_zone_wrist,
    CareZone.NECK to R.string.propuesta5_zone_neck,
    CareZone.LOWER_BACK to R.string.propuesta5_zone_lower_back,
    CareZone.HIP to R.string.propuesta5_zone_hip,
    CareZone.KNEE to R.string.propuesta5_zone_knee,
    CareZone.ANKLE to R.string.propuesta5_zone_ankle,
)

private val GEAR_LABELS = mapOf(
    HomeGear.DUMBBELLS to R.string.propuesta9_gear_dumbbells,
    HomeGear.BENCH to R.string.propuesta9_gear_bench,
    HomeGear.BARBELL to R.string.propuesta9_gear_barbell,
    HomeGear.EZ_BAR to R.string.propuesta9_gear_ez_bar,
    HomeGear.RACK to R.string.propuesta9_gear_rack,
    HomeGear.PULL_UP_BAR to R.string.propuesta9_gear_pull_up_bar,
    HomeGear.DIP_BARS to R.string.propuesta9_gear_dip_bars,
    HomeGear.KETTLEBELL to R.string.propuesta9_gear_kettlebell,
    HomeGear.BANDS to R.string.propuesta9_gear_bands,
    HomeGear.CABLE to R.string.propuesta9_gear_cable,
)

private val FOCUS_LABELS = mapOf(
    FocusArea.CHEST to R.string.propuesta5_area_chest,
    FocusArea.BACK to R.string.propuesta5_area_back,
    FocusArea.SHOULDERS to R.string.propuesta5_area_shoulders,
    FocusArea.ARMS to R.string.propuesta5_area_arms,
    FocusArea.GLUTES to R.string.propuesta5_area_glutes,
    FocusArea.LEGS to R.string.propuesta5_area_legs,
    FocusArea.CALVES to R.string.propuesta5_area_calves,
    FocusArea.CORE to R.string.propuesta5_area_core,
)

/** Selector en píldora (la opción elegida, rellena). */
@Composable
private fun Segmented(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val aurora = com.bestrong.mobile.ui.theme.isAurora
    val track = if (aurora) RoundedCornerShape(16.dp) else CircleShape
    val item = if (aurora) RoundedCornerShape(12.dp) else CircleShape
    Row(Modifier.fillMaxWidth().cardSurface(track).padding(4.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                // Alto mínimo, no fijo: «Fortgeschritten» o la letra grande ocupan dos líneas sin cortarse
                Modifier.weight(1f).heightIn(min = 44.dp).clip(item)
                    .background(if (on) selectedBrush() else SolidColor(androidx.compose.ui.graphics.Color.Transparent))
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontWeight = FontWeight.Bold, color = if (on) scheme.onPrimary else scheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}

/** Nombre del programa a medida y cómo está hecho. */
@Composable
private fun ProgramHeader(name: String, description: String) {
    // En Aurora, el bloque liso del color de acción (como «Hoy toca»); en los demás, el degradado de marca
    if (com.bestrong.mobile.ui.theme.isAurora) {
        com.bestrong.mobile.ui.components.HeroBlock {
            Text(name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    com.bestrong.mobile.ui.components.HeroCard {
        Text(name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
        Text(description, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Una rutina del programa a medida: nombre, imágenes y series × reps de cada ejercicio. */
@Composable
private fun GeneratedRoutineCard(r: Routine) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            MetaPill(pluralStringResource(R.plurals.exercise_count, r.exercises.size, r.exercises.size))
            // Cuánto dura, más o menos: para ver si encaja en el tiempo elegido
            val minutes = remember(r) { (com.bestrong.core.session.WorkoutEditor.estimatedRemainingSeconds(r.toWorkout(0)) + 59) / 60 }
            if (minutes > 0) MetaPill(stringResource(R.string.routine_estimated, minutes), Modifier.padding(start = 6.dp))
        }
        ExerciseThumbStrip(r.exercises.map { it.exercise }, 44.dp, max = 6)
        r.exercises.forEach { re ->
            val sets = re.sets.size
            val target = re.sets.firstOrNull()?.let { if (it.durationSec > 0) "${it.durationSec} s" else "${it.reps}" }.orEmpty()
            Row {
                Text(re.exercise.displayName(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$sets × $target", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, fontFamily = FigureFont, color = accentText)
            }
        }
    }
}

/** Programa clásico: nombre, días, si es periodizado, y su explicación. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassicCard(name: String, description: String, days: Int, tag: String?, onClick: () -> Unit) {
    Panel(onClick = onClick) {
        Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MetaPill(pluralStringResource(R.plurals.days_count, days, days))
            tag?.let { MetaPill(it) }
        }
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Material de partida según el gimnasio activo: con máquinas o barra, gimnasio; con mancuernas, mancuernas; si no, nada. */
private fun defaultKit(equipment: Set<com.bestrong.core.model.Equipment>): Kit = when {
    equipment.any { it == com.bestrong.core.model.Equipment.BARBELL || it == com.bestrong.core.model.Equipment.MACHINE || it == com.bestrong.core.model.Equipment.CABLE } -> Kit.GYM
    com.bestrong.core.model.Equipment.DUMBBELL in equipment -> Kit.DUMBBELLS
    else -> Kit.BODYWEIGHT
}

/** Días por semana que se pueden elegir para el programa a medida. */
private val DAY_OPTIONS = (2..6).toList()
