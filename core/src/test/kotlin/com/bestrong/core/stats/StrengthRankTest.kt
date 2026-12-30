package com.bestrong.core.stats

import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StrengthRankTest {
    private val eps = 1e-6

    @Test fun belowFirstThresholdIsIron() {
        // Sentadilla 40 kg a 80 kg = 0,5× (Bronce empieza en 0,75×)
        val r = StrengthRank.liftRank("squat", 40.0, 80.0, Sex.MALE)!!
        assertEquals(Rank.HIERRO, r.rank)
        assertEquals(0.5 / 0.75, r.progress, eps)
        assertEquals(20.0, r.kgToNext!!, eps)
    }

    @Test fun exactThresholdReachesTheRank() {
        // Press banca 80 kg a 80 kg = 1,0× → Oro; Platino a 1,5× (120 kg)
        val r = StrengthRank.liftRank("bench_press", 80.0, 80.0, Sex.MALE)!!
        assertEquals(Rank.ORO, r.rank)
        assertEquals(0.0, r.progress, eps)
        assertEquals(40.0, r.kgToNext!!, eps)
    }

    @Test fun eliteHasNoNextRank() {
        val r = StrengthRank.liftRank("deadlift", 300.0, 80.0, Sex.MALE)!!
        assertEquals(Rank.ELITE, r.rank)
        assertNull(r.kgToNext)
        assertEquals(6.0, r.score, eps)
    }

    @Test fun womenAndUnknownSexScaleThresholds() {
        assertEquals(listOf(0.3, 0.45, 0.6, 0.9, 1.05, 1.2), StrengthRank.thresholds("bench_press", Sex.FEMALE)!!.map { Math.round(it * 100) / 100.0 })
        assertEquals(0.75 * 0.85, StrengthRank.thresholds("squat", null)!!.first(), eps)
        // 1,0× en sentadilla: Plata en hombres, Oro en mujeres (1,05× ya sería Oro: 1,5 × 0,7)
        assertEquals(Rank.PLATA, StrengthRank.liftRank("squat", 60.0, 60.0, Sex.MALE)!!.rank)
        assertEquals(Rank.PLATA, StrengthRank.liftRank("squat", 60.0, 60.0, Sex.FEMALE)!!.rank)
        assertEquals(Rank.ORO, StrengthRank.liftRank("squat", 66.0, 60.0, Sex.FEMALE)!!.rank)
    }

    @Test fun overallIsFlooredMeanOfScores() {
        // Sentadilla 1,5× (Oro, 3,0) y banca 0,875× (Plata a medias, 2,5): media 2,75 → Plata, 75 %
        val s = StrengthRank.summary(mapOf("squat" to 120.0, "bench_press" to 70.0, "bicep_curl" to 50.0), 80.0, Sex.MALE)!!
        assertEquals(Rank.PLATA, s.overall)
        assertEquals(0.75, s.progress, eps)
        assertEquals(listOf("squat", "bench_press"), s.lifts.map { it.liftId })
        assertEquals("bench_press", s.closest!!.liftId)
    }

    @Test fun noBodyWeightOrNoLiftsGivesNull() {
        assertNull(StrengthRank.summary(mapOf("squat" to 100.0), null, Sex.MALE))
        assertNull(StrengthRank.summary(mapOf("bicep_curl" to 40.0), 80.0, Sex.MALE))
        assertNull(StrengthRank.summary(emptyMap(), 80.0, Sex.MALE))
    }

    @Test fun summaryFromHistoryUsesEstimatedOneRepMax() {
        val squat = ExerciseLibrary.byId("squat")!!
        val w = Workout(
            name = "a",
            startedAtEpochMs = 1000,
            finishedAtEpochMs = 2000,
            exercises = listOf(WorkoutExercise(exercise = squat, sets = listOf(WorkoutSet(weightKg = 160.0, reps = 1, completed = true)))),
        )
        val s = StrengthRank.summary(listOf(w), 80.0, Sex.MALE)!!
        assertEquals(Rank.PLATINO, s.overall)
    }

    @Test fun idsAreStable() {
        assertEquals(listOf("HIERRO", "BRONCE", "PLATA", "ORO", "PLATINO", "DIAMANTE", "ELITE"), Rank.entries.map { it.name })
        assertEquals(Rank.ORO, Rank.fromId("oro"))
        assertNull(Rank.fromId("x"))
    }
}
