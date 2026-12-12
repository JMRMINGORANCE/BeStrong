package com.bestrong.mobile.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bestrong.core.nutrition.Food
import com.bestrong.core.nutrition.FoodEntry
import com.bestrong.core.nutrition.Meal
import com.bestrong.core.nutrition.NutritionMath
import com.bestrong.core.nutrition.NutritionTarget
import com.bestrong.core.nutrition.OpenFoodFacts
import com.bestrong.core.nutrition.Recommendation
import com.bestrong.core.nutrition.Totals
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.BarChart
import com.bestrong.mobile.ui.components.ChartPoint
import com.bestrong.mobile.ui.components.LineChart
import com.bestrong.mobile.ui.components.LocalBodyUnit
import com.bestrong.mobile.ui.components.Panel
import com.bestrong.mobile.ui.components.SectionHeader
import com.bestrong.mobile.ui.components.formatShortDate
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

private val MEAL_LABELS = mapOf(
    Meal.BREAKFAST to R.string.propuesta11_meal_breakfast,
    Meal.LUNCH to R.string.propuesta11_meal_lunch,
    Meal.SNACK to R.string.propuesta11_meal_snack,
    Meal.DINNER to R.string.propuesta11_meal_dinner,
)

/** Días de la gráfica de la semana y del peso. */
private const val WEEK_DAYS = 7
private const val WEIGHT_DAYS = 30L

/**
 * Progreso → Comida (propuesta #11): el día con sus comidas, los totales frente al objetivo, la semana y el peso, y los
 * alimentos propios.
 */
@Composable
fun NutritionSection(vm: NutritionViewModel, profileVm: ProfileViewModel) {
    val log by vm.log.collectAsStateWithLifecycle()
    val day by vm.day.collectAsStateWithLifecycle()
    val target by vm.target.collectAsStateWithLifecycle()
    val recommendation by vm.recommendation.collectAsStateWithLifecycle()
    val measurements by profileVm.measurements.collectAsStateWithLifecycle()
    // Comida a la que se está añadiendo (null = ninguna) y alimento que se edita
    var addingTo by rememberSaveable { mutableStateOf<Meal?>(null) }
    var editingFood by remember { mutableStateOf<Food?>(null) }
    var creatingFood by rememberSaveable { mutableStateOf(false) }
    var editingTarget by rememberSaveable { mutableStateOf(false) }
    val entries = log.entries.filter { it.epochDay == day }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { DayHeader(day, onPrev = { vm.moveDay(-1) }, onNext = { vm.moveDay(1) }, onToday = vm::goToday) }
        item { TotalsCard(NutritionMath.totals(entries), target, recommendation, custom = log.customTarget != null) { editingTarget = true } }
        Meal.entries.forEach { meal ->
            item(key = "meal-" + meal.name) { MealCard(meal, entries.filter { it.meal == meal }, onAdd = { addingTo = meal }, onDelete = vm::deleteEntry) }
        }
        item { WeekCard(log, day, target) }
        val since = LocalDate.now().minusDays(WEIGHT_DAYS).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val weights = measurements.filter { it.weightKg != null && it.dateEpochMs >= since }.sortedBy { it.dateEpochMs }
        if (weights.size >= 2) item { WeightCard(weights.map { it.dateEpochMs to it.weightKg!! }) }
        item { FoodsCard(NutritionMath.frequentFoods(log), onEdit = { editingFood = it }, onDelete = vm::deleteFood, onNew = { creatingFood = true }) }
    }
    addingTo?.let { meal ->
        val online by vm.online.collectAsStateWithLifecycle()
        val lang = com.bestrong.mobile.ui.components.appLanguage()
        val scan = barcodeScanner(onCode = { vm.lookupBarcode(it, lang) }, onFailed = vm::scanFailed)
        AddFoodDialog(
            meal = meal,
            foods = NutritionMath.frequentFoods(log),
            online = OnlineSearch(online, onSearch = { q -> if (OpenFoodFacts.cleanBarcode(q) != null) vm.lookupBarcode(q, lang) else vm.searchOnline(q, lang) }, onScan = scan),
            onAdd = { food, grams ->
                vm.add(food, grams, meal)
                vm.clearOnline()
                addingTo = null
            },
            onCreate = { food, grams ->
                vm.saveFood(food, grams, meal)
                vm.clearOnline()
                addingTo = null
            },
            onDismiss = {
                vm.clearOnline()
                addingTo = null
            },
        )
    }
    if (creatingFood || editingFood != null) {
        FoodEditorDialog(
            initial = editingFood,
            askGrams = false,
            onSave = { food, _ ->
                vm.saveFood(food, null, Meal.LUNCH)
                creatingFood = false
                editingFood = null
            },
            onDismiss = {
                creatingFood = false
                editingFood = null
            },
        )
    }
    if (editingTarget) {
        TargetDialog(
            current = target,
            hasRecommended = recommendation is Recommendation.Target,
            onSave = {
                vm.setCustomTarget(it)
                editingTarget = false
            },
            onDismiss = { editingTarget = false },
        )
    }
}

