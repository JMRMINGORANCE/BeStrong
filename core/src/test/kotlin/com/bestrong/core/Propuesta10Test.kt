package com.bestrong.core

import com.bestrong.core.model.Equipment
import com.bestrong.core.training.Comeback
import com.bestrong.core.training.Goal
import com.bestrong.core.training.Level
import com.bestrong.core.training.ProgramGenerator
import com.bestrong.core.training.RoutineGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Propuesta #10: programa de vuelta al entreno tras un parón o una lesión. */
class Propuesta10Test {
    private val gym = Equipment.entries.toSet()

    @Test fun strengthBecomesModerate() {
        val routines = RoutineGenerator.generate(3, gym, Goal.STRENGTH, 60, comeback = true)
        routines.flatMap { it.exercises }.filter { it.sets.first().durationSec == 0 }.forEach { re ->
            assertTrue(re.exercise.id, re.sets.size in Comeback.MIN_SETS..Comeback.MAX_SETS)
            assertTrue(re.exercise.id, re.sets.first().reps >= Comeback.MIN_MAIN_REPS)
            assertTrue(re.exercise.id, re.restSeconds in Comeback.MIN_REST..Comeback.MAX_REST)
        }
    }

    @Test fun advancedStillCapsSets() {
        val routines = RoutineGenerator.generate(4, gym, Goal.HYPERTROPHY, 90, level = Level.ADVANCED, comeback = true)
        assertTrue(routines.flatMap { it.exercises }.all { it.sets.size <= Comeback.MAX_SETS })
    }

    @Test fun noDemandingExercisesSupersetsOrFinishers() {
        listOf(Goal.FAT_LOSS, Goal.ENDURANCE, Goal.STRENGTH).forEach { goal ->
            listOf(gym, setOf(Equipment.BODYWEIGHT), setOf(Equipment.DUMBBELL, Equipment.BODYWEIGHT)).forEach { eq ->
                val routines = RoutineGenerator.generate(3, eq, goal, 45, comeback = true)
                val exercises = routines.flatMap { it.exercises }
                assertTrue(exercises.none { it.exercise.id in Comeback.EXCLUDED })
                assertTrue(exercises.all { it.supersetId == null })
                routines.forEach { assertTrue(it.name, it.exercises.size >= 3) }
            }
        }
    }

    @Test fun cardioIsShortAndLowImpact() {
        assertEquals(Comeback.MAX_CARDIO, RoutineGenerator.cardioMinutes(Goal.ENDURANCE, 120, comeback = true))
        assertEquals(25, RoutineGenerator.cardioMinutes(Goal.ENDURANCE, 120))
        val routines = RoutineGenerator.generate(3, setOf(Equipment.BODYWEIGHT), Goal.FAT_LOSS, 60, comeback = true)
        assertTrue(routines.flatMap { it.exercises }.none { it.exercise.id == "running" || it.exercise.id == "jump_rope" })
    }

    @Test fun descriptionExplainsHowToFollowIt() {
        val program = ProgramGenerator.build(3, Goal.HYPERTROPHY, gym, 60, comeback = true)
        assertTrue(program.description.contains("${Comeback.WEEKS} semanas"))
        val normal = ProgramGenerator.build(3, Goal.HYPERTROPHY, gym, 60)
        assertTrue(!normal.description.contains("Vuelta al entreno"))
    }
}
