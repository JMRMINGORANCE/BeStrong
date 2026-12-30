package com.bestrong.core.social

import com.bestrong.core.io.SharedProfile
import com.bestrong.core.model.Workout
import com.bestrong.core.stats.Strength
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Lo que se compara en un reto semanal. */
enum class CompareMetric { SESSIONS, VOLUME }

/** Quién va por delante. */
enum class Leader { ME, FRIEND, TIE }

/** Entrenos terminados y volumen (kg) de un periodo. */
data class PeriodTotals(val sessions: Int = 0, val volumeKg: Double = 0.0)

/**
 * Tú y tu amigo en un mismo periodo. [friendPartial]: su enlace no traía el resumen por semanas y sus últimos entrenos no
 * cubren todo el periodo, así que lo suyo puede ser más (se muestra como «≥»).
 */
data class SideBySide(val me: PeriodTotals, val friend: PeriodTotals, val friendPartial: Boolean = false) {
    fun leader(metric: CompareMetric): Leader {
        val (a, b) = when (metric) {
            CompareMetric.SESSIONS -> me.sessions.toDouble() to friend.sessions.toDouble()
            CompareMetric.VOLUME -> me.volumeKg to friend.volumeKg
        }
        return when {
            kotlin.math.abs(a - b) < FriendCompare.TIE_EPSILON -> Leader.TIE
            a > b -> Leader.ME
            else -> Leader.FRIEND
        }
    }
}

/** Mejor 1RM estimado (kg) de un básico: el tuyo y el de tu amigo (null = no lo ha hecho). */
data class LiftCompare(val exerciseId: String, val mine: Double?, val friend: Double?)

/**
 * Comparación con un amigo: esta semana, las últimas cuatro (esta incluida) y los básicos. [friendDataAgeDays] son los
 * días desde que tu amigo generó su enlace (null = enlace antiguo sin fecha): lo suyo llega hasta ese día.
 */
data class FriendComparison(
    val thisWeek: SideBySide,
    val lastFourWeeks: SideBySide,
    val lifts: List<LiftCompare>,
    val friendDataAgeDays: Int?,
) {
    /** Sus datos son de otro día: hay que decirlo (y pedirle un enlace nuevo). */
    val friendDataStale: Boolean get() = (friendDataAgeDays ?: Int.MAX_VALUE) >= FriendCompare.STALE_DAYS
}

/**
 * Compara tu historial con el perfil compartido de un amigo, sin servidor: lo tuyo sale del historial del móvil y lo
 * suyo del resumen semanal que viaja en su enlace (o, en enlaces antiguos, de sus últimos entrenos).
 */
object FriendCompare {
    /** Semanas del periodo largo (la actual y las tres anteriores). */
    const val WEEKS = 4

    /** Datos de tu amigo con al menos estos días se avisan como viejos. */
    const val STALE_DAYS = 1

    internal const val TIE_EPSILON = 0.5

    fun compare(myHistory: List<Workout>, friend: SharedProfile, today: LocalDate, zone: ZoneId): FriendComparison {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val fourStart = monday.minusWeeks((WEEKS - 1).toLong())
        val done = myHistory.filter { it.isFinished }
        val mine = Strength.bestOneRepMax(done)
        val lifts = Strength.STANDARD_LIFTS.mapNotNull { id ->
            val m = mine[id]?.takeIf { it > 0 }
            val f = friend.records[id]?.takeIf { it > 0 }
            if (m == null && f == null) null else LiftCompare(id, m, f)
        }
        val age = friend.createdAtEpochMs.takeIf { it > 0 }?.let {
            ChronoUnit.DAYS.between(Instant.ofEpochMilli(it).atZone(zone).toLocalDate(), today).toInt().coerceAtLeast(0)
        }
        return FriendComparison(
            thisWeek = period(done, friend, monday, today, zone),
            lastFourWeeks = period(done, friend, fourStart, today, zone),
            lifts = lifts,
            friendDataAgeDays = age,
        )
    }

    private fun period(done: List<Workout>, friend: SharedProfile, from: LocalDate, to: LocalDate, zone: ZoneId): SideBySide {
        val (f, partial) = friendTotals(friend, from, to)
        return SideBySide(myTotals(done, from, to, zone), f, partial)
    }

    private fun myTotals(done: List<Workout>, from: LocalDate, to: LocalDate, zone: ZoneId): PeriodTotals {
        val inRange = done.filter { Instant.ofEpochMilli(it.startedAtEpochMs).atZone(zone).toLocalDate().let { d -> !d.isBefore(from) && !d.isAfter(to) } }
        return PeriodTotals(inRange.size, inRange.sumOf { it.totalVolume })
    }

    /** Lo del amigo entre [from] y [to] y si puede quedarse corto. */
    private fun friendTotals(friend: SharedProfile, from: LocalDate, to: LocalDate): Pair<PeriodTotals, Boolean> {
        if (friend.weeks.isNotEmpty()) {
            // Semanas enteras: [from] es lunes y la semana de [to] cuenta hasta donde llegue su enlace
            val weeks = friend.weeks.filter { it.mondayEpochDay >= from.toEpochDay() && it.mondayEpochDay <= to.toEpochDay() }
            return PeriodTotals(weeks.sumOf { it.sessions }, weeks.sumOf { it.volumeKg }) to false
        }
        val inRange = friend.recent.filter { it.epochDay >= from.toEpochDay() && it.epochDay <= to.toEpochDay() }
        // Solo vienen sus últimos entrenos: si el más viejo aún cae dentro y tiene más, puede haber otros fuera del enlace
        val oldest = friend.recent.minOfOrNull { it.epochDay }
        val partial = oldest != null && oldest >= from.toEpochDay() && friend.totals.workouts > friend.recent.size
        return PeriodTotals(inRange.size, inRange.sumOf { it.volumeKg }) to partial
    }
}
