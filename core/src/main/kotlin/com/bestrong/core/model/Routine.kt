package com.bestrong.core.model

import com.bestrong.core.util.newId
import kotlinx.serialization.Serializable

@Serializable
data class RoutineSet(
    val weightKg: Double = 0.0,
    val reps: Int = 10,
    val durationSec: Int = 0,
    val type: SetType = SetType.NORMAL,
) {
    companion object {
        /** Series de partida para un ejercicio sin historial: 3×10, 3×30 s o un bloque de cardio. */
        fun defaultsFor(tracking: TrackingType, count: Int = 3): List<RoutineSet> = when (tracking) {
            TrackingType.CARDIO -> listOf(RoutineSet(reps = 0, durationSec = TrackingType.DEFAULT_CARDIO_SEC))
            TrackingType.DURATION -> List(count.coerceAtLeast(1)) { RoutineSet(reps = 0, durationSec = 30) }
            // Distancia (paseo del granjero, trineo): sin reps (unas 10 ocultas sumaban volumen fantasma)
            TrackingType.DISTANCE -> List(count.coerceAtLeast(1)) { RoutineSet(reps = 0) }
            else -> List(count.coerceAtLeast(1)) { RoutineSet(reps = 10) }
        }
    }
}

@Serializable
data class RoutineExercise(
    val id: String = newId(),
    val exercise: Exercise,
    val sets: List<RoutineSet> = List(3) { RoutineSet() },
    val restSeconds: Int = WorkoutExercise.DEFAULT_REST_SECONDS,
    val notes: String = "",
    val supersetId: String? = null,
    val tempo: String? = null,
    /** Esfuerzo objetivo de las series efectivas (RPE 6–10); null = sin objetivo. */
    val targetRpe: Double? = null,
)

