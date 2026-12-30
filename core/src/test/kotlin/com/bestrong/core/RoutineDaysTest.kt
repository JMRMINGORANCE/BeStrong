package com.bestrong.core

import com.bestrong.core.io.Persistence
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.Routine
import com.bestrong.core.model.RoutineExercise
import com.bestrong.core.model.Workout
import com.bestrong.core.model.withDayToggled
import com.bestrong.core.training.QuickRoutines
import org.junit.Assert.assertEquals
import org.junit.Test

/** Días de la semana de cada rutina: cómo se guardan, cómo se marcan y qué sugiere Hoy. */
class RoutineDaysTest {
    private val ex = Exercise(id = "bp", name = "Press", primaryMuscle = MuscleGroup.CHEST)

    private fun r(id: String, days: List<Int> = emptyList(), archived: Boolean = false) =
        Routine(id = id, name = id, days = days, archived = archived, exercises = listOf(RoutineExercise(exercise = ex)))

    private val done = listOf(
        Workout(name = "A", routineId = "a", startedAtEpochMs = 1_000, finishedAtEpochMs = 2_000),
        Workout(name = "C", routineId = "c", startedAtEpochMs = 5_000, finishedAtEpochMs = 6_000),
    )

    @Test
    fun togglingKeepsDaysSortedAndUnique() {
        val routine = r("a").withDayToggled(5).withDayToggled(1).withDayToggled(3)
        assertEquals(listOf(1, 3, 5), routine.days)
        assertEquals(listOf(1, 5), routine.withDayToggled(3).days)
        // Fuera de 1..7 no cambia nada
        assertEquals(routine, routine.withDayToggled(8))
    }

    @Test
    fun oldJsonWithoutDaysStillLoads() {
        val encoded = Persistence.encodeRoutine(r("a", days = listOf(2, 4)))
        assertEquals(listOf(2, 4), Persistence.decodeRoutine(encoded).days)
        val old = Persistence.decodeRoutine("""{"id":"x","name":"Vieja"}""")
        assertEquals(emptyList<Int>(), old.days)
    }

    @Test
    fun todayPrefersRoutineAssignedToTheDay() {
        // Martes: «c» es la única asignada (aunque sea la más reciente)
        assertEquals("c", QuickRoutines.forDay(listOf(r("a"), r("b"), r("c", days = listOf(2))), done, isoDay = 2)?.id)
        // Varias asignadas: la que más tiempo lleva sin hacerse
        assertEquals("a", QuickRoutines.forDay(listOf(r("a", listOf(1)), r("b"), r("c", listOf(1))), done, isoDay = 1)?.id)
    }

    @Test
    fun todayFallsBackWhenNoneAssignedOrArchived() {
        assertEquals("b", QuickRoutines.forDay(listOf(r("a", listOf(1)), r("b"), r("c")), done, isoDay = 3)?.id)
        // Archivada aunque sea su día: no cuenta
        assertEquals("b", QuickRoutines.forDay(listOf(r("a"), r("b"), r("c", listOf(3), archived = true)), done, isoDay = 3)?.id)
    }

    @Test
    fun widgetListStartsWithTodaysRoutineWithoutRepeating() {
        // Martes: «c» (asignada) primero y luego la que más tiempo lleva sin hacerse («b», nunca hecha)
        val routines = listOf(r("a"), r("b"), r("c", listOf(2)))
        assertEquals(listOf("c", "b"), QuickRoutines.pickForDay(routines, done, isoDay = 2).map { it.id })
        // Sin asignadas: igual que pick (sin repetir la primera)
        assertEquals(listOf("b", "a"), QuickRoutines.pickForDay(listOf(r("a"), r("b"), r("c")), done, isoDay = 4).map { it.id })
        assertEquals(listOf("c"), QuickRoutines.pickForDay(routines, done, isoDay = 2, count = 1).map { it.id })
        assertEquals(emptyList<String>(), QuickRoutines.pickForDay(emptyList(), done, isoDay = 2).map { it.id })
    }
}
