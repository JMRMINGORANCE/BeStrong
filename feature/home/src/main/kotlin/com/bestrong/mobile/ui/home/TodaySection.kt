package com.bestrong.mobile.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.training.PeriodizedProgram
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.LocalWeightUnit
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.label
import com.bestrong.mobile.ui.theme.FigureFont
import com.bestrong.mobile.ui.theme.enfoque
import java.time.DayOfWeek
import java.time.format.TextStyle

/**
 * La semana (rediseño Aurora): «Esta semana» con «2 de 4 sesiones» y los siete días en cuadros (verde con la marca si
 * se entrenó, con el aro de acción si es hoy); tocarla cambia el objetivo. Debajo, la racha y el volumen en dos teselas.
 */
@Composable
fun WeekStrip(week: WeekProgress, canChangeGoal: Boolean, onGoalChange: (Int) -> Unit, cardio: @Composable () -> Unit = {}) {
    var editing by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        WeekDaysCard(week, onClick = if (canChangeGoal) ({ editing = true }) else null, cardio = cardio)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StreakTile(week.streak, Modifier.weight(1f).fillMaxHeight())
            VolumeTile(week, Modifier.weight(1f).fillMaxHeight())
        }
    }
    if (editing) WeekGoalDialog(week.goal, onPick = { onGoalChange(it); editing = false }) { editing = false }
}

/** La tarjeta de los siete días, con la constancia y el cardio debajo. */
@Composable
private fun WeekDaysCard(week: WeekProgress, onClick: (() -> Unit)?, cardio: @Composable () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    EnfoqueCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(com.bestrong.mobile.feature.home.R.string.aur_home_this_week),
                Modifier.weight(1f).padding(end = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            SessionsCount(week.trainedDays.size, week.goal)
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            DayOfWeek.entries.forEach { d -> DaySquare(d, week, locale) }
        }
        // Objetivo cumplido: no entrenar hoy no es un fallo, es el descanso que toca
        if (week.trainedDays.size >= week.goal && week.today !in week.trainedDays) {
            Text(stringResource(R.string.week_rest_today), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelLarge, color = enfoque.done)
        }
        week.adherence?.let {
            Text(stringResource(R.string.week_adherence, (it * 100).toInt()), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.padding(top = 4.dp)) { cardio() }
    }
}

/** «2 de 4 sesiones», con lo hecho en verde. */
@Composable
private fun SessionsCount(done: Int, goal: Int) {
    val text = stringResource(R.string.week_sessions, done, goal)
    val number = done.toString()
    val at = text.indexOf(number)
    val doneColor = enfoque.done
    val annotated = androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        if (at >= 0 && done > 0) addStyle(androidx.compose.ui.text.SpanStyle(color = doneColor, fontWeight = FontWeight.Bold), at, at + number.length)
    }
    Text(annotated, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.End)
}

/** Tesela de la racha: «6 sem» grande y una barra por semana (hasta seis) en ámbar. */
@Composable
private fun StreakTile(streak: Int, modifier: Modifier = Modifier) {
    val value = stringResource(R.string.n_weeks_short, streak)
    BigFigureTile(stringResource(R.string.rd_home_streak), value, streak.toString(), modifier) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(STREAK_BARS) { i ->
                Box(
                    Modifier.weight(1f).height(6.dp).clip(CircleShape)
                        .background(if (i < streak) enfoque.record else MaterialTheme.colorScheme.surfaceContainerHighest),
                )
            }
        }
    }
}

