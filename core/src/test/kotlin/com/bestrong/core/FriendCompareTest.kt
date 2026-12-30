package com.bestrong.core

import com.bestrong.core.io.ProfileLink
import com.bestrong.core.io.SharedExercise
import com.bestrong.core.io.SharedProfile
import com.bestrong.core.io.SharedSet
import com.bestrong.core.io.SharedTotals
import com.bestrong.core.io.SharedWorkout
import com.bestrong.core.social.CompareMetric
import com.bestrong.core.social.FriendCompare
import com.bestrong.core.social.Leader
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendCompareTest {
    // Miércoles: la semana va de lunes 28 a hoy
    private val today = LocalDate.of(2026, 12, 30)

    private fun benchDay(id: String, date: LocalDate, kg: Double = 100.0) = finishedWorkout(id, date, bench to listOf(done(kg, 5), done(kg, 5)))

    @Test
    fun comparesWeekAndFourWeeksFromTheWeeklySummary() {
        val friendHistory = listOf(
            benchDay("f1", today),
            benchDay("f2", today.minusDays(1)),
            benchDay("f3", today.minusDays(9)),
            benchDay("f4", today.minusDays(30)),
        )
        val friend = ProfileLink.build("lucia", "Lucía", friendHistory, epoch(today), UTC)
        val mine = listOf(benchDay("m1", today.minusDays(2), 110.0), benchDay("m2", today.minusDays(15), 90.0))

        val c = FriendCompare.compare(mine, friend, today, UTC)

        assertEquals(1, c.thisWeek.me.sessions)
        assertEquals(2, c.thisWeek.friend.sessions)
        assertEquals(Leader.FRIEND, c.thisWeek.leader(CompareMetric.SESSIONS))
        assertEquals(1100.0, c.thisWeek.me.volumeKg, 0.01)
        // Cuatro semanas: lunes 7 de diciembre a hoy (la de hace 30 días queda fuera)
        assertEquals(2, c.lastFourWeeks.me.sessions)
        assertEquals(3, c.lastFourWeeks.friend.sessions)
        assertFalse(c.lastFourWeeks.friendPartial)
        assertEquals(0, c.friendDataAgeDays)
        assertFalse(c.friendDataStale)
        val benchLift = c.lifts.single { it.exerciseId == "bench_press" }
        assertEquals(110 * (1 + 5 / 30.0), benchLift.mine!!, 0.1)
        assertEquals(100 * (1 + 5 / 30.0), benchLift.friend!!, 0.1)
    }

    @Test
    fun oldLinkIsStaleAndItsWeekDoesNotCountAsThisWeek() {
        // Enlace de hace 10 días: su semana era otra, esta no tiene nada suyo
        val linkDay = today.minusDays(10)
        val friend = ProfileLink.build("lucia", "Lucía", listOf(benchDay("f1", linkDay), benchDay("f2", linkDay.minusDays(1))), epoch(linkDay), UTC)

        val c = FriendCompare.compare(emptyList(), friend, today, UTC)

        assertEquals(10, c.friendDataAgeDays)
        assertTrue(c.friendDataStale)
        assertEquals(0, c.thisWeek.friend.sessions)
        assertEquals(2, c.lastFourWeeks.friend.sessions)
        assertEquals(Leader.TIE, c.thisWeek.leader(CompareMetric.VOLUME))
    }

    @Test
    fun legacyLinkFallsBackToRecentWorkoutsAndSaysItMayBeMore() {
        val recent = (0 until ProfileLink.RECENT).map { i ->
            SharedWorkout("W$i", today.minusDays(i.toLong()).toEpochDay(), 3600, listOf(SharedExercise("bench_press", listOf(SharedSet(100.0, 5)))))
        }
        val friend = SharedProfile(name = "Ana", totals = SharedTotals(workouts = 40), recent = recent)

        val c = FriendCompare.compare(emptyList(), friend, today, UTC)

        // Lunes a miércoles: tres de sus cinco últimos
        assertEquals(3, c.thisWeek.friend.sessions)
        assertEquals(1500.0, c.thisWeek.friend.volumeKg, 0.01)
        // Sus cinco caen en las cuatro semanas y tiene 40: puede haber más
        assertEquals(5, c.lastFourWeeks.friend.sessions)
        assertTrue(c.lastFourWeeks.friendPartial)
        assertNull(c.friendDataAgeDays)
        assertTrue(c.friendDataStale)
        assertEquals(Leader.FRIEND, c.thisWeek.leader(CompareMetric.SESSIONS))
    }

    @Test
    fun weeksSurviveTheLinkRoundTrip() {
        val friend = ProfileLink.build("lucia", "Lucía", listOf(benchDay("f1", today)), epoch(today), UTC)
        val decoded = ProfileLink.decode(ProfileLink.encode(friend))!!
        assertEquals(ProfileLink.WEEKS, decoded.weeks.size)
        assertEquals(1, decoded.weeks.first().sessions)
        assertEquals(LocalDate.of(2026, 12, 28).toEpochDay(), decoded.weeks.first().mondayEpochDay)
    }
}
