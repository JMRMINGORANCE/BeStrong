package com.bestrong.core

import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Equipment
import com.bestrong.core.training.Goal
import com.bestrong.core.training.HomeGear
import com.bestrong.core.training.HomeGearRules
import com.bestrong.core.training.ProgramGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Propuesta #9: el programa a medida con el material concreto que se tiene en casa. */
class Propuesta9Test {
    private fun ex(id: String) = ExerciseLibrary.byId(id)!!

    private fun program(gear: Set<HomeGear>, days: Int = 3) =
        ProgramGenerator.build(days, Goal.HYPERTROPHY, HomeGearRules.equipment(gear), 60, allowed = { HomeGearRules.allows(it, gear) })

    private fun ids(gear: Set<HomeGear>, days: Int = 3) = program(gear, days).routines.flatMap { r -> r.exercises.map { it.exercise.id } }.toSet()

    @Test fun benchNeedsABench() {
        assertFalse(HomeGearRules.allows(ex("db_bench_press"), setOf(HomeGear.DUMBBELLS)))
        assertTrue(HomeGearRules.allows(ex("db_bench_press"), setOf(HomeGear.DUMBBELLS, HomeGear.BENCH)))
    }

    @Test fun barbellSquatAndBenchNeedARack() {
        val noRack = setOf(HomeGear.BARBELL, HomeGear.BENCH)
        assertFalse(HomeGearRules.allows(ex("squat"), noRack))
        assertFalse(HomeGearRules.allows(ex("bench_press"), noRack))
        assertTrue(HomeGearRules.allows(ex("romanian_deadlift"), noRack))
        assertTrue(HomeGearRules.allows(ex("squat"), noRack + HomeGear.RACK))
        assertTrue(HomeGearRules.allows(ex("bench_press"), noRack + HomeGear.RACK))
        assertFalse(HomeGearRules.allows(ex("bench_press"), setOf(HomeGear.BARBELL, HomeGear.RACK)))
    }

    @Test fun ezBarOnlyAllowsItsExercises() {
        val ez = setOf(HomeGear.EZ_BAR)
        assertTrue(Equipment.BARBELL in HomeGearRules.equipment(ez))
        assertTrue(HomeGearRules.allows(ex("barbell_curl"), ez))
        assertTrue(HomeGearRules.allows(ex("skull_crusher"), ez))
        assertFalse(HomeGearRules.allows(ex("deadlift"), ez))
        assertFalse(HomeGearRules.allows(ex("barbell_row"), ez))
    }

    @Test fun barsDecidePullUpsAndDips() {
        assertFalse(HomeGearRules.allows(ex("pull_up"), emptySet()))
        assertFalse(HomeGearRules.allows(ex("dead_hang"), emptySet()))
        assertTrue(HomeGearRules.allows(ex("pull_up"), setOf(HomeGear.PULL_UP_BAR)))
        assertFalse(HomeGearRules.allows(ex("dips"), setOf(HomeGear.PULL_UP_BAR)))
        assertTrue(HomeGearRules.allows(ex("dips"), setOf(HomeGear.DIP_BARS)))
        assertFalse(HomeGearRules.allows(ex("band_pull_up"), setOf(HomeGear.BANDS)))
    }

    @Test fun programOnlyUsesTheGearYouHave() {
        val gear = setOf(HomeGear.DUMBBELLS, HomeGear.BENCH, HomeGear.PULL_UP_BAR)
        val used = ids(gear, days = 4)
        assertTrue("pull_up" in used || "chin_up" in used || "negative_pull_up" in used)
        assertTrue(used.none { ex(it).equipment == Equipment.BARBELL || ex(it).equipment == Equipment.MACHINE || ex(it).equipment == Equipment.CABLE })
        assertFalse("dips" in used)
        program(gear, days = 4).routines.forEach { assertTrue(it.exercises.size >= 3) }
    }

    @Test fun emptyGearIsBodyweightOnly() {
        val used = ids(emptySet())
        assertTrue(used.isNotEmpty())
        used.forEach { id ->
            val e = ex(id)
            assertTrue(id, e.equipment == Equipment.BODYWEIGHT || e.equipment == Equipment.OTHER)
            assertTrue(id, id !in HomeGearRules.NEEDS_BARS)
        }
    }

    @Test fun defaultGearComesFromTheGym() {
        assertEquals(setOf(HomeGear.DUMBBELLS, HomeGear.KETTLEBELL, HomeGear.BANDS), HomeGearRules.fromEquipment(com.bestrong.core.training.GymProfile.home().equipment))
    }
}
