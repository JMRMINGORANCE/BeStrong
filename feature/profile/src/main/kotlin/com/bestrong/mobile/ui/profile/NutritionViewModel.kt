package com.bestrong.mobile.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bestrong.core.nutrition.Food
import com.bestrong.core.nutrition.FoodEntry
import com.bestrong.core.nutrition.Meal
import com.bestrong.core.nutrition.NutritionLog
import com.bestrong.core.nutrition.NutritionMath
import com.bestrong.core.nutrition.NutritionTarget
import com.bestrong.core.nutrition.NutritionTargets
import com.bestrong.core.nutrition.Recommendation
import com.bestrong.mobile.data.BeStrongRepository
import com.bestrong.mobile.data.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Progreso → Comida (propuesta #11): alimentos propios, lo comido cada día por comidas, el objetivo diario (el
 * recomendado a partir del peso, el perfil y el objetivo de entrenamiento, o uno a mano) y la evolución. Todo se queda
 * en el móvil.
 */
@HiltViewModel
class NutritionViewModel @Inject constructor(
    private val repo: BeStrongRepository,
    private val settingsStore: SettingsStore,
) : ViewModel() {
    val log: StateFlow<NutritionLog> = repo.nutrition

    /** Día que se está viendo (epochDay). */
    val day = MutableStateFlow(LocalDate.now().toEpochDay())

    /** El objetivo recomendado (o por qué no lo hay) con el último peso apuntado y los ajustes. */
    val recommendation: StateFlow<Recommendation> = combine(repo.measurements, settingsStore.settings) { measurements, s ->
        val weight = measurements.filter { it.weightKg != null }.maxByOrNull { it.dateEpochMs }?.weightKg
        NutritionTargets.recommend(weight, s.sex, s.trainingGoal, s.weeklyGoal, s.heightCm, s.birthYear, LocalDate.now().year)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), Recommendation.NeedsWeight)

    /** El objetivo que se usa: el puesto a mano o, si no, el recomendado. */
    val target: StateFlow<NutritionTarget?> = combine(log, recommendation) { l, r ->
        l.customTarget ?: (r as? Recommendation.Target)?.target
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    fun moveDay(delta: Int) {
        // No se apunta en el futuro
        day.value = (day.value + delta).coerceAtMost(LocalDate.now().toEpochDay())
    }

    fun goToday() {
        day.value = LocalDate.now().toEpochDay()
    }

    /**
     * Apunta [grams] g de [food] en [meal] del día que se ve. Uno de Open Food Facts se guarda además en «Mis alimentos»
     * (o se actualiza, si ya estaba), para la próxima vez y sin conexión.
     */
    fun add(food: Food, grams: Double, meal: Meal) = viewModelScope.launch {
        val entry = NutritionMath.entry(food, grams, meal, day.value, loggedNow())
        repo.updateNutrition { l ->
            val foods = if (l.foods.any { it.id == food.id }) l.foods.map { if (it.id == food.id) food else it } else l.foods + food
            l.copy(foods = foods, entries = l.entries + entry)
        }
    }

    /** Crea (o cambia, si ya existe por id) un alimento propio y, si se dan gramos, lo apunta. */
    fun saveFood(food: Food, gramsToLog: Double?, meal: Meal) = viewModelScope.launch {
        repo.updateNutrition { l ->
            val foods = if (l.foods.any { it.id == food.id }) l.foods.map { if (it.id == food.id) food else it } else l.foods + food
            val entry = gramsToLog?.takeIf { it > 0 }?.let { NutritionMath.entry(food, it, meal, day.value, loggedNow()) }
            l.copy(foods = foods, entries = l.entries + listOfNotNull(entry))
        }
    }

    /** La hora de ahora si se apunta en el día de hoy; en otro día no se sabe a qué hora se comió. */
    private fun loggedNow(): Long? = System.currentTimeMillis().takeIf { day.value == LocalDate.now().toEpochDay() }

    /** Borra un alimento propio (lo ya apuntado se queda: guarda sus valores). */
    fun deleteFood(id: String) = viewModelScope.launch {
        repo.updateNutrition { l -> l.copy(foods = l.foods.filterNot { it.id == id }) }
    }

    fun deleteEntry(entry: FoodEntry) = viewModelScope.launch {
        repo.updateNutrition { l -> l.copy(entries = l.entries.filterNot { it.id == entry.id }) }
    }

    /** Búsqueda en Open Food Facts: nada, buscando, resultados, sin resultados o sin conexión. */
    sealed interface Online {
        data object Idle : Online
        data object Loading : Online
        data class Results(val foods: List<Food>) : Online
        data object NotFound : Online
        data object Failed : Online

        /** El escáner no se pudo abrir (sin Google Play services) o no leyó ningún código. */
        data object ScanFailed : Online
    }

    private val _online = MutableStateFlow<Online>(Online.Idle)
    val online: StateFlow<Online> = _online

    private var onlineJob: kotlinx.coroutines.Job? = null

    /** Busca [query] en Open Food Facts (solo al pedirlo: el servicio limita las búsquedas por minuto). */
    fun searchOnline(query: String, lang: String) {
        if (query.isBlank()) return
        runOnline { FoodSearchApi.search(query, lang) }
    }

    /** Busca el producto de un código de barras escaneado o escrito. */
    fun lookupBarcode(raw: String, lang: String) {
        val code = com.bestrong.core.nutrition.OpenFoodFacts.cleanBarcode(raw) ?: run {
            _online.value = Online.NotFound
            return
        }
        runOnline { listOfNotNull(FoodSearchApi.byBarcode(code, lang)) }
    }

    private fun runOnline(fetch: suspend () -> List<Food>) {
        onlineJob?.cancel()
        _online.value = Online.Loading
        onlineJob = viewModelScope.launch {
            _online.value = runCatching { fetch() }.fold(
                { if (it.isEmpty()) Online.NotFound else Online.Results(it) },
                { if (it is kotlinx.coroutines.CancellationException) throw it else Online.Failed },
            )
        }
    }

    fun scanFailed() {
        _online.value = Online.ScanFailed
    }

    fun clearOnline() {
        onlineJob?.cancel()
        _online.value = Online.Idle
    }

    /** Objetivo a mano (null = volver al recomendado). */
    fun setCustomTarget(target: NutritionTarget?) = viewModelScope.launch {
        repo.updateNutrition { it.copy(customTarget = target) }
    }

    private companion object {
        const val STOP_MS = 5_000L
    }
}
