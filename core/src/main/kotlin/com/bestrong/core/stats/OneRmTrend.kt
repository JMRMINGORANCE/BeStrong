package com.bestrong.core.stats

import com.bestrong.core.model.Workout

/** Evolución reciente del 1RM estimado de un ejercicio (para la mini gráfica de «Mejores 1RM estimados»). */
object OneRmTrend {
    /** Puntos que enseña la mini gráfica. */
    const val DEFAULT_POINTS = 8

    /**
     * El mejor 1RM estimado de cada entreno terminado con [exerciseId], del más antiguo al más reciente, quedándose
     * con los últimos [points]. Los entrenos sin series válidas (solo calentamiento, cluster…) no cuentan.
     */
    fun series(exerciseId: String, history: List<Workout>, points: Int = DEFAULT_POINTS): List<Double> =
        WorkoutStats.exerciseProgress(exerciseId, history).map { it.bestOneRepMax }.filter { it > 0 }.takeLast(points)

    /** Cambio entre el primer y el último punto de la serie; null si hay menos de dos. */
    fun delta(series: List<Double>): Double? = if (series.size < 2) null else series.last() - series.first()
}
