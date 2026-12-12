package com.bestrong.core

import com.bestrong.core.io.RoutineText
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.TrackingType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Propuesta13Test {
    private val all = ExerciseLibrary.all

    @Test fun parsesLinesWithSetsRepsAndWeight() {
        val text = """
            Día 1 - Empuje
            1. Press banca 4x8 60kg
            - Dominadas: 3 x 8-10
            • Sentadilla 5x5 @ 100
            Plancha 3x30s
            Curl martillo 3 series de 12 14
        """.trimIndent()
        val out = RoutineText.parse(text, all, "Rutina")
        assertEquals(1, out.size)
        val r = out.single()
        assertEquals("Día 1 - Empuje", r.name)
        assertEquals(5, r.lines.size)
        val bench = r.lines[0].exercise
        assertEquals("bench_press", bench.exercise.id)
        assertEquals(4, bench.sets.size)
        assertEquals(8, bench.sets[0].reps)
        assertEquals(60.0, bench.sets[0].weightKg, 0.0)
        assertEquals("pull_up", r.lines[1].exercise.exercise.id)
        assertEquals(8, r.lines[1].exercise.sets[0].reps)
        assertEquals("squat", r.lines[2].exercise.exercise.id)
        assertEquals(100.0, r.lines[2].exercise.sets[0].weightKg, 0.0)
        val plank = r.lines[3].exercise
        assertEquals("plank", plank.exercise.id)
        assertEquals(30, plank.sets[0].durationSec)
        assertEquals(3, r.lines[4].exercise.sets.size)
        assertEquals(12, r.lines[4].exercise.sets[0].reps)
        assertEquals(14.0, r.lines[4].exercise.sets[0].weightKg, 0.0)
        assertTrue(r.lines.none { it.created })
    }

    @Test fun headersSplitRoutinesAndUnknownBecomeCustom() {
        val text = "Lunes:\nPress banca 3x10\nMartes:\nZancada búlgara rara del abuelo 3x12 20 lb\n"
        val out = RoutineText.parse(text, all, "Rutina")
        assertEquals(listOf("Lunes", "Martes"), out.map { it.name })
        val custom = out[1].lines.single()
        assertTrue(custom.created)
        assertTrue(custom.exercise.exercise.isCustom)
        assertEquals(TrackingType.WEIGHT_REPS, custom.exercise.exercise.tracking)
        assertEquals(9.07, custom.exercise.sets[0].weightKg, 0.01)
    }

    @Test fun nothingUsefulGivesEmpty() {
        assertTrue(RoutineText.parse("hola\nqué tal", all, "Rutina").isEmpty())
        assertFalse(RoutineText.parse("Sentadilla", all, "Rutina").isEmpty())
    }
}

class Propuesta13RestTest {
    @Test fun restFollowsEffort() {
        val p = com.bestrong.core.training.RestPolicy
        assertEquals(60, p.rpeDelta(180, 10.0))
        assertEquals(30, p.rpeDelta(180, 9.0))
        assertEquals(0, p.rpeDelta(180, 8.0))
        assertEquals(-15, p.rpeDelta(120, 6.5))
        assertEquals(30, p.rpeDelta(90, 9.5))
        assertEquals(0, p.rpeDelta(60, 6.0))
        // Topes: 280 s de básico + 60 no pasa de 300
        assertEquals(20, p.rpeDelta(280, 10.0))
        assertEquals(0, p.rpeDelta(400, 10.0))
    }
}