@Serializable
data class Routine(
    val id: String = newId(),
    val name: String,
    val exercises: List<RoutineExercise> = emptyList(),
    val notes: String = "",
    val position: Int = 0,
    /** Emoji para reconocer la rutina de un vistazo (💪, 🦵…). */
    val emoji: String? = null,
    /** Carpeta en Inicio («Bloque de fuerza», «Casa»…); null = sin carpeta. */
    val folder: String? = null,
    /** Archivada: no sale en Inicio, el reloj ni el widget, pero se conserva (y se puede recuperar). */
    val archived: Boolean = false,
    /** Gimnasio en el que se suele hacer: al empezarla en el móvil pasa a ser el activo (null = el que haya). */
    val gymId: String? = null,
    /**
     * Días de la semana en los que toca (ISO: 1 = lunes … 7 = domingo), ordenados y sin repetir; vacía = cualquier
     * día. Sin programa activo, Hoy sugiere la rutina asignada al día de hoy.
     */
    val days: List<Int> = emptyList(),
) {
    /** Nombre con su emoji delante, si tiene. */
    val displayName: String get() = emoji?.let { "$it $name" } ?: name

    /**
     * Crea un entrenamiento a partir de la rutina. Si hay un historial previo del ejercicio,
     * los pesos/reps se rellenan con lo que se hizo la última vez (como hace Hevy).
     */
    fun toWorkout(
        nowEpochMs: Long,
        previousSets: (exerciseId: String) -> List<WorkoutSet> = { emptyList() },
        source: WorkoutSource = WorkoutSource.PHONE,
        /** Lo hecho en el bloque n.º (ejercicio, n) la última vez, para el 2.º bloque del mismo ejercicio en adelante. */
        previousBlock: (exerciseId: String, occurrence: Int) -> List<WorkoutSet>? = { _, _ -> null },
    ): Workout = Workout(
        name = name,
        routineId = id,
        startedAtEpochMs = nowEpochMs,
        source = source,
        exercises = exercises.mapIndexed { index, re ->
            // El mismo ejercicio en otro bloque (3×5 pesado y 3×10 de descarga): cada uno con lo suyo de la última vez
            val occurrence = exercises.take(index).count { it.exercise.id == re.exercise.id }
            val previous = (if (occurrence > 0) previousBlock(re.exercise.id, occurrence) else null) ?: previousSets(re.exercise.id)
            WorkoutExercise(
                exercise = re.exercise,
                restSeconds = re.restSeconds,
                notes = re.notes,
                supersetId = re.supersetId,
                tempo = re.tempo,
                targetRpe = re.targetRpe,
                sets = re.sets.mapIndexed { i, rs ->
                    // Calentamientos con calentamientos, drop sets con drop sets y efectivas (normal, fallo…) con efectivas
                    val kind = matchKind(rs.type)
                    val sameKindIndex = re.sets.take(i).count { matchKind(it.type) == kind }
                    // Una serie que la última vez se saltó toma la última hecha de su tipo (no el peso viejo de la rutina)
                    val prev = previous.filter { matchKind(it.type) == kind }.let { it.getOrNull(sameKindIndex) ?: it.lastOrNull() }
                    prefilledSet(rs, prev, re.exercise.tracking)
                },
            )
        },
    )

    /**
     * Rutina con la estructura del entreno que se hizo a partir de ella (ejercicios, orden, series,
     * descansos…), conservando su identidad, nombre, emoji, notas y posición.
     */
    fun updatedFrom(workout: Workout): Routine = copy(
        // La nota de cada ejercicio es la de la rutina: la escrita en el entreno era de ese día («hoy me dolió el hombro»)
        exercises = exercisesOf(workout).map { re -> re.copy(notes = exercises.firstOrNull { it.exercise.id == re.exercise.id }?.notes ?: re.notes) },
    )

    /** Si el entreno cambió la estructura de la rutina (ejercicios, orden, nº de series, tipos o descansos). */
    fun structureDiffersFrom(workout: Workout): Boolean {
        // Si va en superserie con el siguiente, no el id (desenlazar y volver a enlazar crea otro id con la misma forma)
        fun shapes(l: List<RoutineExercise>) = l.mapIndexed { i, e ->
            listOf(e.exercise.id, e.sets.map { it.type }, e.restSeconds, e.supersetId != null && e.supersetId == l.getOrNull(i + 1)?.supersetId)
        }
        return shapes(exercises) != shapes(exercisesOf(workout))
    }

    companion object {
        /**
         * Para repetir un entreno: lo que se hizo (no las series saltadas) y sin las notas de ese día,
         * que eran de esa sesión ([templateNote] = la nota fija de la rutina de origen, si la hay).
         */
        fun repeatOf(workout: Workout, keepAllSets: Boolean = false, templateNote: (WorkoutExercise) -> String = { "" }): Routine = fromWorkout(
            workout.copy(
                exercises = workout.exercises.map {
                    // Con rutina de origen se repite su estructura completa (saltarse una serie no la cambia)
                    it.copy(notes = templateNote(it), sets = if (keepAllSets) it.sets else it.completedSets.ifEmpty { it.sets })
                },
            ),
        )

        /** Guarda un entrenamiento terminado como rutina nueva. */
        fun fromWorkout(workout: Workout, name: String = workout.name): Routine = Routine(
            name = name,
            exercises = exercisesOf(workout),
        )

        private fun exercisesOf(workout: Workout): List<RoutineExercise> = workout.exercises.map { we ->
            RoutineExercise(
                exercise = we.exercise,
                restSeconds = we.restSeconds,
                notes = we.notes,
                supersetId = we.supersetId,
                tempo = we.tempo,
                targetRpe = we.targetRpe,
                // Las reps objetivo (si las había), no las que salieron: 10/8/7 en un 3×10 no rebaja el plan
                sets = we.sets.map { RoutineSet(it.weightKg, it.targetReps ?: it.reps, it.durationSec, it.type) },
            )
        }
    }
}

/** La rutina con el día ISO [day] (1 = lunes … 7 = domingo) puesto o quitado; los días quedan ordenados y sin repetir. */
fun Routine.withDayToggled(day: Int): Routine {
    if (day !in 1..7) return this
    val set = days.filter { it in 1..7 }.toSortedSet()
    if (!set.add(day)) set.remove(day)
    return copy(days = set.toList())
}

/**
 * Superseries coherentes: cada grupo son ejercicios seguidos (si el mismo id reaparece más abajo,
 * ese tramo pasa a ser otro grupo) y un «grupo» de un solo ejercicio deja de ser superserie.
 */
