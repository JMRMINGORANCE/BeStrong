package com.bestrong.core.training

import com.bestrong.core.model.Routine
import com.bestrong.core.model.Workout

/** Rutinas para empezar con un toque (widget, reloj, recordatorio): las que más tiempo llevan sin hacerse. */
object QuickRoutines {
    /** Hasta [count] rutinas activas con ejercicios, la que lleva más tiempo sin hacerse primero (las nunca hechas antes). */
    fun pick(routines: List<Routine>, history: List<Workout>, count: Int = 2): List<Routine> {
        val usable = routines.filter { !it.archived && it.exercises.isNotEmpty() }
        val last = history.filter { it.routineId != null }.groupBy { it.routineId }.mapValues { (_, ws) -> ws.maxOf { it.startedAtEpochMs } }
        return usable.sortedBy { last[it.id] ?: 0L }.take(count)
    }

    /**
     * La rutina que toca hoy sin programa: la asignada al día ISO [isoDay] (1 = lunes … 7 = domingo) que lleva más
     * tiempo sin hacerse; si ninguna lo tiene, la que más tiempo lleva sin hacerse ([pick]).
     */
    fun forDay(routines: List<Routine>, history: List<Workout>, isoDay: Int): Routine? =
        pick(routines.filter { isoDay in it.days }, history, count = 1).firstOrNull() ?: pick(routines, history, count = 1).firstOrNull()

    /**
     * Hasta [count] rutinas para empezar con un toque (widget): primero la que toca el día ISO [isoDay] ([forDay]) y
     * después las que más tiempo llevan sin hacerse, sin repetir.
     */
    fun pickForDay(routines: List<Routine>, history: List<Workout>, isoDay: Int, count: Int = 2): List<Routine> {
        val first = forDay(routines, history, isoDay)
        return if (first == null || count <= 0) emptyList() else listOf(first) + pick(routines.filterNot { it.id == first.id }, history, count - 1)
    }
}
