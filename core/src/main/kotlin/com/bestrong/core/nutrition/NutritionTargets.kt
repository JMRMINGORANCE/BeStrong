package com.bestrong.core.nutrition

import com.bestrong.core.stats.Sex
import com.bestrong.core.training.Goal

/** Resultado de la recomendación: el objetivo, o por qué no se da ninguno. */
sealed interface Recommendation {
    /** [olderAdult]: más de 70 años, el aviso pide consultar con el médico. */
    data class Target(val target: NutritionTarget, val maintenanceKcal: Int, val olderAdult: Boolean) : Recommendation

    /** Sin peso registrado (o fuera de rango): hay que apuntarlo en Medidas. */
    data object NeedsWeight : Recommendation

    /** Menor de edad o IMC bajo: mejor un profesional sanitario. */
    data object AskProfessional : Recommendation
}

/**
 * Objetivo diario orientativo de kcal y macros (propuesta #11), según las pautas de la ISSN y el ACSM: gasto en
 * reposo de Mifflin-St Jeor por un factor de actividad según los días de entreno, ajuste por objetivo con límites de
 * seguridad, proteína por kilo según el objetivo, grasa al menos el 25 % de las kcal (y 0,6 g/kg) y el resto hidratos.
 */
object NutritionTargets {
    const val MIN_WEIGHT = 35.0
    const val MAX_WEIGHT = 250.0
    private const val DEFAULT_AGE = 30
    private const val DEFAULT_HEIGHT_MALE = 175
    private const val DEFAULT_HEIGHT_FEMALE = 162
    private const val ADULT_AGE = 18
    private const val OLDER_AGE = 70
    private const val LOW_BMI = 18.5
    private const val LEAN_BMI = 20.0
    private const val OBESE_BMI = 30.0
    private const val REFERENCE_BMI = 25.0
    private const val MIN_FAT_PER_KG = 0.6

    fun recommend(
        weightKg: Double?,
        sex: Sex,
        goal: Goal,
        trainingDaysPerWeek: Int,
        heightCm: Int? = null,
        birthYear: Int? = null,
        currentYear: Int,
    ): Recommendation {
        val age = birthYear?.let { currentYear - it }
        val bmi = if (weightKg != null && heightCm != null) weightKg / ((heightCm / 100.0) * (heightCm / 100.0)) else null
        return when {
            weightKg == null || weightKg !in MIN_WEIGHT..MAX_WEIGHT -> Recommendation.NeedsWeight
            isMinor(age) || (bmi != null && bmi < LOW_BMI) -> Recommendation.AskProfessional
            else -> compute(Person(weightKg, sex == Sex.MALE, heightCm, age, bmi), goal, trainingDaysPerWeek)
        }
    }

    private data class Person(val weightKg: Double, val male: Boolean, val heightCm: Int?, val age: Int?, val bmi: Double?)

    private fun isMinor(age: Int?) = age != null && age < ADULT_AGE

    private fun compute(p: Person, goal: Goal, days: Int): Recommendation.Target {
        val h = p.heightCm ?: if (p.male) DEFAULT_HEIGHT_MALE else DEFAULT_HEIGHT_FEMALE
        val bmr = 10 * p.weightKg + 6.25 * h - 5 * (p.age ?: DEFAULT_AGE) + if (p.male) 5 else -161
        val maintenance = bmr * activityFactor(days)
        val lean = p.bmi != null && p.bmi < LEAN_BMI
        val kcal = (maintenance + adjustment(goal, maintenance, lean)).coerceAtLeast(maxOf(bmr, if (p.male) 1500.0 else 1200.0))
        val protein = proteinPerKg(goal) * proteinBase(p)
        var fat = maxOf(0.25 * kcal / 9, MIN_FAT_PER_KG * p.weightKg)
        var carbs = (kcal - 4 * protein - 9 * fat) / 4
        if (carbs < 0) {
            fat = MIN_FAT_PER_KG * p.weightKg
            carbs = ((kcal - 4 * protein - 9 * fat) / 4).coerceAtLeast(0.0)
        }
        val target = NutritionTarget(
            kcal = NutritionMath.roundKcal(kcal),
            proteinG = NutritionMath.roundGrams(protein),
            carbsG = NutritionMath.roundGrams(carbs),
            fatG = NutritionMath.roundGrams(fat),
        )
        return Recommendation.Target(target, NutritionMath.roundKcal(maintenance), olderAdult = p.age != null && p.age > OLDER_AGE)
    }

    /** Con obesidad, la proteína sobre el peso de referencia (IMC 25), no sobre el total. */
    private fun proteinBase(p: Person): Double {
        val m = (p.heightCm ?: return p.weightKg) / 100.0
        return if (p.bmi != null && p.bmi >= OBESE_BMI) REFERENCE_BMI * m * m else p.weightKg
    }

    fun activityFactor(days: Int): Double = when {
        days <= 2 -> 1.375
        days <= 4 -> 1.45
        days <= 6 -> 1.55
        else -> 1.65
    }

    /** kcal a sumar (o restar) al mantenimiento; con IMC por debajo de 20 no se propone déficit. */
    private fun adjustment(goal: Goal, maintenance: Double, lean: Boolean): Double = when (goal) {
        Goal.HYPERTROPHY -> minOf(0.10 * maintenance, 350.0)
        Goal.STRENGTH -> 0.05 * maintenance
        Goal.ENDURANCE, Goal.GENERAL -> 0.0
        Goal.RECOMPOSITION -> if (lean) 0.0 else -0.10 * maintenance
        Goal.FAT_LOSS -> if (lean) 0.0 else -minOf(0.20 * maintenance, 750.0)
    }

    fun proteinPerKg(goal: Goal): Double = when (goal) {
        Goal.HYPERTROPHY, Goal.STRENGTH -> 1.8
        Goal.RECOMPOSITION -> 2.0
        Goal.FAT_LOSS -> 2.2
        Goal.ENDURANCE, Goal.GENERAL -> 1.4
    }
}
