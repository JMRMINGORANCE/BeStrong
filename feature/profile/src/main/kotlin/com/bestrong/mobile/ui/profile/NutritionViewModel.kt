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

    /** Apunta [grams] g de [food] en [meal] del día que se ve. */
    fun add(food: Food, grams: Double, meal: Meal) = viewModelScope.launch {
        val entry = NutritionMath.entry(food, grams, meal, day.value)
        repo.updateNutrition { it.copy(entries = it.entries + entry) }
    }

    /** Crea (o cambia, si ya existe por id) un alimento propio y, si se dan gramos, lo apunta. */
    fun saveFood(food: Food, gramsToLog: Double?, meal: Meal) = viewModelScope.launch {
        repo.updateNutrition { l ->
            val foods = if (l.foods.any { it.id == food.id }) l.foods.map { if (it.id == food.id) food else it } else l.foods + food
            val entry = gramsToLog?.takeIf { it > 0 }?.let { NutritionMath.entry(food, it, meal, day.value) }
            l.copy(foods = foods, entries = l.entries + listOfNotNull(entry))
        }
    }

    /** Borra un alimento propio (lo ya apuntado se queda: guarda sus valores). */
    fun deleteFood(id: String) = viewModelScope.launch {
        repo.updateNutrition { l -> l.copy(foods = l.foods.filterNot { it.id == id }) }
    }

    fun deleteEntry(entry: FoodEntry) = viewModelScope.launch {
        repo.updateNutrition { l -> l.copy(entries = l.entries.filterNot { it.id == entry.id }) }
    }

    /** Objetivo a mano (null = volver al recomendado). */
    fun setCustomTarget(target: NutritionTarget?) = viewModelScope.launch {
        repo.updateNutrition { it.copy(customTarget = target) }
    }

    private companion object {
        const val STOP_MS = 5_000L
    }
}
