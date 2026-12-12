package com.bestrong.core.library

import com.bestrong.core.model.Equipment
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.SetType
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.training.BodyFocus
import com.bestrong.core.training.CareZone

/**
 * Alternativas equivalentes para cambiar de ejercicio cuando el material está ocupado
 * (mismo músculo principal), y conversión aproximada del peso para no perder la progresión.
 */
object Alternatives {
    /** Mismo músculo principal; primero los que comparten músculos secundarios, luego por material parecido. */
    fun forExercise(exercise: Exercise, all: List<Exercise>, available: Set<Equipment>? = null): List<Exercise> {
        // Primero las variantes del mismo movimiento (peso muerto → rumano), aunque su músculo principal sea otro
        val family = ExerciseLibrary.familyOf(exercise.id).toSet()
        return all.filter { it.id != exercise.id && it.tracking == exercise.tracking && (it.id in family || it.primaryMuscle == exercise.primaryMuscle) }
            .filter { available == null || it.equipment in available }
            .sortedWith(
                compareBy<Exercise> { if (it.id in family) 0 else 1 }
                    .thenByDescending { it.secondaryMuscles.intersect(exercise.secondaryMuscles.toSet()).size }
                    .thenBy { if (it.equipment == exercise.equipment) 0 else 1 },
            )
    }

    /** Factor aproximado de carga entre materiales (barra = 1). Mancuernas: peso de cada una. */
    private fun factor(e: Equipment): Double = when (e) {
        Equipment.BARBELL, Equipment.SMITH -> 1.0
        Equipment.DUMBBELL, Equipment.KETTLEBELL -> 0.4
        Equipment.MACHINE -> 1.1
        Equipment.CABLE -> 0.7
        else -> 0.0
    }

    /**
     * Series para el ejercicio nuevo: si ya lo hiciste antes se usan esas; si no, se convierten
     * las del ejercicio sustituido con el factor de material (redondeado a [stepKg]).
     */
    fun convertSets(from: Exercise, to: Exercise, sets: List<WorkoutSet>, previousOfNew: List<WorkoutSet>, stepKg: Double): List<WorkoutSet> {
        if (previousOfNew.isNotEmpty()) {
            // Calentamientos con calentamientos y efectivas con efectivas (si no, un calentamiento se lleva el peso de trabajo)
            val (prevWarm, prevWork) = previousOfNew.partition { it.type == SetType.WARMUP }
            var warmIndex = 0
            var workIndex = 0
            return sets.map { s ->
                val warm = s.type == SetType.WARMUP
                val pool = if (warm) prevWarm else prevWork
                val i = if (warm) warmIndex++ else workIndex++
                // Sin calentamientos (o sin efectivas) la otra vez: se usa lo que haya del ejercicio nuevo
                val p = pool.getOrNull(i) ?: pool.lastOrNull() ?: previousOfNew.last()
                // Las reps planeadas eran del ejercicio de antes: ya no sirven para comparar
                if (s.completed) s else s.copy(weightKg = p.weightKg, reps = p.reps, repsRight = p.repsRight.takeIf { to.unilateral }, durationSec = p.durationSec, targetReps = null)
            }
        }
        val ff = factor(from.equipment)
        val ft = factor(to.equipment)
        // El peso solo se convierte entre variantes del mismo movimiento: 140 kg de peso muerto no son 140 kg de remo
        val sameMovement = to.id in ExerciseLibrary.familyOf(from.id)
        if (ff == 0.0 || ft == 0.0 || !sameMovement) return newMovement(to, sets)
        return sets.map { s ->
            // Un ejercicio a dos lados no tiene «derecha»: si no, sus reps contarían en el volumen y saldría un desequilibrio
            if (s.completed) s else s.copy(weightKg = (Math.round(s.weightKg * ft / ff / stepKg) * stepKg).coerceAtLeast(0.0), repsRight = s.repsRight.takeIf { to.unilateral }, targetReps = null)
        }
    }

    // Otro movimiento que nunca has hecho: mismas series y reps (el mismo estímulo), con un mínimo de reps según el
    // ejercicio nuevo (un aislamiento a 3 reps no se calibra bien y castiga la articulación). El peso lo eliges tú
    private fun newMovement(to: Exercise, sets: List<WorkoutSet>): List<WorkoutSet> {
        val minReps = minRepsFor(to)
        return sets.map {
            if (it.completed) {
                it
            } else {
                val reps = if (to.tracking == TrackingType.WEIGHT_REPS && it.type != SetType.WARMUP) maxOf(it.reps, minReps) else it.reps
                it.copy(weightKg = 0.0, reps = reps, repsRight = it.repsRight?.let { r -> maxOf(r, reps) }.takeIf { to.unilateral }, targetReps = null)
            }
        }
    }

    private val smallMuscles = setOf(MuscleGroup.BICEPS, MuscleGroup.TRICEPS, MuscleGroup.CALVES, MuscleGroup.FOREARMS, MuscleGroup.ABS)