fun Routine.normalizedSupersets(): Routine {
    val runs = mutableListOf<MutableList<Int>>()
    exercises.forEachIndexed { i, re ->
        val prev = exercises.getOrNull(i - 1)
        if (re.supersetId != null && prev?.supersetId == re.supersetId) runs.last().add(i) else runs.add(mutableListOf(i))
    }
    val seen = mutableSetOf<String>()
    val ids = arrayOfNulls<String>(exercises.size)
    runs.forEach { run ->
        val id = exercises[run.first()].supersetId
        if (id != null && run.size > 1) {
            val groupId = if (seen.add(id)) id else newId()
            run.forEach { ids[it] = groupId }
        }
    }
    val fixed = exercises.mapIndexed { i, re -> if (re.supersetId == ids[i]) re else re.copy(supersetId = ids[i]) }
    return if (fixed == exercises) this else copy(exercises = fixed)
}

/** Índices del tramo seguido de la misma superserie que contiene [index] (solo él si no tiene). */
private fun Routine.blockAt(index: Int): IntRange {
    val id = exercises[index].supersetId ?: return index..index
    var start = index
    var end = index
    while (start > 0 && exercises[start - 1].supersetId == id) start--
    while (end < exercises.lastIndex && exercises[end + 1].supersetId == id) end++
    return start..end
}

/**
 * Mueve el ejercicio [from] un puesto arriba ([down] = false) o abajo sin romper superseries: dentro de
 * su superserie cambia de orden con el vecino; si no, se mueve su bloque entero (él o toda su superserie)
 * al otro lado del bloque vecino.
 */
fun Routine.moveKeepingSupersets(from: Int, down: Boolean): Routine {
    val neighbour = if (down) from + 1 else from - 1
    if (from !in exercises.indices || neighbour !in exercises.indices) return this
    val list = exercises.toMutableList()
    val own = blockAt(from)
    if (neighbour in own) {
        list.add(neighbour, list.removeAt(from))
    } else {
        val other = blockAt(neighbour)
        val moved = exercises.slice(own)
        val passed = exercises.slice(other)
        val reordered = if (down) passed + moved else moved + passed
        reordered.forEachIndexed { k, re -> list[minOf(own.first, other.first) + k] = re }
    }
    return copy(exercises = list)
}

/**
 * El ejercicio corregido en la rutina. Con otro tipo de registro, las series vuelven a las de partida (las de antes
 * ya no encajan: reps donde ahora van segundos) y el RPE objetivo solo queda con peso × reps.
 */
fun RoutineExercise.withEdited(ex: Exercise): RoutineExercise = copy(
    exercise = ex,
    sets = if (exercise.tracking != ex.tracking) RoutineSet.defaultsFor(ex.tracking, sets.size) else sets,
    targetRpe = targetRpe.takeIf { ex.tracking == TrackingType.WEIGHT_REPS },
)

/** Grupo con el que se empareja una serie con la de la última vez: calentamiento, drop set o efectiva. */
internal fun matchKind(type: SetType): Int = when (type) {
    SetType.WARMUP -> 0
    SetType.DROP -> 1
    else -> 2
}

/** Serie de la rutina [rs] con lo de la última vez ([prev]) según cómo se registra el ejercicio. */
private fun prefilledSet(rs: RoutineSet, prev: WorkoutSet?, tracking: TrackingType): WorkoutSet {
    val distance = tracking == TrackingType.DISTANCE
    // De tiempo o cardio (o pasado a serlo): sin peso ni reps (no se ven; los de cuando era de peso y reps, también
    // al repetir un entreno viejo, sumaban volumen y récords)
    val noLoad = tracking == TrackingType.DURATION || tracking == TrackingType.CARDIO
    return WorkoutSet(
        // También la ayuda de la última vez (dominada asistida: peso negativo)
        weightKg = if (noLoad) 0.0 else prev?.weightKg?.takeIf { it != 0.0 } ?: rs.weightKg,
        // Unilateral: también el lado derecho (si no, al marcarla solo contaba el izquierdo)
        repsRight = prev?.repsRight,
        reps = if (distance) {
            0
        } else if (noLoad) {
            0
        } else {
            prev?.reps?.takeIf { it > 0 } ?: rs.reps
        },
        durationSec = prev?.durationSec?.takeIf { it > 0 } ?: rs.durationSec,
        // Los metros de la última vez (paseo del granjero, trineo): si no, salían a 0
        distanceM = prev?.distanceM ?: 0.0,
        type = rs.type,
        targetReps = rs.reps.takeIf { it > 0 && rs.durationSec == 0 && !distance },
    )
}
