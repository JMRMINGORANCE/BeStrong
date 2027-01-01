package com.bestrong.core

import com.bestrong.core.library.ExerciseInfo
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.stats.MovementPatterns
import com.bestrong.core.training.BodyFocus
import com.bestrong.core.training.CareZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Propuesta #23: curl Bayesian en polea. */
class Propuesta23Test {
    private val id = "bayesian_curl"
    private val exercise = ExerciseLibrary.byId(id)!!

    @Test fun isFoundByItsNames() {
        listOf("Curl Bayesian", "curl bayesiano", "bayesian curl", "curl de bíceps de espaldas a la polea").forEach { query ->
            assertTrue(query, id in ExerciseLibrary.search(ExerciseLibrary.all, query).map { it.id })
        }
        assertEquals(id, ExerciseLibrary.englishAliases["Behind the Back Curl (Cable)"])
    }

    @Test fun isAOneArmCableCurl() {
        val cableCurl = ExerciseLibrary.byId("cable_curl")!!
        assertEquals(Equipment.CABLE, exercise.equipment)
        assertEquals(MuscleGroup.BICEPS, exercise.primaryMuscle)
        assertTrue(exercise.unilateral)
        assertTrue(cableCurl.id in ExerciseLibrary.familyOf(id))
        assertEquals(MovementPatterns.of(cableCurl), MovementPatterns.of(exercise))
    }

    @Test fun isAvoidedOnlyWithShoulderCare() {
        assertFalse(BodyFocus.isSafe(exercise, setOf(CareZone.SHOULDER)))
        assertTrue(BodyFocus.isSafe(exercise, setOf(CareZone.ELBOW, CareZone.WRIST)))
    }

    @Test fun hasTechniqueInBothLanguages() {
        assertNotNull(ExerciseInfo.instructions(id, "es"))
        assertNotNull(ExerciseInfo.instructions(id, "en"))
        assertEquals("Bayesian Cable Curl", ExerciseLibrary.displayName(exercise, "en"))
    }
}