/** ‹ Hoy › : el día que se ve, con flechas (no se pasa de hoy). */
@Composable
private fun DayHeader(day: Long, onPrev: () -> Unit, onNext: () -> Unit, onToday: () -> Unit) {
    val today = LocalDate.now().toEpochDay()
    val label = when (day) {
        today -> stringResource(R.string.propuesta11_today)
        today - 1 -> stringResource(R.string.propuesta11_yesterday)
        else -> LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.propuesta11_prev_day)) }
        Text(
            label,
            Modifier.weight(1f).clickable(enabled = day != today, onClick = onToday),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        IconButton(onClick = onNext, enabled = day < today) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.propuesta11_next_day)) }
    }
}

/**
 * Lo comido el día frente al objetivo (rediseño Bento): un anillo con las kcal que quedan (o las que sobran), lo
 * comido y el objetivo al lado, y debajo una tesela por macro.
 */
@Composable
private fun TotalsCard(totals: Totals, target: NutritionTarget?, recommendation: Recommendation, custom: Boolean, onEditTarget: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                KcalRing(totals.kcal, target?.kcal)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (target != null) {
                            stringResource(R.string.propuesta11_kcal_of, totals.kcal.roundToInt(), target.kcal)
                        } else {
                            stringResource(R.string.propuesta11_kcal, totals.kcal.roundToInt())
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        fontFamily = com.bestrong.mobile.ui.theme.FigureFont,
                    )
                    Text(
                        stringResource(if (custom) R.string.propuesta11_target_custom else R.string.propuesta11_target_recommended),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onEditTarget) { Icon(Icons.Default.Edit, stringResource(R.string.propuesta11_target_edit)) }
            }
            if (!custom) RecommendationNote(recommendation)
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val tile = Modifier.weight(1f).fillMaxHeight()
            MacroTile(stringResource(R.string.propuesta11_protein), totals.proteinG, target?.proteinG, tile)
            MacroTile(stringResource(R.string.propuesta11_carbs), totals.carbsG, target?.carbsG, tile)
            MacroTile(stringResource(R.string.propuesta11_fat), totals.fatG, target?.fatG, tile)
        }
    }
}

