package com.bestrong.core

import com.bestrong.core.library.Alternatives
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.library.SwapReason
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.training.BodyFocus
import com.bestrong.core.training.CareZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Propuesta14Test {
    private fun ex(id: String) = ExerciseLibrary.byId(id)!!
    private val gym = Equipment.entries.toSet()

    @Test fun noEquipmentDropsThatEquipment() {
        val bench = ex("bench_press")
        val alts = Alternatives.forReason(bench, ExerciseLibrary.all, SwapReason.NO_EQUIPMENT, gym)
        assertTrue(alts.isNotEmpty())
        assertTrue(alts.none { it.equipment == Equipment.BARBELL })
        // Lo que hay en el gimnasio va primero
        val home = Alternatives.forReason(bench, ExerciseLibrary.all, SwapReason.NO_EQUIPMENT, setOf(Equipment.DUMBBELL))
        assertTrue(home.first().equipment == Equipment.DUMBBELL || home.first().equipment == Equipment.BODYWEIGHT)
    }

    @Test fun discomfortAvoidsLoadedZone() {
        val squat = ex("squat")
        val alts = Alternatives.forReason(squat, ExerciseLibrary.all, SwapReason.DISCOMFORT, gym, CareZone.KNEE)
        assertTrue(alts.isNotEmpty())
        assertTrue(alts.none { it.id in BodyFocus.excludedIds(CareZone.KNEE) })
    }

    @Test fun newMovementKeepsSetsWithMinimumReps() {
        val squat = ex("squat")
        val target = Alternatives.forExercise(squat, ExerciseLibrary.all).first { it.id !in ExerciseLibrary.familyOf(squat.id) && it.equipment == Equipment.MACHINE }
        val sets = listOf(WorkoutSet(weightKg = 140.0, reps = 3), WorkoutSet(weightKg = 140.0, reps = 3))
        val out = Alternatives.convertSets(squat, target, sets, emptyList(), 2.5)
        assertEquals(2, out.size)
        assertTrue(out.all { it.weightKg == 0.0 && it.reps >= Alternatives.minRepsFor(target) })
        assertTrue(Alternatives.minRepsFor(target) >= 6)
    }

    @Test fun previewUsesHistory() {
        val bench = ex("bench_press")
        val p = Alternatives.preview(bench, ex("db_bench_press"), listOf(WorkoutSet(weightKg = 100.0, reps = 8)), listOf(WorkoutSet(weightKg = 30.0, reps = 10)), 2.0)
        assertEquals(30.0, p!!.weightKg, 0.0)
        assertEquals(10, p.reps)
    }
}