    /** Multiarticular: trabaja otros músculos grandes además del principal. */
    private fun isCompound(e: Exercise): Boolean = e.secondaryMuscles.any { it !in smallMuscles } && e.primaryMuscle !in smallMuscles

    /**
     * Reps mínimas al pasar a un ejercicio nuevo: 3 en multiarticulares con barra, 6 en el resto de
     * multiarticulares, 8 en aislamientos y 10 en polea o músculos pequeños.
     */
    fun minRepsFor(e: Exercise): Int = when {
        isCompound(e) && (e.equipment == Equipment.BARBELL || e.equipment == Equipment.SMITH) -> 3
        isCompound(e) -> 6
        e.equipment == Equipment.CABLE || e.primaryMuscle in smallMuscles -> 10
        else -> 8
    }

    /**
     * Alternativas según el motivo del cambio: sin el material del ejercicio, o evitando una zona que molesta.
     * [available] es el material del gimnasio activo y [doneBefore] dice si ya lo has hecho (tiene peso de referencia).
     */
    fun forReason(
        exercise: Exercise,
        all: List<Exercise>,
        reason: SwapReason,
        available: Set<Equipment>,
        zone: CareZone? = null,
        doneBefore: (String) -> Boolean = { false },
    ): List<Exercise> {
        val family = ExerciseLibrary.familyOf(exercise.id).toSet()
        val base = forExercise(exercise, all)
        fun usable(e: Exercise) = e.equipment in available || e.equipment == Equipment.BODYWEIGHT
        return when (reason) {
            SwapReason.ANY -> base.sortedBy { if (usable(it)) 0 else 1 }
            SwapReason.NO_EQUIPMENT -> base.filter { it.equipment != exercise.equipment }.sortedWith(
                compareBy<Exercise> { if (usable(it)) 0 else 1 }
                    .thenBy { if (it.id in family) 0 else 1 }
                    .thenBy { if (doneBefore(it.id)) 0 else 1 }
                    .thenBy { if (isCompound(it) == isCompound(exercise)) 0 else 1 }
                    .thenBy { closeness(exercise.equipment, it.equipment) },
            )
            SwapReason.DISCOMFORT -> base.filter { zone == null || BodyFocus.isSafe(it, setOf(zone)) }.sortedWith(
                compareBy<Exercise> { if (usable(it)) 0 else 1 }
                    .thenBy { gentleness(it.equipment, zone) }
                    .thenBy { if (isCompound(it)) 1 else 0 },
            )
        }
    }

    // Con molestias, primero lo más controlado: polea, máquina, mancuerna, peso corporal y barra (lumbar: máquina con apoyo)
    private fun gentleness(e: Equipment, zone: CareZone?): Int {
        val order = if (zone == CareZone.LOWER_BACK || zone == CareZone.KNEE) {
            listOf(Equipment.MACHINE, Equipment.CABLE, Equipment.DUMBBELL, Equipment.BAND, Equipment.BODYWEIGHT)
        } else {
            listOf(Equipment.CABLE, Equipment.MACHINE, Equipment.DUMBBELL, Equipment.BAND, Equipment.BODYWEIGHT)
        }
        return order.indexOf(e).takeIf { it >= 0 } ?: order.size
    }

    // Material sustituto más parecido: barra → mancuernas, máquina → polea, polea → mancuerna o banda
    private fun closeness(from: Equipment, to: Equipment): Int {
        val similar = when (from) {
            Equipment.BARBELL, Equipment.SMITH -> listOf(Equipment.DUMBBELL, Equipment.SMITH, Equipment.BARBELL, Equipment.MACHINE, Equipment.KETTLEBELL)
            Equipment.MACHINE -> listOf(Equipment.CABLE, Equipment.DUMBBELL, Equipment.SMITH)
            Equipment.CABLE -> listOf(Equipment.DUMBBELL, Equipment.BAND, Equipment.MACHINE)
            Equipment.DUMBBELL, Equipment.KETTLEBELL -> listOf(Equipment.KETTLEBELL, Equipment.DUMBBELL, Equipment.CABLE, Equipment.BAND, Equipment.BARBELL)
            else -> listOf(Equipment.BAND, Equipment.BODYWEIGHT, Equipment.DUMBBELL)
        }
        return similar.indexOf(to).takeIf { it >= 0 } ?: similar.size
    }

    /** La primera serie efectiva que tendría el ejercicio nuevo (para enseñar el peso y las reps antes de elegir). */
    fun preview(from: Exercise, to: Exercise, sets: List<WorkoutSet>, previousOfNew: List<WorkoutSet>, stepKg: Double): WorkoutSet? {
        val pending = sets.filterNot { it.completed }.ifEmpty { sets.takeLast(1).map { it.copy(completed = false) } }
        return convertSets(from, to, pending, previousOfNew, stepKg).firstOrNull { it.type != SetType.WARMUP }
    }
}

/** Por qué se cambia el ejercicio en mitad del entreno. */
enum class SwapReason { ANY, NO_EQUIPMENT, DISCOMFORT }