/** Tesela del volumen de la semana: la cifra grande y dos barras, la semana pasada en gris y esta en el color de acción. */
@Composable
private fun VolumeTile(week: WeekProgress, modifier: Modifier = Modifier) {
    val value = LocalWeightUnit.current.formatVolume(week.volumeKg)
    val number = Regex("^[\\d.,\\s\u00A0\u202F]+").find(value)?.value?.trim().orEmpty()
    BigFigureTile(stringResource(R.string.rd_home_week_volume), value, number, modifier) {
        val max = maxOf(week.volumeKg, week.lastWeekVolumeKg)
        if (max > 0) {
            Row(Modifier.fillMaxWidth().height(22.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                listOf(week.lastWeekVolumeKg to MaterialTheme.colorScheme.surfaceContainerHighest, week.volumeKg to enfoque.action).forEach { (kg, color) ->
                    Box(Modifier.weight(1f).fillMaxHeight((kg / max).toFloat().coerceIn(MIN_BAR, 1f)).clip(RoundedCornerShape(3.dp)).background(color))
                }
            }
        }
    }
}

/**
 * Tesela con una etiqueta, una cifra grande ([number] dentro de [value] en grande, el resto pequeño) y lo que se quiera
 * debajo. TalkBack la lee de una vez: «Racha: 6 sem».
 */
@Composable
private fun BigFigureTile(label: String, value: String, number: String, modifier: Modifier, footer: @Composable () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val annotated = androidx.compose.ui.text.buildAnnotatedString {
        val at = if (number.isEmpty()) -1 else value.indexOf(number)
        if (at < 0) {
            append(value)
        } else {
            withStyle(androidx.compose.ui.text.SpanStyle(fontSize = 15.sp, color = muted, fontWeight = FontWeight.Medium)) { append(value.substring(0, at)) }
            append(number)
            withStyle(androidx.compose.ui.text.SpanStyle(fontSize = 15.sp, color = muted, fontWeight = FontWeight.Medium)) { append(value.substring(at + number.length)) }
        }
    }
    EnfoqueCard(modifier.clearAndSetSemantics { contentDescription = "$label: $value" }) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            annotated,
            Modifier.padding(top = 8.dp, bottom = 10.dp),
            fontFamily = FigureFont,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            lineHeight = 34.sp,
            letterSpacing = (-0.6).sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        footer()
    }
}

/** Semanas de racha que se dibujan como barras. */
private const val STREAK_BARS = 6

/** Alto mínimo de una barra de volumen, para que una semana floja se siga viendo. */
private const val MIN_BAR = 0.12f

/** Objetivo de sesiones por semana: de 1 a 7. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun WeekGoalDialog(goal: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.week_goal_title)) },
        text = {
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (n in 1..7) {
                    androidx.compose.material3.FilterChip(selected = n == goal, onClick = { onPick(n) }, label = { Text("$n", fontWeight = FontWeight.Bold) })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

/** Guarda un mapa de textos (id → valor escrito) en el estado de la pantalla. */
private val TextMapSaver = listSaver<SnapshotStateMap<String, String>, String>(
    save = { m -> m.flatMap { (k, v) -> listOf(k, v) } },
    restore = { l -> mutableStateMapOf<String, String>().apply { l.chunked(2).forEach { (k, v) -> put(k, v) } } },
)

/**
 * Preparar un programa con progresión: training max de los ejercicios principales.
 * Pantalla completa (no diálogo): con el teclado abierto en la pantalla exterior del Fold
 * un diálogo con cuatro campos no cabe.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramSetupScreen(program: PeriodizedProgram, suggested: (String) -> Double?, onConfirm: (Map<String, Double>) -> Unit, onDismiss: () -> Unit) {
    val unit = LocalWeightUnit.current
    val values = rememberSaveable(program.id, saver = TextMapSaver) {
        mutableStateMapOf<String, String>().apply { program.mainLifts.forEach { id -> put(id, suggested(id)?.let { unit.format(it) }.orEmpty()) } }
    }

    // Todos los básicos con un TM válido: si falta uno, el programa no podría calcular sus cargas
    fun tmOf(id: String) = unit.parseToKg(values[id].orEmpty())?.takeIf { it > 0 }
    val lifts = program.mainLifts.filter { ExerciseLibrary.byId(it) != null }
    val valid = lifts.all { tmOf(it) != null }
    val lang = com.bestrong.mobile.ui.components.appLanguage()
    BackHandler(onBack = onDismiss)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(program.name(lang), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
            )
        },
        bottomBar = {
            Button(
                onClick = { onConfirm(lifts.associateWith { tmOf(it)!! }) },
                enabled = valid,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
            ) { Text(stringResource(R.string.program_start)) }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(program.description(lang), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.program_tm_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!valid) Text(stringResource(R.string.program_tm_required), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            program.mainLifts.forEach { id ->
                val ex = ExerciseLibrary.byId(id) ?: return@forEach
                OutlinedTextField(
                    value = values[id].orEmpty(),
                    onValueChange = { values[id] = it },
                    label = { Text(stringResource(R.string.program_tm_label, ex.displayName(), unit.label)) },
                    singleLine = true,
                    isError = tmOf(id) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Objetivos de km de cardio por semana que se pueden elegir. */
