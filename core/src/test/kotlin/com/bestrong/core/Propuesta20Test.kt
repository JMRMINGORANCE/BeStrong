package com.bestrong.core

import com.bestrong.core.library.ExerciseInfo
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.stats.MovementPatterns
import com.bestrong.core.training.BodyFocus
import com.bestrong.core.training.CareZone
import com.bestrong.core.training.HomeGear
import com.bestrong.core.training.HomeGearRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Propuesta #20: curl predicador en máquina y en polea, separados del de barra. */
class Propuesta20Test {
    private val barbell = ExerciseLibrary.byId("preacher_curl")!!
    private val machine = ExerciseLibrary.byId("machine_preacher_curl")!!
    private val cable = ExerciseLibrary.byId("cable_preacher_curl")!!

    @Test fun bothAreBicepsExercisesOfTheCurlFamily() {
        assertEquals(Equipment.MACHINE, machine.equipment)
        assertEquals(Equipment.CABLE, cable.equipment)
        listOf(machine, cable).forEach {
            assertEquals(MuscleGroup.BICEPS, it.primaryMuscle)
            assertEquals(MovementPatterns.of(barbell), MovementPatterns.of(it))
            assertTrue(barbell.id in ExerciseLibrary.familyOf(it.id))
            assertNotNull(ExerciseInfo.instructions(it.id, "es"))
            assertNotNull(ExerciseInfo.instructions(it.id, "en"))
        }
        assertEquals("Machine Preacher Curl", ExerciseLibrary.displayName(machine, "en"))
        assertEquals("Cable Preacher Curl", ExerciseLibrary.displayName(cable, "en"))
    }

    @Test fun bothAreFoundBySearchAndImport() {
        val found = ExerciseLibrary.search(ExerciseLibrary.all, "curl predicador").map { it.id }
        assertTrue(found.containsAll(listOf(barbell.id, machine.id, cable.id)))
        assertTrue(machine.id in ExerciseLibrary.search(ExerciseLibrary.all, "banco scott en maquina").map { it.id })
        assertEquals(machine.id, ExerciseLibrary.englishAliases["Preacher Curl (Machine)"])
        assertEquals(cable.id, ExerciseLibrary.englishAliases["Preacher Curl (Cable)"])
    }

    @Test fun elbowCareAndHomeBenchAreRespected() {
        listOf(machine, cable).forEach {
            assertFalse(BodyFocus.isSafe(it, setOf(CareZone.ELBOW)))
            assertTrue(BodyFocus.isSafe(it, setOf(CareZone.WRIST)))
        }
        assertFalse(HomeGearRules.allows(cable, setOf(HomeGear.CABLE)))
        assertTrue(HomeGearRules.allows(cable, setOf(HomeGear.CABLE, HomeGear.BENCH)))
    }
}
