package com.bestrong.core

import com.bestrong.core.library.ExerciseInfo
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Equipment
import com.bestrong.core.stats.MovementPattern
import com.bestrong.core.stats.MovementPatterns
import com.bestrong.core.training.BodyFocus
import com.bestrong.core.training.CareZone
import com.bestrong.core.training.Goal
import com.bestrong.core.training.HomeGear
import com.bestrong.core.training.HomeGearRules
import com.bestrong.core.training.RoutineGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Propuesta #21: los ejercicios de gimnasio que faltaban (multipower, máquinas, poleas y mancuernas). */
class Propuesta21Test {
    private val added = listOf(
        "db_decline_press", "db_incline_fly", "db_decline_fly", "machine_incline_press", "machine_decline_press",
        "smith_bench_press", "smith_incline_press", "smith_decline_press", "neutral_grip_pulldown", "machine_shoulder_press",
        "machine_lateral_raise", "reverse_pec_deck", "ez_bar_curl", "rope_pushdown", "cable_overhead_triceps_ext",
        "machine_hip_thrust", "lying_leg_raise",
    )

    /** Lo que se pidió, tal cual se escribiría en el buscador, y el ejercicio que tiene que salir. */
    private val requested = mapOf(
        "Press plano con mancuernas" to "db_bench_press",
        "Press inclinado con mancuernas" to "db_incline_press",
        "Press declinado con mancuernas" to "db_decline_press",
        "Aperturas en banco plano con mancuernas" to "db_fly",
        "Aperturas en banco inclinado con mancuernas" to "db_incline_fly",
        "Aperturas en banco declinado con mancuernas" to "db_decline_fly",
        "Press de hombros en máquina" to "machine_shoulder_press",
        "Extensión de tríceps con cuerda" to "rope_pushdown",
        "Sentadilla hack" to "hack_squat",
        "Prensa de piernas" to "leg_press",
        "Extensión de cuádriceps" to "leg_extension",
        "Curl femoral sentado" to "seated_leg_curl",
        "Jalón al pecho" to "lat_pulldown",
        "Remo sentado en polea" to "seated_cable_row",
        "Curl de bíceps con barra Z" to "ez_bar_curl",
        "Gemelos de pie en máquina" to "standing_calf_raise",
        "Crunch abdominal en polea" to "cable_crunch",
        "Press militar sentado con mancuernas" to "db_shoulder_press",
        "Elevaciones laterales en máquina" to "machine_lateral_raise",
        "Press plano en multipower" to "smith_bench_press",
        "Press inclinado en multipower" to "smith_incline_press",
        "Press declinado en multipower" to "smith_decline_press",
        "Press plano en máquina" to "machine_chest_press",
        "Press inclinado en máquina" to "machine_incline_press",
        "Press declinado en máquina" to "machine_decline_press",
        "Aperturas Pec Deck" to "pec_deck",
        "Extensión de tríceps sobre la cabeza en polea" to "cable_overhead_triceps_ext",
        "Peso muerto rumano con barra" to "romanian_deadlift",
        "Hip thrust en máquina" to "machine_hip_thrust",
        "Curl femoral tumbado" to "leg_curl",
        "Sentadilla búlgara con mancuernas" to "bulgarian_split_squat",
        "Remo con apoyo de pecho" to "chest_supported_row",
        "Jalón con agarre neutro" to "neutral_grip_pulldown",
        "Aperturas inversas Pec Deck" to "reverse_pec_deck",
        "Curl de bíceps inclinado con mancuernas" to "incline_db_curl",
        "Gemelos sentado" to "seated_calf_raise",
        "Elevaciones de piernas" to "hanging_leg_raise",
    )

    @Test fun everyRequestedNameIsFound() {
        requested.forEach { (query, id) ->
            assertTrue(query, id in ExerciseLibrary.search(ExerciseLibrary.all, query).map { it.id })
        }
    }

    @Test fun newExercisesHaveTechniqueAndEnglishName() {
        added.forEach { id ->
            val ex = ExerciseLibrary.byId(id)!!
            assertNotNull(id, ExerciseInfo.instructions(id, "es"))
            assertNotNull(id, ExerciseInfo.instructions(id, "en"))
            assertNotEquals(id, ex.name, ExerciseLibrary.displayName(ex, "en"))
        }
        assertEquals(MovementPattern.PUSH_VERTICAL, MovementPatterns.of(ExerciseLibrary.byId("machine_shoulder_press")!!))
        assertEquals(MovementPattern.PULL_VERTICAL, MovementPatterns.of(ExerciseLibrary.byId("neutral_grip_pulldown")!!))
    }

    @Test fun importKeepsSmithAndMachineApartFromTheBar() {
        assertEquals("smith_bench_press", ExerciseLibrary.englishAliases["Bench Press (Smith Machine)"])
        assertEquals("rope_pushdown", ExerciseLibrary.englishAliases["Triceps Rope Pushdown"])
        assertEquals("bench_press", ExerciseLibrary.englishAliases["Bench Press (Barbell)"])
    }

    @Test fun careZonesAndHomeGearAreRespected() {
        assertFalse(BodyFocus.isSafe(ExerciseLibrary.byId("db_incline_fly")!!, setOf(CareZone.SHOULDER)))
        assertFalse(BodyFocus.isSafe(ExerciseLibrary.byId("cable_overhead_triceps_ext")!!, setOf(CareZone.ELBOW)))
        assertFalse(BodyFocus.isSafe(ExerciseLibrary.byId("lying_leg_raise")!!, setOf(CareZone.LOWER_BACK)))
        val ez = ExerciseLibrary.byId("ez_bar_curl")!!
        assertTrue(HomeGearRules.allows(ez, setOf(HomeGear.EZ_BAR)))
        assertFalse(HomeGearRules.allows(ez, setOf(HomeGear.BARBELL)))
        assertTrue(HomeGearRules.allows(ExerciseLibrary.byId("barbell_curl")!!, setOf(HomeGear.BARBELL)))
        assertFalse(HomeGearRules.allows(ExerciseLibrary.byId("db_decline_press")!!, setOf(HomeGear.DUMBBELLS)))
    }

    @Test fun machinesOnlyRoutineTrainsShouldersAndGlutes() {
        val ids = RoutineGenerator.generate(3, setOf(Equipment.MACHINE), Goal.GENERAL, 60)
            .flatMap { r -> r.exercises.map { it.exercise.id } }
        assertTrue("machine_shoulder_press" in ids)
        assertTrue("machine_hip_thrust" in ids)
    }
}
