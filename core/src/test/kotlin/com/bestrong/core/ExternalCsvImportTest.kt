package com.bestrong.core

import com.bestrong.core.io.CsvFormat
import com.bestrong.core.io.ImportResult
import com.bestrong.core.io.WorkoutCsv
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.SetType
import com.bestrong.core.model.TrackingType
import com.bestrong.core.util.WeightUnit
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Importar los CSV que exportan Strong y Hevy (archivos de ejemplo en test/resources/import). */
class ExternalCsvImportTest {
    private val utc = ZoneOffset.UTC

    private fun import(file: String, unit: WeightUnit = WeightUnit.KG): ImportResult {
        val text = javaClass.getResource("/import/$file")!!.readText()
        return WorkoutCsv.import(text, ExerciseLibrary.all, utc, strongUnit = unit)
    }

    @Test fun strongWithSemicolonsAndRestTimers() {
        val r = import("strong_semicolon_kg.csv")
        assertEquals(CsvFormat.STRONG, r.format)
        assertEquals(0, r.skippedRows)
        assertEquals(listOf("Empuje", "Pierna"), r.workouts.map { it.name })
        val legs = r.workouts.first { it.name == "Pierna" }
        assertTrue(legs.isFinished)
        assertEquals(3900_000L, legs.finishedAtEpochMs!! - legs.startedAtEpochMs)
        assertEquals("Buen día", legs.notes)
        val squat = legs.exercises.first()
        assertEquals("squat", squat.exercise.id)
        // El temporizador de descanso no es una serie; coma decimal y RPE
        assertEquals(listOf(60.0, 100.0, 102.5), squat.sets.map { it.weightKg })
        assertEquals(SetType.WARMUP, squat.sets[0].type)
        assertEquals(8.5, squat.sets[2].rpe!!, 0.0)
        assertEquals("romanian_deadlift", legs.exercises[1].exercise.id)
        assertEquals("Lento", legs.exercises[1].notes)
        assertEquals("plank", legs.exercises[2].exercise.id)
        assertEquals(60, legs.exercises[2].sets.single().durationSec)
        // Los que no están en la biblioteca se crean con el tipo de registro que encaja con sus series
        val created = r.newExercises.associateBy { it.name }
        assertEquals(setOf("Sled Push", "Hanging Knee Raise"), created.keys)
        assertEquals(TrackingType.CARDIO, created.getValue("Sled Push").tracking)
        assertEquals(TrackingType.REPS_ONLY, created.getValue("Hanging Knee Raise").tracking)
        assertEquals(TrackingType.REPS_ONLY, r.workouts.first { it.name == "Empuje" }.exercises[1].exercise.tracking)
    }

    @Test fun legacyStrongInPounds() {
        val r = import("strong_legacy_lbs.csv", WeightUnit.LB)
        val w = r.workouts.single()
        assertEquals(65L * 60_000, w.finishedAtEpochMs!! - w.startedAtEpochMs)
        assertEquals("deadlift", w.exercises[0].exercise.id)
        assertEquals(102.06, w.exercises[0].sets[0].weightKg, 0.01)
        assertEquals(9.0, w.exercises[0].sets[1].rpe!!, 0.0)
        // Con mancuernas no es el press militar con barra
        assertTrue(w.exercises[1].exercise.isCustom)
        assertEquals(com.bestrong.core.model.Equipment.DUMBBELL, w.exercises[1].exercise.equipment)
        assertEquals("running", w.exercises[2].exercise.id)
        assertEquals(2 * 1609.344, w.exercises[2].sets.single().distanceM, 0.01)
    }

    @Test fun hevyInEnglish() {
        val r = import("hevy_en.csv")
        assertEquals(CsvFormat.HEVY, r.format)
        assertEquals(3, r.workouts.size)
        val push = r.workouts.first { it.name == "Push" }
        assertEquals(listOf("bench_press", "db_shoulder_press"), push.exercises.take(2).map { it.exercise.id })
        assertEquals("Notas", push.notes)
        assertEquals(65L * 60_000, push.finishedAtEpochMs!! - push.startedAtEpochMs)
        val bike = r.newExercises.first { it.name == "Air Bike" }
        assertEquals(TrackingType.CARDIO, bike.tracking)
        assertEquals(MuscleGroup.CARDIO, bike.primaryMuscle)
        assertEquals(5200.0, r.workouts.first { it.name == "Cardio" }.exercises.single().sets.single().distanceM, 0.0)
        assertEquals(TrackingType.WEIGHT_REPS, r.newExercises.first { it.name == "Zercher Squat" }.tracking)
    }

    @Test fun hevyInSpanishMatchesTheLibrary() {
        val r = import("hevy_es.csv")
        val ids = r.workouts.single().exercises.map { it.exercise.id }
        assertEquals(listOf("squat", "lat_pulldown", "bench_press"), ids.take(3))
        // La sentadilla con mancuerna no cuenta como la de barra
        assertEquals(listOf("Sentadilla (Mancuerna)"), r.newExercises.map { it.name })
    }

    @Test fun reimportingKeepsTheSameKeysForDuplicateDetection() {
        // El historial descarta los repetidos por hora de inicio y nombre: importar dos veces da las mismas claves
        val a = import("hevy_en.csv").workouts.map { it.startedAtEpochMs to it.name }
        val b = import("hevy_en.csv").workouts.map { it.startedAtEpochMs to it.name }
        assertEquals(a, b)
    }
}
