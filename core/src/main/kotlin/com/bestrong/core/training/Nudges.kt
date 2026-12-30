package com.bestrong.core.training

import com.bestrong.core.model.Exercise
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.Routine
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.Workout
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Un aviso inteligente: algo concreto que hacer hoy, sacado del historial. [key] lo identifica (para descartarlo). */
sealed interface Nudge {
    val key: String

    /** La rutina de hoy lleva [exercise] y su última serie buena está a [gapKg] (de 1RM estimado) de su récord. */
    data class NearRecord(val exercise: Exercise, val gapKg: Double, val recordKg: Double) : Nudge {
        override val key: String get() = "record:${exercise.id}"
    }

    /** Te falta una sesión para el objetivo de la semana ([done] de [goal]). */
    data class OneSessionLeft(val goal: Int, val done: Int) : Nudge {
        override val key: String get() = "goal:$goal"
    }

    /** Llevas [days] días sin entrenar [muscle] (aunque sí entrenas otras cosas). */
    data class MuscleGap(val muscle: MuscleGroup, val days: Int) : Nudge {
        override val key: String get() = "muscle:${muscle.name}"
    }
}

/**
 * Avisos inteligentes, de más a menos útil hoy: un récord al alcance en la rutina que toca, la última sesión para el
 * objetivo semanal y un músculo grande olvidado. Puro: lo usan la notificación diaria y la tarjeta de Hoy.
 */
object Nudges {
    /** Músculos grandes que se vigilan (los pequeños se trabajan de rebote). */
    val MAJOR_MUSCLES: List<MuscleGroup> = listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.SHOULDERS, MuscleGroup.QUADRICEPS, MuscleGroup.HAMSTRINGS)

    /** Días sin un músculo para avisar. */
    const val MUSCLE_GAP_DAYS = 5

    /** Solo cuentan los músculos trabajados en estas semanas (los que de verdad entrenas). */
    private const val LOOKBACK_DAYS = 42L

    /** Margen para «cerca del récord»: la última serie a menos de un 5 % del mejor 1RM estimado. */
    const val RECORD_MARGIN = 0.05

    /** Diferencias menores no merecen aviso (ya estás en tu récord). */
    private const val MIN_GAP_KG = 0.5

    fun compute(history: List<Workout>, todayRoutine: Routine?, weeklyGoal: Int, today: LocalDate, zone: ZoneId): List<Nudge> {
        val done = history.filter { it.isFinished }
        if (done.isEmpty()) return emptyList()
        val dayOf = { w: Workout -> Instant.ofEpochMilli(w.startedAtEpochMs).atZone(zone).toLocalDate() }
        val trainedToday = done.any { dayOf(it) == today }
        return listOfNotNull(
            if (trainedToday) null else nearRecord(done, todayRoutine),
            if (trainedToday) null else oneSessionLeft(done, weeklyGoal, today, dayOf),
            muscleGap(done, today, dayOf),
        )
    }

    /** El ejercicio de la rutina de hoy más cerca de su récord (dentro del margen). */
    private fun nearRecord(done: List<Workout>, routine: Routine?): Nudge.NearRecord? {
        routine ?: return null
        val sorted = done.sortedByDescending { it.startedAtEpochMs }
        return routine.exercises.map { it.exercise }.distinctBy { it.id }.filter { it.tracking == TrackingType.WEIGHT_REPS }.mapNotNull { ex ->
            val sessions = sorted.mapNotNull { w -> w.exercises.filter { it.exercise.id == ex.id }.flatMap { it.completedSets }.takeIf { it.isNotEmpty() } }
            val last = sessions.firstOrNull()?.maxOfOrNull { it.estimatedOneRepMax } ?: return@mapNotNull null
            val record = sessions.flatten().maxOf { it.estimatedOneRepMax }
            val gap = record - last
            val withinReach = gap >= MIN_GAP_KG && gap <= record * RECORD_MARGIN
            if (last <= 0 || !withinReach) return@mapNotNull null
            Nudge.NearRecord(ex, kotlin.math.ceil(gap * 2) / 2, record)
        }.minByOrNull { it.gapKg / it.recordKg }
    }

    private fun oneSessionLeft(done: List<Workout>, goal: Int, today: LocalDate, dayOf: (Workout) -> LocalDate): Nudge.OneSessionLeft? {
        if (goal <= 0) return null
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val days = done.map(dayOf).filter { !it.isBefore(monday) && !it.isAfter(today) }.distinct().size
        return if (goal - days == 1) Nudge.OneSessionLeft(goal, days) else null
    }

    /** El músculo grande que más tiempo lleva sin entrenarse, si entrenas otras cosas y pasa de [MUSCLE_GAP_DAYS]. */
    private fun muscleGap(done: List<Workout>, today: LocalDate, dayOf: (Workout) -> LocalDate): Nudge.MuscleGap? {
        val daysAgo = { w: Workout -> ChronoUnit.DAYS.between(dayOf(w), today) }
        // Entrenando estos días (si no, el aviso es el recordatorio de entrenar, no este)
        if (done.none { daysAgo(it) in 0 until MUSCLE_GAP_DAYS }) return null
        val last = HashMap<MuscleGroup, Long>()
        done.filter { daysAgo(it) in 0..LOOKBACK_DAYS }.forEach { w ->
            val ago = daysAgo(w)
            w.exercises.filter { it.completedSets.isNotEmpty() }.forEach { we ->
                val m = we.exercise.primaryMuscle
                if (m in MAJOR_MUSCLES) last[m] = minOf(last[m] ?: Long.MAX_VALUE, ago)
            }
        }
        return last.filterValues { it >= MUSCLE_GAP_DAYS }.maxByOrNull { it.value }?.let { (m, d) -> Nudge.MuscleGap(m, d.toInt()) }
    }
}
