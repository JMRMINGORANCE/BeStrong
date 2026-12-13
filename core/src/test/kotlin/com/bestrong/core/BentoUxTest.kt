package com.bestrong.core

import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.TrackingType
import com.bestrong.core.session.StartingWeight
import com.bestrong.core.session.WorkoutEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mejoras de UX del rediseño Bento que viven en el núcleo. */
class BentoUxTest {

    @Test fun newBarbellExerciseStartsWithTheEmptyBar() {
        val w = WorkoutEditor.addExercises(WorkoutEditor.empty(0), listOf(bench))
        assertTrue(w.exercises.single().sets.all { it.weightKg == 20.0 && it.reps == 10 && !it.completed })
    }

    @Test fun historyStillWinsOverTheStartingWeight() {
        val w = WorkoutEditor.addExercises(WorkoutEditor.empty(0), listOf(bench), previousSets = { listOf(done(80.0, 8)) })
        assertEquals(80.0, w.exercises.single().sets.single().weightKg, 0.0)
    }

    @Test fun startingWeightPerEquipment() {
        val byEquipment = ExerciseLibrary.all.groupBy { it.equipment }.mapValues { it.value.first() }
        byEquipment[Equipment.DUMBBELL]?.let { assertEquals(6.0, StartingWeight.forExercise(it), 0.0) }
        byEquipment[Equipment.MACHINE]?.let { assertEquals(15.0, StartingWeight.forExercise(it), 0.0) }
        byEquipment[Equipment.BODYWEIGHT]?.let { assertEquals(0.0, StartingWeight.forExercise(it), 0.0) }
    }

    @Test fun onlyWeightedExercisesGetAStartingWeight() {
        val timed = ExerciseLibrary.all.firstOrNull { it.tracking == TrackingType.DURATION } ?: return
        val w = WorkoutEditor.addExercises(WorkoutEditor.empty(0), listOf(timed))
        assertTrue(w.exercises.single().sets.all { it.weightKg == 0.0 })
    }
}
