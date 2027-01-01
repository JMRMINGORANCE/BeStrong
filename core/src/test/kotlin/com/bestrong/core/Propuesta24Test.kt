package com.bestrong.core

import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.Routine
import com.bestrong.core.model.RoutineExercise
import com.bestrong.core.model.RoutineSet
import com.bestrong.core.model.SetType
import com.bestrong.core.stats.WorkoutStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Propuesta #24: series por músculo de toda la semana en el editor de rutinas. */
class Propuesta24Test {
    private fun routine(id: String, sets: Int, days: List<Int> = emptyList(), folder: String? = null, exercise: String = "cable_curl") = Routine(
        id = id,
        name = id,
        days = days,
        folder = folder,
        exercises = listOf(
            RoutineExercise(exercise = ExerciseLibrary.byId(exercise)!!, sets = listOf(RoutineSet(type = SetType.WARMUP)) + List(sets) { RoutineSet() }),
        ),
    )

    @Test fun withDaysEachRoutineCountsOncePerDay() {
        val a = routine("a", 3, days = listOf(1, 4))
        val b = routine("b", 4, days = listOf(2), folder = "Otra")
        val week = WorkoutStats.routineWeek(a, listOf(a, b, routine("sin días", 9), b.copy(id = "archivada", archived = true)))!!
        assertTrue(week.planned)
        assertEquals(listOf("a" to 2, "b" to 1), week.sessions.map { (r, times) -> r.id to times })
        // Sin el calentamiento
        assertEquals(10.0, week.setsPerMuscle.getValue(MuscleGroup.BICEPS), 0.0)
    }

    @Test fun theDraftReplacesItsStoredVersion() {
        val stored = routine("a", 3, days = listOf(1))
        val other = routine("b", 4, days = listOf(2))
        assertEquals(9.0, WorkoutStats.routineWeek(routine("a", 5, days = listOf(1)), listOf(stored, other))!!.setsPerMuscle.getValue(MuscleGroup.BICEPS), 0.0)
        // Una rutina nueva también cuenta
        assertEquals(8.0, WorkoutStats.routineWeek(routine("nueva", 1, days = listOf(5)), listOf(stored, other))!!.setsPerMuscle.getValue(MuscleGroup.BICEPS), 0.0)
    }

    @Test fun withoutDaysItAddsUpItsFolder() {
        val a = routine("a", 3, folder = "Plan")
        val week = WorkoutStats.routineWeek(a, listOf(a, routine("b", 4, days = listOf(1, 3), folder = "Plan"), routine("c", 5)))!!
        assertFalse(week.planned)
        assertEquals(7.0, week.setsPerMuscle.getValue(MuscleGroup.BICEPS), 0.0)
    }

    @Test fun nothingToAddUpWithASingleSession() {
        val a = routine("a", 3, days = listOf(1))
        assertNull(WorkoutStats.routineWeek(a, listOf(a)))
        assertNull(WorkoutStats.routineWeek(a.copy(archived = true), listOf(a, routine("b", 2, days = listOf(2)))))
        assertNull(WorkoutStats.routineWeek(routine("x", 3), emptyList()))
        // Dos días de la misma rutina ya son una semana
        assertEquals(6.0, WorkoutStats.routineWeek(a.copy(days = listOf(1, 5)), listOf(a))!!.setsPerMuscle.getValue(MuscleGroup.BICEPS), 0.0)
    }
}
