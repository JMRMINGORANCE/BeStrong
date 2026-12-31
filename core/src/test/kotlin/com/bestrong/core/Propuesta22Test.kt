package com.bestrong.core

import com.bestrong.core.library.ExerciseInfo
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.stats.MovementPattern
import com.bestrong.core.stats.MovementPatterns
import com.bestrong.core.training.BodyFocus
import com.bestrong.core.training.CareZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Propuesta #22: press con agarre cerrado en multipower. */
class Propuesta22Test {
    private val id = "smith_close_grip_bench"
    private val exercise = ExerciseLibrary.byId(id)!!

    @Test fun isFoundByTheRequestedName() {
        listOf("Press con agarre cerrado en multipower", "press banca agarre cerrado en multipower", "smith").forEach { query ->
            assertTrue(query, id in ExerciseLibrary.search(ExerciseLibrary.all, query).map { it.id })
        }
    }

    @Test fun matchesTheBarbellVersionButStaysSeparate() {
        val barbell = ExerciseLibrary.byId("close_grip_bench")!!
        assertEquals(Equipment.SMITH, exercise.equipment)
        assertEquals(MuscleGroup.TRICEPS, exercise.primaryMuscle)
        assertEquals(barbell.secondaryMuscles, exercise.secondaryMuscles)
        assertTrue(barbell.id in ExerciseLibrary.familyOf(id))
        assertEquals(MovementPattern.PUSH_HORIZONTAL, MovementPatterns.of(exercise))
        assertFalse(BodyFocus.isSafe(exercise, setOf(CareZone.ELBOW)))
        assertEquals(id, ExerciseLibrary.englishAliases["Bench Press - Close Grip (Smith Machine)"])
        assertEquals("close_grip_bench", ExerciseLibrary.englishAliases["Bench Press - Close Grip (Barbell)"])
    }

    @Test fun hasTechniqueInBothLanguages() {
        assertNotNull(ExerciseInfo.instructions(id, "es"))
        assertNotNull(ExerciseInfo.instructions(id, "en"))
        assertEquals("Smith Machine Close-Grip Bench Press", ExerciseLibrary.displayName(exercise, "en"))
    }
}
