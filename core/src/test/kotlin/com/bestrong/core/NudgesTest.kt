package com.bestrong.core

import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.Routine
import com.bestrong.core.model.RoutineExercise
import com.bestrong.core.session.WorkoutEditor
import com.bestrong.core.training.Nudge
import com.bestrong.core.training.Nudges
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NudgesTest {
    // Miércoles
    private val today = LocalDate.of(2026, 12, 30)
    private val row = ExerciseLibrary.byId("barbell_row")!!
    private val routine = Routine(name = "Torso", exercises = listOf(RoutineExercise(exercise = bench)))

    @Test
    fun forgottenMajorMuscleWhileTrainingOtherwise() {
        val history = listOf(
            finishedWorkout("1", today.minusDays(8), squat to listOf(done(100.0, 5))),
            finishedWorkout("2", today.minusDays(6), bench to listOf(done(80.0, 5))),
            finishedWorkout("3", today.minusDays(1), row to listOf(done(60.0, 8))),
        )
        val gap = Nudges.compute(history, null, weeklyGoal = 0, today, UTC).filterIsInstance<Nudge.MuscleGap>().single()
        // Cuádriceps lleva 8 días (más que pecho, 6)
        assertEquals(MuscleGroup.QUADRICEPS, gap.muscle)
        assertEquals(8, gap.days)
    }

    @Test
    fun noMuscleNudgeWhenNotTrainingAtAll() {
        val history = listOf(finishedWorkout("1", today.minusDays(9), squat to listOf(done(100.0, 5))))
        assertTrue(Nudges.compute(history, null, 0, today, UTC).none { it is Nudge.MuscleGap })
    }

    @Test
    fun oneSessionLeftForTheWeeklyGoal() {
        val history = listOf(
            finishedWorkout("1", today.minusDays(2), bench to listOf(done(80.0, 5))),
            finishedWorkout("2", today.minusDays(1), row to listOf(done(60.0, 8))),
        )
        val goal = Nudges.compute(history, null, weeklyGoal = 3, today, UTC).filterIsInstance<Nudge.OneSessionLeft>().single()
        assertEquals(2, goal.done)
        assertTrue(Nudges.compute(history, null, weeklyGoal = 4, today, UTC).none { it is Nudge.OneSessionLeft })
    }

    @Test
    fun nearRecordWhenTodaysRoutineHasTheLift() {
        val history = listOf(
            finishedWorkout("1", today.minusDays(7), bench to listOf(done(100.0, 5))),
            finishedWorkout("2", today.minusDays(3), bench to listOf(done(97.5, 5))),
        )
        val nudges = Nudges.compute(history, routine, 0, today, UTC)
        val near = nudges.first() as Nudge.NearRecord
        assertEquals("bench_press", near.exercise.id)
        // 116,7 − 113,75 = 2,9 → 3 kg
        assertEquals(3.0, near.gapKg, 0.001)
        // Sin esa rutina hoy, nada
        assertTrue(Nudges.compute(history, null, 0, today, UTC).none { it is Nudge.NearRecord })
    }

    @Test
    fun noNearRecordWhenFarOrAlreadyAtTheRecord() {
        val far = listOf(
            finishedWorkout("1", today.minusDays(7), bench to listOf(done(100.0, 5))),
            finishedWorkout("2", today.minusDays(3), bench to listOf(done(80.0, 5))),
        )
        assertTrue(Nudges.compute(far, routine, 0, today, UTC).none { it is Nudge.NearRecord })
        val atRecord = listOf(finishedWorkout("1", today.minusDays(3), bench to listOf(done(100.0, 5))))
        assertTrue(Nudges.compute(atRecord, routine, 0, today, UTC).none { it is Nudge.NearRecord })
    }

    @Test
    fun trainedTodayOnlyKeepsTheMuscleNudge() {
        val history = listOf(
            finishedWorkout("1", today.minusDays(7), bench to listOf(done(100.0, 5)), squat to listOf(done(100.0, 5))),
            finishedWorkout("2", today.minusDays(3), bench to listOf(done(97.5, 5))),
            finishedWorkout("3", today, row to listOf(done(60.0, 8))),
        )
        val nudges = Nudges.compute(history, routine, weeklyGoal = 4, today, UTC)
        assertNull(nudges.firstOrNull { it is Nudge.NearRecord || it is Nudge.OneSessionLeft })
        assertNotNull(nudges.firstOrNull { it is Nudge.MuscleGap })
        assertTrue(Nudges.compute(emptyList(), routine, 3, today, UTC).isEmpty())
    }

    @Test
    fun pickerSupersetGroupsTheAddedExercises() {
        val w = WorkoutEditor.addExercises(WorkoutEditor.empty(0), listOf(bench, row), superset = true)
        val ids = w.exercises.map { it.supersetId }
        assertNotNull(ids[0])
        assertEquals(ids[0], ids[1])
        // Uno solo no hace superserie
        assertNull(WorkoutEditor.addExercises(WorkoutEditor.empty(0), listOf(bench), superset = true).exercises.single().supersetId)
    }
}
