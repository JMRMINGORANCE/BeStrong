package com.bestrong.core.session

import com.bestrong.core.model.Equipment
import com.bestrong.core.model.Exercise

/**
 * Peso de partida para un ejercicio que nunca se ha hecho (rediseño Bento): en vez de 0 kg, lo mínimo razonable con
 * ese material para que la primera serie se pueda apuntar tal cual o ajustar con un par de toques. Prudente a
 * propósito (barra vacía, mancuernas ligeras): la doble progresión sube a partir de ahí.
 */
object StartingWeight {
    /** Kilos de partida (por mancuerna en las de mancuernas); 0 cuando el peso no aplica (peso corporal, bandas…). */
    fun forExercise(exercise: Exercise): Double = when (exercise.equipment) {
        // La barra olímpica vacía
        Equipment.BARBELL -> 20.0
        // La barra del multipower suele ir contrapesada: unos 10 kg reales
        Equipment.SMITH -> 10.0
        Equipment.DUMBBELL -> 6.0
        Equipment.KETTLEBELL -> 8.0
        Equipment.MACHINE -> 15.0
        Equipment.CABLE -> 10.0
        Equipment.BODYWEIGHT, Equipment.BAND, Equipment.OTHER -> 0.0
    }
}