private val CARDIO_GOALS_KM = listOf(5.0, 10.0, 20.0, 30.0, 50.0)

/** Objetivos en minutos por semana: la mitad, lo recomendado por la OMS (150) y el doble. */
private val CARDIO_GOALS_MIN = listOf(75, 150, 300)

/** «12,3 de 20 km» o «95 de 150 min» con su barra (o lo hecho si no hay objetivo) y lo que falta al día. */
@Composable
private fun CardioWeekProgress(week: HomeViewModel.CardioWeek) {
    val km = week.meters / 1000
    val minutes = (week.seconds / 60).toInt()
    val goalKm = week.goalKm
    val goalMin = week.goalMin
    val (text, progress) = when {
        goalMin != null -> stringResource(R.string.cardio_week_goal_min, minutes, goalMin) to minutes.toFloat() / goalMin
        goalKm != null -> stringResource(R.string.cardio_week_goal, com.bestrong.core.util.formatKmLike(km, goalKm), com.bestrong.core.util.formatGoalKm(goalKm)) to (km / goalKm).toFloat()
        else -> stringResource(R.string.cardio_week, "%.1f".format(km)) to null
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.DirectionsRun, null, Modifier.size(18.dp), tint = enfoque.action)
        Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
    progress?.let { p -> LinearProgressIndicator(progress = { p.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth()) }
    val extra = listOfNotNull(
        stringResource(R.string.cardio_streak, week.streak).takeIf { week.streak >= 2 },
        cardioPace(week),
    )
    if (extra.isNotEmpty()) Text(extra.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** «Faltan 4,3 km · 2,2 km al día» hasta el domingo (hoy incluido); null sin objetivo o ya cumplido. */
@Composable
private fun cardioPace(week: HomeViewModel.CardioWeek): String? {
    val daysLeft = 8 - java.time.LocalDate.now().dayOfWeek.value
    val pace = com.bestrong.core.stats.CardioPace.of(week.goalKm, week.goalMin, week.meters, week.seconds, daysLeft) ?: return null
    return if (pace.inMinutes) {
        stringResource(R.string.cardio_pace_min, kotlin.math.ceil(pace.left).toInt(), kotlin.math.ceil(pace.perDay).toInt())
    } else {
        stringResource(R.string.cardio_pace_km, "%.1f".format(maxOf(pace.left, 0.1)), "%.1f".format(maxOf(pace.perDay, 0.1)))
    }
}

/** Objetivo a medida: el número y luego km o min (un número que no vale no cambia nada). */
@Composable
private fun CustomCardioGoal(vm: HomeViewModel, current: HomeViewModel.CardioWeek, onDone: () -> Unit) {
    // Empieza con el objetivo de ahora, para retocarlo
    var text by remember { mutableStateOf(current.goalMin?.toString() ?: current.goalKm?.let { com.bestrong.core.util.formatGoalKm(it) }.orEmpty()) }
    var invalid by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            androidx.compose.material3.OutlinedTextField(
                value = text,
                onValueChange = { v ->
                    text = v.filter { it.isDigit() || it == ',' || it == '.' }.take(7)
                    invalid = false
                },
                isError = invalid,
                singleLine = true,
                // Como etiqueta del campo: TalkBack dice qué se escribe, no solo «cuadro de edición»
                label = { Text(stringResource(R.string.cardio_goal_custom)) },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            androidx.compose.material3.TextButton(onClick = { if (vm.setCustomCardioGoal(text, inMinutes = false)) onDone() else invalid = true }) { Text("km") }
            androidx.compose.material3.TextButton(onClick = { if (vm.setCustomCardioGoal(text, inMinutes = true)) onDone() else invalid = true }) { Text("min") }
        }
    }
}

/**
 * Línea de cardio de la tarjeta de la semana: «12,3 / 20 km» (solo si hay cardio esta semana o un objetivo puesto);
 * tocarla deja poner o quitar el objetivo y el aviso.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CardioWeekLine(vm: HomeViewModel) {
    val week by vm.cardioWeek.collectAsStateWithLifecycle()
    if (!week.worthShowing) return
    var editing by remember { mutableStateOf(false) }
    // Con objetivo llega el aviso de cardio: sin permiso de notificaciones no llegaría nunca
    val askNotifications = com.bestrong.mobile.ui.components.rememberNotificationPermission()
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = stringResource(R.string.cardio_goal_title)) { editing = true }
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CardioWeekProgress(week)
    }
    if (editing) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(stringResource(R.string.cardio_goal_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        androidx.compose.material3.FilterChip(selected = week.goalKm == null && week.goalMin == null, onClick = { vm.setWeeklyCardioGoal(null, null); editing = false }, label = { Text("—") })
                        CARDIO_GOALS_KM.forEach { g ->
                            androidx.compose.material3.FilterChip(selected = week.goalKm == g, onClick = { vm.setWeeklyCardioGoal(g, null); editing = false; askNotifications() }, label = { Text("${g.toInt()} km") })
                        }
                        // En minutos, para el cardio sin distancia (elíptica, bici estática, HIIT)
                        CARDIO_GOALS_MIN.forEach { g ->
                            androidx.compose.material3.FilterChip(selected = week.goalMin == g, onClick = { vm.setWeeklyCardioGoal(null, g); editing = false; askNotifications() }, label = { Text("$g min") })
                        }
                    }
                    CustomCardioGoal(vm, week) {
                        editing = false
                        askNotifications()
                    }
                    CardioNudgeSwitch(vm)
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { editing = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

/** «Aviso el jueves si voy por detrás» (lo que falta y a qué ritmo). */
@Composable
private fun CardioNudgeSwitch(vm: HomeViewModel) {
    val on by vm.cardioNudge.collectAsStateWithLifecycle()
    val day by vm.cardioNudgeDay.collectAsStateWithLifecycle()
    val askNotifications = com.bestrong.mobile.ui.components.rememberNotificationPermission()
    // Toda la fila es el interruptor: TalkBack lo lee con su nombre
    Row(
        Modifier.toggleable(value = on, role = androidx.compose.ui.semantics.Role.Switch) {
            vm.setCardioNudge(it)
            if (it) askNotifications()
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.cardio_nudge_setting), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        androidx.compose.material3.Switch(checked = on, onCheckedChange = null)
    }
    // Qué día (por la tarde) llega el aviso
    if (on) {
        val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
        // Abreviados («lun», «Mon»): con una letra se repiten (M, T, S); bajan de línea si no caben
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            java.time.DayOfWeek.entries.forEach { d ->
                androidx.compose.material3.FilterChip(
                    selected = d.value == day,
                    onClick = { vm.setCardioNudgeDay(d.value) },
                    label = { Text(d.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, locale)) },
                )
            }
        }
    }
}

