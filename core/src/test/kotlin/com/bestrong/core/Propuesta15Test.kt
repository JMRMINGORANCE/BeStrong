package com.bestrong.core

import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Workout
import com.bestrong.core.session.WorkoutEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Propuesta 15: cambiar el orden de los ejercicios de una vez y «Hacer ahora» si la máquina está ocupada. */
class Propuesta15Test {
    private fun workout(vararg ids: String): Workout =
        WorkoutEditor.addExercises(WorkoutEditor.empty(0), ids.map { ExerciseLibrary.byId(it)!! })

    private fun Workout.names() = exercises.map { it.exercise.id }

    private fun Workout.completeAll(index: Int): Workout {
        var w = this
        exercises[index].sets.forEach { s -> w = WorkoutEditor.toggleSetCompleted(w, exercises[index].id, s.id, 1_000) }
        return w
    }

    @Test fun reorderAppliesNewOrderAtOnce() {
        val w = workout("bench_press", "squat", "barbell_curl")
        val ids = w.exercises.map { it.id }
        val out = WorkoutEditor.reorderExercises(w, listOf(ids[2], ids[0], ids[1]))
        assertEquals(listOf("barbell_curl", "bench_press", "squat"), out.names())
        // Las series no cambian al reordenar
        assertEquals(w.exercises.sumOf { it.sets.size }, out.exercises.sumOf { it.sets.size })
    }

    @Test fun reorderKeepsMissingIdsAtEndAndSameOrderIsNoop() {
        val w = workout("bench_press", "squat", "barbell_curl")
        val ids = w.exercises.map { it.id }
        assertEquals(listOf("squat", "bench_press", "barbell_curl"), WorkoutEditor.reorderExercises(w, listOf(ids[1])).names())
        assertSame(w, WorkoutEditor.reorderExercises(w, ids))
    }

    @Test fun reorderKeepsSupersetTogetherOrSplitsIt() {
        var w = workout("bench_press", "squat", "barbell_curl")
        w = WorkoutEditor.linkWithNext(w, w.exercises[0].id)
        val ids = w.exercises.map { it.id }
        // Moviendo el grupo entero sigue siendo superserie
        val together = WorkoutEditor.reorderExercises(w, listOf(ids[2], ids[0], ids[1]))
        assertEquals(together.exercises[1].supersetId, together.exercises[2].supersetId)
        assertTrue(together.exercises[1].supersetId != null)
        // Separado, deja de serlo
        val split = WorkoutEditor.reorderExercises(w, listOf(ids[0], ids[2], ids[1]))
        assertTrue(split.exercises.all { it.supersetId == null })
    }

    @Test fun doNowMovesBeforeCurrentExercise() {
        var w = workout("bench_press", "squat", "barbell_curl", "deadlift")
        w = w.completeAll(0)
        // El que toca es la sentadilla (ocupada): el curl pasa delante, lo hecho no se mueve
        val out = WorkoutEditor.doNow(w, w.exercises[2].id)
        assertEquals(listOf("bench_press", "barbell_curl", "squat", "deadlift"), out.names())
        // Ya es el que toca, o ya está hecho: nada que hacer
        assertNull(WorkoutEditor.doNowTarget(out, out.exercises[1].id))
        assertNull(WorkoutEditor.doNowTarget(out, out.exercises[0].id))
        assertSame(out, WorkoutEditor.doNow(out, out.exercises[0].id))
    }

    @Test fun doNowDoesNotSplitSupersets() {
        var w = workout("bench_press", "squat", "barbell_curl", "deadlift")
        // El que toca es una superserie (press + sentadilla): el peso muerto entra antes del grupo entero
        w = WorkoutEditor.linkWithNext(w, w.exercises[0].id)
        val out = WorkoutEditor.doNow(w, w.exercises[3].id)
        assertEquals(listOf("deadlift", "bench_press", "squat", "barbell_curl"), out.names())
        assertEquals(out.exercises[1].supersetId, out.exercises[2].supersetId)
        assertTrue(out.exercises[1].supersetId != null)
        // Y una superserie que se adelanta va entera
        var v = workout("bench_press", "squat", "barbell_curl", "deadlift")
        v = WorkoutEditor.linkWithNext(v, v.exercises[2].id)
        val moved = WorkoutEditor.doNow(v, v.exercises[3].id)
        assertEquals(listOf("barbell_curl", "deadlift", "bench_press", "squat"), moved.names())
        assertEquals(moved.exercises[0].supersetId, moved.exercises[1].supersetId)
    }
}