/** Anillo de las kcal del día: lo que queda en el centro (o lo que sobra); sin objetivo, lo comido. */
@Composable
private fun KcalRing(eaten: Double, target: Int?) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val fill = FOOD_COLOR
    val left = target?.let { it - eaten.roundToInt() }
    val number = when {
        left == null -> eaten.roundToInt()
        left >= 0 -> left
        else -> -left
    }
    val label = when {
        left == null -> stringResource(R.string.food_eaten_label)
        left >= 0 -> stringResource(R.string.food_left_label)
        else -> stringResource(R.string.food_over_label)
    }
    val spoken = "$number kcal $label"
    Box(Modifier.size(RING_SIZE).semantics { contentDescription = spoken }, contentAlignment = Alignment.Center) {
        val progress = target?.takeIf { it > 0 }?.let { (eaten / it).toFloat().coerceIn(0f, 1f) } ?: 0f
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            val stroke = 11.dp.toPx()
            val inset = stroke / 2
            val arc = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            val cap = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawArc(track, 0f, 360f, false, topLeft, arc, style = cap)
            if (progress > 0f) drawArc(fill, -90f, 360f * progress, false, topLeft, arc, style = cap)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$number", fontFamily = com.bestrong.mobile.ui.theme.FigureFont, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

/** Un macro en su tesela: nombre, gramos (frente al objetivo) y su barra. */
@Composable
private fun MacroTile(label: String, grams: Double, target: Int?, modifier: Modifier = Modifier) {
    Panel(modifier, contentPadding = 14.dp) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            if (target != null) stringResource(R.string.propuesta11_grams_of, grams.roundToInt(), target) else stringResource(R.string.propuesta11_grams, grams.roundToInt()),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            fontFamily = com.bestrong.mobile.ui.theme.FigureFont,
            maxLines = 2,
        )
        if (target != null && target > 0) {
            LinearProgressIndicator(
                progress = { (grams / target).toFloat().coerceIn(0f, 1f) },
                Modifier.fillMaxWidth().height(6.dp).clip(androidx.compose.foundation.shape.CircleShape),
                color = FOOD_COLOR,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
            )
        }
    }
}

/** Color de la comida en Bento (ámbar): ni la acción ni lo hecho ni los récords. */
private val FOOD_COLOR = com.bestrong.designsystem.BeStrongPalette.Amber

private val RING_SIZE = 112.dp

/** Por qué no hay objetivo recomendado, o el aviso de que es orientativo. */
@Composable
private fun RecommendationNote(recommendation: Recommendation) {
    val text = when (recommendation) {
        Recommendation.NeedsWeight -> stringResource(R.string.propuesta11_needs_weight)
        Recommendation.AskProfessional -> stringResource(R.string.propuesta11_ask_professional)
        is Recommendation.Target -> stringResource(
            if (recommendation.olderAdult) R.string.propuesta11_disclaimer_older else R.string.propuesta11_disclaimer,
            recommendation.maintenanceKcal,
        )
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Una comida: su total y lo apuntado, con el botón para añadir. */
@Composable
private fun MealCard(meal: Meal, entries: List<FoodEntry>, onAdd: () -> Unit, onDelete: (FoodEntry) -> Unit) {
    val label = stringResource(MEAL_LABELS.getValue(meal))
    Panel(contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            if (entries.isNotEmpty()) {
                Text(stringResource(R.string.propuesta11_kcal, NutritionMath.totals(entries).kcal.roundToInt()), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onAdd) { Icon(Icons.Default.Add, stringResource(R.string.propuesta11_add_to, label)) }
        }
        entries.forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.propuesta11_entry_detail, e.grams.roundToInt(), e.kcal.roundToInt(), e.proteinG.roundToInt()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { onDelete(e) }) { Icon(Icons.Default.Close, stringResource(R.string.propuesta11_remove, e.name)) }
            }
        }
    }
}

