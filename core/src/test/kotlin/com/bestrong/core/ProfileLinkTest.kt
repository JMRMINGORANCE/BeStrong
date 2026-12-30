package com.bestrong.core

import com.bestrong.core.io.ProfileLink
import com.bestrong.core.io.RoutineLink
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.Routine
import com.bestrong.core.model.TrackingType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileLinkTest {
    private val day = LocalDate.of(2026, 12, 1)
    private val now = epoch(day.plusDays(30))

    private fun history(n: Int, exercises: Int = 3, sets: Int = 4) = (0 until n).map { i ->
        // Pesos y reps variados (como de verdad): se comprimen peor que series idénticas
        val rnd = java.util.Random(i.toLong())
        val list = (0 until exercises).map { e ->
            val ex = if (e % 2 == 0) bench else Exercise(id = "custom_$e", name = "Ejercicio propio $e", primaryMuscle = MuscleGroup.BACK, isCustom = true)
            ex to List(sets) { done(20.0 + rnd.nextInt(400) / 2.0, 1 + rnd.nextInt(15)) }
        }
        finishedWorkout("w$i", day.plusDays(i.toLong()), *list.toTypedArray())
    }

    @Test
    fun buildsRoundTripsAndKeepsTheLastFive() {
        val profile = ProfileLink.build("me", "Ana", history(8), now, UTC)
        assertEquals(5, profile.recent.size)
        assertEquals(day.plusDays(7), profile.recent.first().date)
        assertEquals(8, profile.totals.workouts)
        assertEquals(setOf("bench_press"), profile.records.keys)
        assertNull(profile.rankId)
        assertEquals(day, profile.memberSince)
        val link = ProfileLink.encode(profile)
        assertTrue(link.startsWith("bestrong://profile?d="))
        assertTrue(ProfileLink.isProfileLink(link))
        assertFalse(ProfileLink.isProfileLink(RoutineLink.encode(Routine(name = "Push"))))
        val back = ProfileLink.decode(link)
        assertEquals(profile, back)
    }

    @Test
    fun bigHistoryIsTrimmedToFitAQr() {
        // Entrenos enormes: se quitan los más viejos y luego ejercicios y series hasta que quepa
        val profile = ProfileLink.build("me", "Ana", history(5, exercises = 15, sets = 10), now, UTC)
        val link = ProfileLink.encode(profile)
        assertTrue(link.length <= ProfileLink.MAX_LINK_CHARS)
        val back = assertNotNullAndGet(ProfileLink.decode(link))
        assertTrue(back.recent.size in 1 until profile.recent.size)
        // Lo más reciente se conserva
        assertEquals(profile.recent.first().date, back.recent.first().date)
    }

    @Test
    fun customExercisesTravelWithTheirNameAndCopyAsRoutine() {
        val custom = Exercise(id = "custom_x", name = "Press Landmine", primaryMuscle = MuscleGroup.SHOULDERS, tracking = TrackingType.WEIGHT_REPS, isCustom = true)
        val w = finishedWorkout("c", day, custom to listOf(done(30.0, 10), done(32.5, 8)), bench to listOf(done(80.0, 5)))
        val back = assertNotNullAndGet(ProfileLink.decode(ProfileLink.encode(ProfileLink.build("me", "Ana", listOf(w), now, UTC))))
        val shared = back.recent.single()
        assertEquals("Press Landmine", shared.exercises.first().exercise().name)
        assertNull(shared.exercises.last().name)
        val routine = shared.toRoutine()
        assertEquals(listOf("custom_x", "bench_press"), routine.exercises.map { it.exercise.id })
        assertEquals(listOf(10, 8), routine.exercises.first().sets.map { it.reps })
        assertEquals(32.5, routine.exercises.first().sets.last().weightKg, 0.0)
    }

    @Test
    fun badLinksAreNull() {
        assertNull(ProfileLink.decode("bestrong://profile?d=%%%"))
        assertNull(ProfileLink.decode("bestrong://profile?d="))
        assertNull(ProfileLink.decode("bestrong://profile?d=" + "A".repeat(20_000)))
        // Un enlace de rutina no es un perfil
        assertNull(ProfileLink.decode(RoutineLink.encode(Routine(name = "Push"))))
        // Cortado a la mitad
        val link = ProfileLink.encode(ProfileLink.build("me", "Ana", history(3), now, UTC))
        assertNull(ProfileLink.decode(link.dropLast(link.length / 2)))
        // Versión que esta no entiende
        val future = ProfileLink.encode(ProfileLink.build("me", "Ana", history(1), now, UTC).copy(version = 99))
        assertNull(ProfileLink.decode(future))
    }

    private fun <T> assertNotNullAndGet(v: T?): T {
        assertNotNull(v)
        return v!!
    }
}
