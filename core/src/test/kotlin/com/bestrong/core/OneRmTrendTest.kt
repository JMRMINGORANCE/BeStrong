package com.bestrong.core

import com.bestrong.core.model.SetType
import com.bestrong.core.stats.OneRmTrend
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OneRmTrendTest {
    private val start = LocalDate.of(2026, 1, 5)

    @Test fun bestPerWorkoutInDateOrder() {
        val history = listOf(
            finishedWorkout("b", start.plusDays(7), bench to listOf(done(100.0, 1))),
            finishedWorkout("a", start, bench to listOf(done(75.0, 10), done(80.0, 1))),
            finishedWorkout("c", start.plusDays(14), squat to listOf(done(140.0, 3))),
        )
        assertEquals(listOf(100.0, 100.0), OneRmTrend.series(bench.id, history))
        assertEquals(0.0, OneRmTrend.delta(OneRmTrend.series(bench.id, history))!!, 0.001)
    }

    @Test fun keepsLastPointsAndSkipsWarmupOnly() {
        val history = (0 until 12).map { i -> finishedWorkout("w$i", start.plusDays(i * 7L), bench to listOf(done(60.0 + i, 1))) } +
            finishedWorkout("warm", start.plusDays(100), bench to listOf(done(200.0, 1).copy(type = SetType.WARMUP)))
        val series = OneRmTrend.series(bench.id, history)
        assertEquals(OneRmTrend.DEFAULT_POINTS, series.size)
        assertEquals(64.0, series.first(), 0.001)
        assertEquals(71.0, series.last(), 0.001)
        assertEquals(7.0, OneRmTrend.delta(series)!!, 0.001)
    }

    @Test fun noDeltaWithFewPoints() {
        assertNull(OneRmTrend.delta(listOf(100.0)))
        assertTrue(OneRmTrend.series(bench.id, emptyList()).isEmpty())
    }
}

class MealTimeTest {
    private val food = com.bestrong.core.nutrition.Food(name = "Arroz", kcal = 130.0)

    @Test fun earliestTimedEntry() {
        val m = com.bestrong.core.nutrition.Meal.LUNCH
        val a = com.bestrong.core.nutrition.NutritionMath.entry(food, 100.0, m, 1, loggedAtEpochMs = 2_000)
        val b = com.bestrong.core.nutrition.NutritionMath.entry(food, 100.0, m, 1, loggedAtEpochMs = 1_000)
        val old = com.bestrong.core.nutrition.NutritionMath.entry(food, 100.0, m, 1)
        assertEquals(1_000L, com.bestrong.core.nutrition.NutritionMath.mealTime(listOf(a, old, b)))
        assertNull(com.bestrong.core.nutrition.NutritionMath.mealTime(listOf(old)))
        assertNull(com.bestrong.core.nutrition.NutritionMath.mealTime(emptyList()))
    }

    @Test fun oldJsonWithoutTimeStillLoads() {
        val json = """{"epochDay":1,"name":"Arroz","grams":100.0,"kcal":130.0}"""
        val e = kotlinx.serialization.json.Json.decodeFromString(com.bestrong.core.nutrition.FoodEntry.serializer(), json)
        assertNull(e.loggedAtEpochMs)
    }
}