/** Los últimos 7 días (hasta el que se ve): kcal por día y la media de lo apuntado. */
@Composable
private fun WeekCard(log: com.bestrong.core.nutrition.NutritionLog, day: Long, target: NutritionTarget?) {
    val from = day - (WEEK_DAYS - 1)
    val days = NutritionMath.daily(log, from, day)
    if (days.all { it.second.kcal == 0.0 }) return
    val avg = NutritionMath.averageLogged(log, from, day)
    val weekday = DateTimeFormatter.ofPattern("EEEEE")
    Panel {
        SectionHeader(stringResource(R.string.propuesta11_week))
        BarChart(days.map { (d, t) -> ChartPoint(LocalDate.ofEpochDay(d).format(weekday), t.kcal) })
        avg?.let {
            Text(
                stringResource(R.string.propuesta11_week_avg, it.kcal.roundToInt(), it.proteinG.roundToInt()) +
                    (target?.let { t -> " " + stringResource(R.string.propuesta11_week_vs_target, t.kcal) }.orEmpty()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** El peso del último mes, para ver cómo responde a lo que se come. */
@Composable
private fun WeightCard(weights: List<Pair<Long, Double>>) {
    val unit = LocalBodyUnit.current
    Panel {
        SectionHeader(stringResource(R.string.propuesta11_weight_month, unit.label))
        LineChart(weights.map { (date, kg) -> ChartPoint(formatShortDate(date), kg) }, valueFormatter = { unit.format(it) })
    }
}

/** Mis alimentos: los más usados primero, para cambiarlos o borrarlos, y el botón para crear uno. */
@Composable
private fun FoodsCard(foods: List<Food>, onEdit: (Food) -> Unit, onDelete: (String) -> Unit, onNew: () -> Unit) {
    Panel {
        SectionHeader(stringResource(R.string.propuesta11_my_foods))
        if (foods.isEmpty()) {
            Text(stringResource(R.string.propuesta11_no_foods), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        foods.forEach { f ->
            Row(Modifier.fillMaxWidth().clickable { onEdit(f) }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(f.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(foodSummary(f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onDelete(f.id) }) { Icon(Icons.Default.Close, stringResource(R.string.propuesta11_remove, f.name)) }
            }
        }
        OutlinedButton(onClick = onNew) {
            Icon(Icons.Default.Add, null)
            Text(stringResource(R.string.propuesta11_new_food), Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun foodSummary(f: Food): String =
    stringResource(R.string.propuesta11_food_summary, f.kcal.roundToInt(), f.proteinG.roundToInt(), f.carbsG.roundToInt(), f.fatG.roundToInt())

/** Número escrito con coma o punto; null si no es un número válido. */
private fun parseNumber(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 }

private fun numberText(v: Double?): String = v?.let { if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(it) }.orEmpty()

/** La búsqueda en Open Food Facts que ve el diálogo de añadir: su estado y qué hacer al buscar o escanear. */
private class OnlineSearch(val state: NutritionViewModel.Online, val onSearch: (String) -> Unit, val onScan: () -> Unit)

/**
 * El escáner de códigos de barras de Google Play services: abre su propia cámara y solo devuelve el código, así que la
 * app no necesita el permiso de cámara ni ve ninguna imagen.
 */
@Composable
private fun barcodeScanner(onCode: (String) -> Unit, onFailed: () -> Unit): () -> Unit {
    val context = androidx.compose.ui.platform.LocalContext.current
    return {
        val options = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                com.google.mlkit.vision.barcode.common.Barcode.FORMAT_EAN_13,
                com.google.mlkit.vision.barcode.common.Barcode.FORMAT_EAN_8,
                com.google.mlkit.vision.barcode.common.Barcode.FORMAT_UPC_A,
                com.google.mlkit.vision.barcode.common.Barcode.FORMAT_UPC_E,
            )
            .build()
        com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { barcode -> barcode.rawValue?.let(onCode) ?: onFailed() }
            .addOnFailureListener { onFailed() }
    }
}

/** Elegir un alimento (de los propios, buscándolo en internet o escaneándolo) y cuántos gramos; o crear uno nuevo. */
@Composable
private fun AddFoodDialog(meal: Meal, foods: List<Food>, online: OnlineSearch, onAdd: (Food, Double) -> Unit, onCreate: (Food, Double?) -> Unit, onDismiss: () -> Unit) {
    var picked by remember { mutableStateOf<Food?>(null) }
    var grams by rememberSaveable { mutableStateOf("") }
    var creating by rememberSaveable { mutableStateOf(false) }
    if (creating) {
        FoodEditorDialog(initial = null, askGrams = true, onSave = onCreate, onDismiss = onDismiss)
        return
    }
    val chosen = picked
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.propuesta11_add_to, stringResource(MEAL_LABELS.getValue(meal)))) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (chosen == null) {
                    FoodPicker(
                        foods,
                        online,
                        onPick = { f ->
                            picked = f
                            grams = numberText(f.servingG ?: DEFAULT_GRAMS)
                        },
                        onCreate = { creating = true },
                    )
                } else {
                    GramsStep(chosen, meal, grams) { grams = it }
                }
            }
        },
        confirmButton = {
            if (chosen != null) {
                val g = parseNumber(grams)
                TextButton(onClick = { g?.let { onAdd(chosen, it) } }, enabled = g != null && g > 0) { Text(stringResource(R.string.propuesta11_add)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Buscador: primero los alimentos propios; debajo, buscar en internet o escanear el código de barras. */
@Composable
private fun FoodPicker(foods: List<Food>, online: OnlineSearch, onPick: (Food) -> Unit, onCreate: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        query,
        { query = it },
        label = { Text(stringResource(R.string.propuesta11_search)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { if (query.trim().length >= 2) online.onSearch(query) }),
    )
    val shown = foods.filter { it.name.contains(query.trim(), ignoreCase = true) }
    if (shown.isEmpty() && online.state == NutritionViewModel.Online.Idle) {
        Text(stringResource(R.string.propuesta11_no_foods_search), style = MaterialTheme.typography.bodySmall)
    }
    shown.forEach { f -> FoodOption(f) { onPick(f) } }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { online.onSearch(query) }, enabled = query.trim().length >= 2, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Search, null)
            Text(stringResource(R.string.propuesta11_search_online), Modifier.padding(start = 8.dp), maxLines = 2)
        }
        IconButton(onClick = online.onScan) { Icon(Icons.Default.QrCodeScanner, stringResource(R.string.propuesta11_scan)) }
    }
    OnlineResults(online.state, onPick)
    TextButton(onClick = onCreate) {
        Icon(Icons.Default.Add, null)
        Text(stringResource(R.string.propuesta11_new_food), Modifier.padding(start = 8.dp))
    }
}

/** Lo que ha devuelto Open Food Facts (o por qué no hay nada), con su atribución. */
@Composable
private fun OnlineResults(state: NutritionViewModel.Online, onPick: (Food) -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when (state) {
        NutritionViewModel.Online.Idle -> Unit
        NutritionViewModel.Online.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
        NutritionViewModel.Online.NotFound -> Text(stringResource(R.string.propuesta11_online_none), style = MaterialTheme.typography.bodySmall, color = muted)
        NutritionViewModel.Online.Failed -> Text(stringResource(R.string.propuesta11_online_error), style = MaterialTheme.typography.bodySmall, color = muted)
        NutritionViewModel.Online.ScanFailed -> Text(stringResource(R.string.propuesta11_scan_error), style = MaterialTheme.typography.bodySmall, color = muted)
        is NutritionViewModel.Online.Results -> {
            state.foods.forEach { f -> FoodOption(f) { onPick(f) } }
            Text(stringResource(R.string.propuesta11_off_credit), style = MaterialTheme.typography.labelSmall, color = muted)
        }
    }
}

@Composable
private fun FoodOption(f: Food, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(onClick = onClick).padding(vertical = 6.dp)) {
        Text(f.name, style = MaterialTheme.typography.bodyLarge)
        Text(foodSummary(f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Cuántos gramos del alimento elegido, con su ración de un toque y lo que aporta. */
@Composable
private fun GramsStep(chosen: Food, meal: Meal, grams: String, onGrams: (String) -> Unit) {
    Text(chosen.name, style = MaterialTheme.typography.titleMedium)
    GramsField(grams, onGrams)
    chosen.servingG?.let { s ->
        FilterChip(selected = parseNumber(grams) == s, onClick = { onGrams(numberText(s)) }, label = { Text(stringResource(R.string.propuesta11_serving, s.roundToInt())) })
    }
    parseNumber(grams)?.let { g ->
        val e = NutritionMath.entry(chosen, g, meal, 0)
        Text(stringResource(R.string.propuesta11_entry_detail, g.roundToInt(), e.kcal.roundToInt(), e.proteinG.roundToInt()), style = MaterialTheme.typography.bodySmall)
    }
}

private const val DEFAULT_GRAMS = 100.0

@Composable
private fun GramsField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value,
        { t -> onChange(t.filter { it.isDigit() || it == ',' || it == '.' }.take(7)) },
        label = { Text(stringResource(R.string.propuesta11_grams_eaten)) },
        singleLine = true,
        isError = value.isNotEmpty() && parseNumber(value) == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

/** Crear o cambiar un alimento propio (valores por 100 g); al añadir a una comida, también cuánto se ha comido. */
@Composable
private fun FoodEditorDialog(initial: Food?, askGrams: Boolean, onSave: (Food, Double?) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var kcal by rememberSaveable { mutableStateOf(numberText(initial?.kcal)) }
    var protein by rememberSaveable { mutableStateOf(numberText(initial?.proteinG)) }
    var carbs by rememberSaveable { mutableStateOf(numberText(initial?.carbsG)) }
    var fat by rememberSaveable { mutableStateOf(numberText(initial?.fatG)) }
    var serving by rememberSaveable { mutableStateOf(numberText(initial?.servingG)) }
    var grams by rememberSaveable { mutableStateOf("") }
    val valid = name.isNotBlank() && parseNumber(kcal) != null && listOf(protein, carbs, fat, serving, grams).all(::blankOrNumber)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.propuesta11_new_food else R.string.propuesta11_edit_food)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(name, { name = it.take(60) }, label = { Text(stringResource(R.string.propuesta11_food_name)) }, singleLine = true)
                Text(stringResource(R.string.propuesta11_per_100g), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                NumberField(kcal, stringResource(R.string.propuesta11_field_kcal)) { kcal = it }
                NumberField(protein, stringResource(R.string.propuesta11_field_protein)) { protein = it }
                NumberField(carbs, stringResource(R.string.propuesta11_field_carbs)) { carbs = it }
                NumberField(fat, stringResource(R.string.propuesta11_field_fat)) { fat = it }
                NumberField(serving, stringResource(R.string.propuesta11_field_serving)) { serving = it }
                if (askGrams) GramsField(grams) { grams = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(buildFood(initial?.id, name, listOf(kcal, protein, carbs, fat), serving), if (askGrams) parseNumber(grams) else null) },
                enabled = valid,
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun blankOrNumber(s: String) = s.isBlank() || parseNumber(s) != null

/** El alimento escrito en el editor: [values] son kcal, proteína, hidratos y grasa (por 100 g). */
private fun buildFood(id: String?, name: String, values: List<String>, serving: String): Food {
    val v = values.map { parseNumber(it) ?: 0.0 }
    return Food(
        id = id ?: com.bestrong.core.util.newId(),
        name = name.trim(),
        kcal = v[0],
        proteinG = v[1],
        carbsG = v[2],
        fatG = v[3],
        servingG = parseNumber(serving)?.takeIf { it > 0 },
    )
}

@Composable
private fun NumberField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value,
        { t -> onChange(t.filter { it.isDigit() || it == ',' || it == '.' }.take(7)) },
        label = { Text(label) },
        singleLine = true,
        isError = value.isNotEmpty() && parseNumber(value) == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

/** Objetivo diario a mano, o volver al recomendado. */
@Composable
private fun TargetDialog(current: NutritionTarget?, hasRecommended: Boolean, onSave: (NutritionTarget?) -> Unit, onDismiss: () -> Unit) {
    var kcal by rememberSaveable { mutableStateOf(current?.kcal?.toString().orEmpty()) }
    var protein by rememberSaveable { mutableStateOf(current?.proteinG?.toString().orEmpty()) }
    var carbs by rememberSaveable { mutableStateOf(current?.carbsG?.toString().orEmpty()) }
    var fat by rememberSaveable { mutableStateOf(current?.fatG?.toString().orEmpty()) }
    val values = listOf(kcal, protein, carbs, fat).map { parseNumber(it)?.roundToInt() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.propuesta11_target_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                NumberField(kcal, stringResource(R.string.propuesta11_field_kcal_day)) { kcal = it }
                NumberField(protein, stringResource(R.string.propuesta11_field_protein)) { protein = it }
                NumberField(carbs, stringResource(R.string.propuesta11_field_carbs)) { carbs = it }
                NumberField(fat, stringResource(R.string.propuesta11_field_fat)) { fat = it }
                if (hasRecommended) {
                    TextButton(onClick = { onSave(null) }) { Text(stringResource(R.string.propuesta11_use_recommended)) }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(NutritionTarget(values[0] ?: 0, values[1] ?: 0, values[2] ?: 0, values[3] ?: 0)) },
                enabled = values.all { it != null } && (values[0] ?: 0) > 0,
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
