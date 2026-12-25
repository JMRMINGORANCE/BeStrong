package com.bestrong.core.nutrition

import com.bestrong.core.util.newId
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** Comida del día en la que se apunta un alimento (propuesta #11). */
@Serializable
enum class Meal { BREAKFAST, LUNCH, SNACK, DINNER }

/** Alimento propio: valores por cada 100 g y, si se quiere, el peso de una ración. Solo en el dispositivo. */
@Serializable
data class Food(
    val id: String = newId(),
    val name: String,
    val kcal: Double,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    /** Gramos de una ración habitual (null = sin ración). */
    val servingG: Double? = null,
)

/**
 * Un alimento apuntado un día. Guarda sus valores ya calculados (y el nombre): si luego se cambia o se borra el
 * alimento, lo ya comido no cambia.
 */
@Serializable
data class FoodEntry(
    val id: String = newId(),
    /** Día (LocalDate.toEpochDay) en que se comió. */
    val epochDay: Long,
    val meal: Meal = Meal.LUNCH,
    val foodId: String? = null,
    val name: String,
    val grams: Double,
    val kcal: Double,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    /** Cuándo se apuntó (para la hora de la comida); null en lo apuntado antes de guardarla o para otro día. */
    val loggedAtEpochMs: Long? = null,
)

/** Objetivo diario elegido a mano (si no hay, se usa el recomendado). */
@Serializable
data class NutritionTarget(val kcal: Int, val proteinG: Int, val carbsG: Int, val fatG: Int)

/** Todo lo de nutrición: alimentos propios, lo apuntado y el objetivo a mano. */
@Serializable
data class NutritionLog(
    val foods: List<Food> = emptyList(),
    val entries: List<FoodEntry> = emptyList(),
    val customTarget: NutritionTarget? = null,
) {
    val isEmpty: Boolean get() = foods.isEmpty() && entries.isEmpty() && customTarget == null
}

/** Suma de kcal y macros. */
data class Totals(val kcal: Double = 0.0, val proteinG: Double = 0.0, val carbsG: Double = 0.0, val fatG: Double = 0.0) {
    operator fun plus(o: Totals) = Totals(kcal + o.kcal, proteinG + o.proteinG, carbsG + o.carbsG, fatG + o.fatG)
}

object NutritionMath {
    /** Lo que aporta [grams] g de [food], apuntado en [meal] del día [epochDay] (a la hora [loggedAtEpochMs], si se sabe). */
    fun entry(food: Food, grams: Double, meal: Meal, epochDay: Long, loggedAtEpochMs: Long? = null): FoodEntry {
        val f = grams / 100.0
        return FoodEntry(
            epochDay = epochDay, meal = meal, foodId = food.id, name = food.name, grams = grams,
            kcal = food.kcal * f, proteinG = food.proteinG * f, carbsG = food.carbsG * f, fatG = food.fatG * f,
            loggedAtEpochMs = loggedAtEpochMs,
        )
    }

    /** Hora de una comida: la del primero de sus alimentos con hora; null si ninguno la tiene. */
    fun mealTime(entries: List<FoodEntry>): Long? = entries.mapNotNull { it.loggedAtEpochMs }.minOrNull()

    fun totals(entries: List<FoodEntry>): Totals =
        entries.fold(Totals()) { acc, e -> acc + Totals(e.kcal, e.proteinG, e.carbsG, e.fatG) }

    /** Totales de cada día de [from] a [to] (incluidos), también los días sin nada (a cero). */
    fun daily(log: NutritionLog, from: Long, to: Long): List<Pair<Long, Totals>> {
        val byDay = log.entries.groupBy { it.epochDay }
        return (from..to).map { day -> day to totals(byDay[day].orEmpty()) }
    }

    /** Media diaria de los días con algo apuntado entre [from] y [to] (null si no hay ninguno). */
    fun averageLogged(log: NutritionLog, from: Long, to: Long): Totals? {
        val days = daily(log, from, to).filter { it.second.kcal > 0 }
        if (days.isEmpty()) return null
        val sum = days.fold(Totals()) { acc, d -> acc + d.second }
        val n = days.size.toDouble()
        return Totals(sum.kcal / n, sum.proteinG / n, sum.carbsG / n, sum.fatG / n)
    }

    /** Los alimentos más usados primero (para elegir rápido) y luego por nombre. */
    fun frequentFoods(log: NutritionLog): List<Food> {
        val uses = log.entries.groupingBy { it.foodId }.eachCount()
        return log.foods.sortedWith(compareByDescending<Food> { uses[it.id] ?: 0 }.thenBy { it.name.lowercase() })
    }

    /** Junta dos registros (copia de seguridad): añade los alimentos y lo apuntado que no estén (por id). */
    fun merge(local: NutritionLog, incoming: NutritionLog): NutritionLog {
        val foodIds = local.foods.mapTo(HashSet()) { it.id }
        val entryIds = local.entries.mapTo(HashSet()) { it.id }
        return local.copy(
            foods = local.foods + incoming.foods.filter { it.id !in foodIds },
            entries = local.entries + incoming.entries.filter { it.id !in entryIds },
            customTarget = local.customTarget ?: incoming.customTarget,
        )
    }

    /** Cuántos elementos de [incoming] no están en [local]. */
    fun newItems(local: NutritionLog, incoming: NutritionLog): Int {
        val foodIds = local.foods.mapTo(HashSet()) { it.id }
        val entryIds = local.entries.mapTo(HashSet()) { it.id }
        return incoming.foods.count { it.id !in foodIds } + incoming.entries.count { it.id !in entryIds }
    }

    /** Redondeo para enseñar: kcal a 50, gramos a 5. */
    fun roundKcal(v: Double): Int = (v / 50.0).roundToInt() * 50
    fun roundGrams(v: Double): Int = (v / 5.0).roundToInt() * 5
}
