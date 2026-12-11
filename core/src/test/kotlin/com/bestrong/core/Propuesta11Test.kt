package com.bestrong.core

import com.bestrong.core.io.Backup
import com.bestrong.core.io.BackupData
import com.bestrong.core.nutrition.Food
import com.bestrong.core.nutrition.Meal
import com.bestrong.core.nutrition.NutritionLog
import com.bestrong.core.nutrition.NutritionMath
import com.bestrong.core.nutrition.NutritionTargets
import com.bestrong.core.nutrition.Recommendation
import com.bestrong.core.stats.Sex
import com.bestrong.core.training.Goal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Propuesta #11: comidas, macros y objetivo diario. */
class Propuesta11Test {
    private val rice = Food(id = "rice", name = "Arroz", kcal = 130.0, proteinG = 2.7, carbsG = 28.0, fatG = 0.3, servingG = 200.0)

    @Test fun entryScalesPer100g() {
        val e = NutritionMath.entry(rice, 200.0, Meal.LUNCH, 10)
        assertEquals(260.0, e.kcal, 1e-9)
        assertEquals(5.4, e.proteinG, 1e-9)
        assertEquals("Arroz", e.name)
        val totals = NutritionMath.totals(listOf(e, NutritionMath.entry(rice, 100.0, Meal.DINNER, 10)))
        assertEquals(390.0, totals.kcal, 1e-9)
    }

    @Test fun dailyAndAverage() {
        val log = NutritionLog(foods = listOf(rice), entries = listOf(NutritionMath.entry(rice, 100.0, Meal.LUNCH, 1), NutritionMath.entry(rice, 300.0, Meal.LUNCH, 3)))
        val days = NutritionMath.daily(log, 1, 3)
        assertEquals(listOf(130.0, 0.0, 390.0), days.map { it.second.kcal })
        assertEquals(260.0, NutritionMath.averageLogged(log, 1, 3)!!.kcal, 1e-9)
        assertNull(NutritionMath.averageLogged(log, 4, 5))
    }

    @Test fun recommendationExample() {
        // Hombre, 80 kg, 180 cm, 30 años, 4 días, ganar músculo (TMB 1780 × 1,45 + 10 %) → 2850 kcal, 145 g proteína, 80 g grasa, 390 g hidratos
        val r = NutritionTargets.recommend(80.0, Sex.MALE, Goal.HYPERTROPHY, 4, 180, 1996, 2026) as Recommendation.Target
        assertEquals(2850, r.target.kcal)
        assertEquals(2600, r.maintenanceKcal)
        assertEquals(145, r.target.proteinG)
        assertEquals(80, r.target.fatG)
        assertEquals(390, r.target.carbsG)
    }

    @Test fun safetyLimits() {
        assertEquals(Recommendation.NeedsWeight, NutritionTargets.recommend(null, Sex.MALE, Goal.GENERAL, 3, currentYear = 2026))
        assertEquals(Recommendation.AskProfessional, NutritionTargets.recommend(60.0, Sex.FEMALE, Goal.GENERAL, 3, 165, 2012, 2026))
        assertEquals(Recommendation.AskProfessional, NutritionTargets.recommend(45.0, Sex.FEMALE, Goal.FAT_LOSS, 3, 170, 1990, 2026))
        // Mujer pequeña perdiendo grasa: nunca por debajo de 1200 kcal
        val small = NutritionTargets.recommend(50.0, Sex.FEMALE, Goal.FAT_LOSS, 1, 155, 1960, 2026) as Recommendation.Target
        assertTrue(small.target.kcal >= 1200)
        assertTrue(small.olderAdult.not())
        val older = NutritionTargets.recommend(70.0, Sex.MALE, Goal.GENERAL, 3, 175, 1950, 2026) as Recommendation.Target
        assertTrue(older.olderAdult)
        assertTrue(older.target.carbsG >= 0)
    }

    @Test fun backupRoundTripAndMerge() {
        val log = NutritionLog(foods = listOf(rice), entries = listOf(NutritionMath.entry(rice, 150.0, Meal.BREAKFAST, 5)))
        val back = Backup.decode(Backup.encode(BackupData(nutrition = log))).nutrition!!
        assertEquals(log, back)
        assertNull(Backup.decode(Backup.encode(BackupData())).nutrition)
        val other = NutritionLog(entries = listOf(NutritionMath.entry(rice, 50.0, Meal.SNACK, 6)))
        assertEquals(1, NutritionMath.newItems(log, other))
        assertEquals(2, NutritionMath.merge(log, other).entries.size)
        assertEquals(0, NutritionMath.newItems(NutritionMath.merge(log, other), log))
    }
}