/** Un día de la semana: la inicial encima y el cuadro (verde con la marca si se entrenó, con aro y punto si es hoy). */
@Composable
private fun DaySquare(d: DayOfWeek, week: WeekProgress, locale: java.util.Locale) {
    val done = d in week.trainedDays
    val name = d.getDisplayName(TextStyle.FULL, locale)
    val state = stringResource(if (done) R.string.day_trained else R.string.day_not_trained)
    val todayLabel = stringResource(R.string.day_today)
    val scheme = MaterialTheme.colorScheme
    val today = d == week.today
    val shape = RoundedCornerShape(12.dp)
    Column(
        // «Hoy» también en voz alta: a la vista solo lo distingue el aro
        Modifier.clearAndSetSemantics { contentDescription = "$name: $state" + if (today) ", $todayLabel" else "" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            d.getDisplayName(TextStyle.NARROW, locale),
            color = if (today) scheme.onSurface else scheme.onSurfaceVariant,
            fontFamily = FigureFont,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (today) FontWeight.Bold else FontWeight.Medium,
        )
        Box(
            Modifier.size(DAY_SQUARE).clip(shape)
                .background(
                    if (done) {
                        enfoque.done
                    } else if (today) {
                        androidx.compose.ui.graphics.Color.Transparent
                    } else {
                        scheme.surfaceContainerHigh
                    },
                )
                .then(if (today && !done) Modifier.border(2.dp, enfoque.action, shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            when {
                done -> Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = scheme.onTertiary)
                today -> Box(Modifier.size(6.dp).clip(CircleShape).background(enfoque.action))
            }
        }
    }
}

/** Lado de cada cuadro de día (caben los siete en la pantalla exterior del Fold). */
private val DAY_SQUARE = 34.dp
