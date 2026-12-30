package com.bestrong.core.session

import com.bestrong.core.model.Exercise
import com.bestrong.core.model.SetType
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.model.WorkoutSource
import com.bestrong.core.model.matchKind
import com.bestrong.core.training.RestPolicy
import com.bestrong.core.training.WarmupGenerator
import com.bestrong.core.util.WeightUnit

/**
 * Operaciones inmutables sobre el entrenamiento en curso. Las usan tanto el móvil como el reloj.
 */
object WorkoutEditor {

    fun empty(nowEpochMs: Long, source: WorkoutSource = WorkoutSource.PHONE, name: String = defaultName(nowEpochMs)) =
        Workout(name = name, startedAtEpochMs = nowEpochMs, source = source)

    fun defaultName(nowEpochMs: Long): String {
        val hour = java.time.Instant.ofEpochMilli(nowEpochMs).atZone(java.time.ZoneId.systemDefault()).hour
        return when (hour) {
            in 5..11 -> "Entrenamiento de mañana"
            in 12..15 -> "Entrenamiento de mediodía"
            in 16..20 -> "Entrenamiento de tarde"
            else -> "Entrenamiento de noche"
        }
    }

    /** Añade [exercises] al final; con [superset] (y dos o más) van juntos en una superserie nueva. */
    fun addExercises(
        workout: Workout,
        exercises: List<Exercise>,
        previousSets: (String) -> List<WorkoutSet> = { emptyList() },
        restFor: (Exercise) -> Int = { RestPolicy.defaultFor(it) },
        superset: Boolean = false,
    ): Workout {
        val group = if (superset && exercises.size >= 2) com.bestrong.core.util.newId() else null
        return workout.copy(
            exercises = workout.exercises + exercises.map { ex ->
                val prev = previousSets(ex.id)
                val sets = if (prev.isNotEmpty()) {
                    prev.map { it.asPending() }
                } else if (ex.tracking == TrackingType.CARDIO) {
                    listOf(WorkoutSet(durationSec = TrackingType.DEFAULT_CARDIO_SEC))
                } else {
                    // De tiempo: 30 s; de distancia: sin reps (sumarían volumen fantasma); el resto, 3×10. Sin historial,
                    // un peso de partida prudente según el material en vez de 0 kg
                    val start = if (ex.tracking == TrackingType.WEIGHT_REPS) StartingWeight.forExercise(ex) else 0.0
                    List(3) {
                        WorkoutSet(
                            weightKg = start,
                            reps = if (ex.tracking == TrackingType.DURATION || ex.tracking == TrackingType.DISTANCE) 0 else 10,
                            durationSec = if (ex.tracking == TrackingType.DURATION) 30 else 0,
                        )
                    }
                }
                WorkoutExercise(exercise = ex, sets = sets, restSeconds = restFor(ex), supersetId = group)
            },
        )
    }

    // --- Orden y tiempo restante ----------------------------------------------------------

    /** Saltar un ejercicio y volver a él después: pasa al final (las superseries se mantienen juntas). */
    fun skipExercise(workout: Workout, workoutExerciseId: String): Workout {
        val we = workout.exercises.firstOrNull { it.id == workoutExerciseId } ?: return workout
        val group = we.supersetId?.let { id -> workout.exercises.filter { it.supersetId == id } } ?: listOf(we)
        return workout.copy(exercises = workout.exercises.filterNot { it in group } + group)
    }

    /**
     * Tiempo estimado para terminar: cada serie pendiente ≈ [secondsPerSet] (o lo que dure, si es por
     * tiempo o cardio) más el descanso de su ejercicio, salvo la última del entreno. En una superserie
     * solo se descansa al cerrar la ronda (tras el último ejercicio del grupo).
     */
    fun estimatedRemainingSeconds(
        workout: Workout,
        secondsPerSet: Int = 40,
        nowEpochMs: Long = System.currentTimeMillis(),
        warmupRestSeconds: Int = WARMUP_REST_SECONDS,
        /** Fin del descanso en marcha (lo que le queda también cuenta). */
        restEndsAtEpochMs: Long? = null,
    ): Int {
        // En pausa, el cronómetro de cardio está parado donde se paró (como al marcarlo)
        val clock = stopwatchEnd(workout, nowEpochMs)
        val pending = workout.exercises.withIndex().flatMap { (i, we) ->
            we.sets.withIndex().filter { !it.value.completed }.map { (k, set) -> pendingCost(workout, i, k, set, secondsPerSet, clock, warmupRestSeconds) }
        }
        if (pending.isEmpty()) return 0
        val restLeft = restEndsAtEpochMs?.let { ((it - nowEpochMs) / 1000).toInt().coerceAtLeast(0) } ?: 0
        return restLeft + pending.sumOf { it.first } + pending.dropLast(1).sumOf { it.second }
    }

    // --- Pausa y entreno olvidado -----------------------------------------------------------

    fun pause(workout: Workout, nowEpochMs: Long): Workout =
        if (workout.isPaused) workout else workout.copy(pausedAtEpochMs = nowEpochMs)

    /** Hasta dónde cuenta un cronómetro de cardio: en pausa se queda donde se paró. */
    private fun stopwatchEnd(workout: Workout, nowEpochMs: Long): Long = workout.pausedAtEpochMs?.coerceAtMost(nowEpochMs) ?: nowEpochMs

    fun resume(workout: Workout, nowEpochMs: Long): Workout {
        val since = workout.pausedAtEpochMs ?: return workout
        val paused = (nowEpochMs - since).coerceAtLeast(0)
        // Un cronómetro de cardio en marcha no cuenta la pausa (se corre su inicio lo que duró)
        val exercises = if (runningCardio(workout) == null) {
            workout.exercises
        } else {
            workout.exercises.map { we -> we.copy(sets = we.sets.map { s -> s.startedAtEpochMs?.takeIf { s.isRunning }?.let { s.copy(startedAtEpochMs = it + (nowEpochMs - maxOf(since, it)).coerceAtLeast(0)) } ?: s }) }
        }
        return workout.copy(pausedAtEpochMs = null, pausedTotalMs = workout.pausedTotalMs + paused, exercises = exercises)
    }

    /** Lleva más de [limitMs] sin ningún cambio (se dejó abierto sin querer). */
    fun isForgotten(workout: Workout, nowEpochMs: Long, limitMs: Long = 3 * 3_600_000L): Boolean =
        !workout.isPaused && nowEpochMs - workout.updatedAtEpochMs > limitMs

    /** Termina un entreno olvidado a la hora del último cambio, no a la de ahora. */
    fun finishAtLastActivity(workout: Workout): Workout {
        val resumed = resume(workout, workout.pausedAtEpochMs ?: workout.updatedAtEpochMs)
        return finish(resumed, resumed.updatedAtEpochMs)
    }

    /** Sustituye un ejercicio por una alternativa conservando el descanso y adaptando los pesos. */
    fun substitute(workout: Workout, workoutExerciseId: String, to: Exercise, previousOfNew: List<WorkoutSet>, stepKg: Double): Workout {
        val we = workout.exercises.firstOrNull { it.id == workoutExerciseId } ?: return workout
        val done = we.sets.filter { it.completed }
        val targetRpe = we.targetRpe.takeIf { to.tracking == com.bestrong.core.model.TrackingType.WEIGHT_REPS }
        return if (done.isEmpty()) replaceAll(workout, we, to, previousOfNew, stepKg, targetRpe) else splitReplace(workout, we, done, to, previousOfNew, stepKg, targetRpe)
    }

    private fun splitReplace(workout: Workout, we: WorkoutExercise, done: List<WorkoutSet>, to: Exercise, previousOfNew: List<WorkoutSet>, stepKg: Double, targetRpe: Double?): Workout {
        // Con series ya hechas, esas se quedan en el ejercicio original (eran de él: récords, «anterior»); lo que
        // queda pasa a uno nuevo justo debajo. Las pendientes movidas se marcan borradas para que el reloj no las devuelva
        val pending = we.sets.filterNot { it.completed }.ifEmpty { listOf(we.sets.last().asPending()) }
        val replacement = WorkoutExercise(
            exercise = to,
            sets = com.bestrong.core.library.Alternatives.convertSets(we.exercise, to, pending, previousOfNew, stepKg).map { it.copy(id = com.bestrong.core.util.newId()) },
            restSeconds = we.restSeconds,
            targetRpe = targetRpe,
            // Sigue en la misma superserie (si no, al normalizar se deshacía la de todos)
            supersetId = we.supersetId,
        )
        val exercises = workout.exercises.flatMap { if (it.id == we.id) listOf(it.copy(sets = done), replacement) else listOf(it) }
        val tombstones = we.sets.filterNot { it.completed }.associate { it.id to emptySet<String>() }
        return workout.copy(exercises = normalizedSupersets(exercises), deletedIds = workout.deletedIds + tombstones)
    }

    private fun replaceAll(workout: Workout, we: WorkoutExercise, to: Exercise, previousOfNew: List<WorkoutSet>, stepKg: Double, targetRpe: Double?): Workout =
        updateExercise(workout, we.id) {
            it.copy(exercise = to, sets = com.bestrong.core.library.Alternatives.convertSets(we.exercise, to, we.sets, previousOfNew, stepKg), targetRpe = targetRpe)
        }

    fun removeExercise(workout: Workout, workoutExerciseId: String): Workout =
        dropLoneSupersets(
            workout.copy(
                exercises = workout.exercises.filterNot { it.id == workoutExerciseId },
                // Conocidas: las hechas y las que se hicieron y desmarcaron (una copia vieja, aún marcada, no lo resucita)
                deletedIds = workout.deletedIds + (
                    workoutExerciseId to workout.exercises.firstOrNull { it.id == workoutExerciseId }?.sets.orEmpty()
                        .filter { it.completed || it.uncompletedAtEpochMs != null }.map { it.id }.toSet()
                    ),
            ),
        )

    /** Una superserie de un solo ejercicio ya no lo es (p. ej. tras quitar a su pareja). */
    fun dropLoneSupersets(workout: Workout): Workout {
        val sizes = workout.exercises.mapNotNull { it.supersetId }.groupingBy { it }.eachCount()
        if (sizes.values.none { it == 1 }) return workout
        return workout.copy(exercises = workout.exercises.map { if (it.supersetId != null && sizes[it.supersetId] == 1) it.copy(supersetId = null) else it })
    }

    /**
     * Deshacer exacto de un borrado ([before] → [after]): devuelve cómo volver a poner, en su sitio, solo
     * los ejercicios y series que se quitaron (y las superseries que se deshicieron), respetando lo que el
     * usuario haya cambiado después.
     */
    fun undoRemoval(before: Workout, after: Workout): (Workout) -> Workout {
        val afterById = after.exercises.associateBy { it.id }
        val removedExercises = before.exercises.withIndex().filter { it.value.id !in afterById }
        val removedSets = before.exercises.flatMap { we ->
            val kept = afterById[we.id]?.sets?.map { it.id }?.toSet() ?: return@flatMap emptyList()
            we.sets.withIndex().filter { it.value.id !in kept }.map { Triple(we.id, it.index, it.value) }
        }
        val unlinked = before.exercises.filter { it.supersetId != null && afterById[it.id]?.let { a -> a.supersetId == null } == true }
            .associate { it.id to it.supersetId!! }
        return { w ->
            // Lo recuperado vuelve con ids nuevos: el reloj pudo recibir ya el borrado, y con el id de antes su
            // marca de borrado lo volvería a quitar al fusionar
            var exercises = w.exercises.map { we ->
                val sets = removedSets.filter { it.first == we.id && we.sets.none { s -> s.id == it.third.id } }
                    .fold(we.sets) { acc, (_, index, set) -> acc.toMutableList().apply { add(index.coerceAtMost(size), set.copy(id = com.bestrong.core.util.newId())) } }
                we.copy(sets = sets, supersetId = we.supersetId ?: unlinked[we.id])
            }
            removedExercises.filter { r -> exercises.none { it.id == r.value.id } }.forEach { (index, we) ->
                val fresh = we.copy(id = com.bestrong.core.util.newId(), sets = we.sets.map { it.copy(id = com.bestrong.core.util.newId()) })
                exercises = exercises.toMutableList().apply { add(index.coerceAtMost(size), fresh) }
            }
            // Las marcas de borrado se quedan: lo recuperado lleva ids nuevos, y así una copia vieja del reloj (que aún tenga
            // lo borrado con los ids de antes) no lo duplica al fusionar
            w.copy(exercises = exercises)
        }
    }

    fun moveExercise(workout: Workout, from: Int, to: Int): Workout {
        if (from !in workout.exercises.indices || to !in workout.exercises.indices) return workout
        val list = workout.exercises.toMutableList()
        list.add(to, list.removeAt(from))
        // Mover dentro o a través de una superserie no puede dejar un grupo partido (A, C, B con A y B juntas):
        // cada tramo seguido es su propio grupo y uno de un solo ejercicio deja de ser superserie
        return workout.copy(exercises = normalizedSupersets(list))
    }

    /**
     * Nuevo orden de una vez (propuesta 15, «Cambiar el orden»): [orderedIds] son los ids de los ejercicios del
     * entreno en el orden elegido; los que no estén se quedan al final, en su orden. Una superserie que quede
     * separada se parte, como al mover de uno en uno.
     */
    fun reorderExercises(workout: Workout, orderedIds: List<String>): Workout {
        val position = orderedIds.withIndex().associate { it.value to it.index }
        val sorted = workout.exercises.withIndex()
            .sortedBy { (i, we) -> position[we.id] ?: (orderedIds.size + i) }
            .map { it.value }
        if (sorted.map { it.id } == workout.exercises.map { it.id }) return workout
        return workout.copy(exercises = normalizedSupersets(sorted))
    }

    /** Índice donde se colocaría el ejercicio con «Hacer ahora», o null si ya es el que toca (o no queda nada). */
    fun doNowTarget(workout: Workout, workoutExerciseId: String): Int? {
        val list = workout.exercises
        val we = list.firstOrNull { it.id == workoutExerciseId }
        val pending = we != null && (we.sets.isEmpty() || we.sets.any { !it.completed })
        var current = list.indexOfFirst { e -> e.sets.isEmpty() || e.sets.any { !it.completed } }
        // Si el que toca está en una superserie, se entra antes del grupo entero (no se parte)
        while (current > 0 && list[current].supersetId != null && list[current - 1].supersetId == list[current].supersetId) current--
        val groupStart = we?.supersetId?.let { id -> list.indexOfFirst { it.supersetId == id } } ?: list.indexOf(we)
        return current.takeIf { pending && it in 0 until groupStart }
    }

    /**
     * «Hacer ahora» (propuesta 15: la máquina del que toca está ocupada): el ejercicio, con su superserie, pasa
     * justo antes del primero que queda por hacer. Lo ya hecho no se mueve.
     */
    fun doNow(workout: Workout, workoutExerciseId: String): Workout {
        val target = doNowTarget(workout, workoutExerciseId) ?: return workout
        val we = workout.exercises.first { it.id == workoutExerciseId }
        val group = we.supersetId?.let { id -> workout.exercises.filter { it.supersetId == id } } ?: listOf(we)
        val rest = workout.exercises.filterNot { it in group }
        return workout.copy(exercises = normalizedSupersets(rest.take(target) + group + rest.drop(target)))
    }

    private fun normalizedSupersets(exercises: List<WorkoutExercise>): List<WorkoutExercise> {
        val runs = mutableListOf<MutableList<Int>>()
        exercises.forEachIndexed { i, we ->
            if (we.supersetId != null && exercises.getOrNull(i - 1)?.supersetId == we.supersetId) runs.last().add(i) else runs.add(mutableListOf(i))
        }
        val seen = mutableSetOf<String>()
        val ids = arrayOfNulls<String>(exercises.size)
        runs.forEach { run ->
            val id = exercises[run.first()].supersetId
            if (id != null && run.size > 1) {
                val groupId = if (seen.add(id)) id else com.bestrong.core.util.newId()
                run.forEach { ids[it] = groupId }
            }
        }
        return exercises.mapIndexed { i, we -> if (we.supersetId == ids[i]) we else we.copy(supersetId = ids[i]) }
    }

    fun replaceExercise(workout: Workout, workoutExerciseId: String, exercise: Exercise): Workout =
        updateExercise(workout, workoutExerciseId) {
            it.copy(
                exercise = exercise,
                targetRpe = it.targetRpe.takeIf { exercise.tracking == com.bestrong.core.model.TrackingType.WEIGHT_REPS },
                // Otro ejercicio: el plan de reps del anterior no vale
                sets = it.sets.map { s -> if (s.completed) s else s.copy(targetReps = null) },
            )
        }

    fun updateExercise(workout: Workout, workoutExerciseId: String, block: (WorkoutExercise) -> WorkoutExercise): Workout =
        workout.copy(exercises = workout.exercises.map { if (it.id == workoutExerciseId) block(it) else it })

    /**
     * Drop set: justo después de la última serie efectiva, una serie de tipo drop con el peso bajado
     * un 20 % (redondeado a [stepKg]) y las mismas reps como objetivo.
     */
    fun addDropSet(workout: Workout, workoutExerciseId: String, stepKg: Double): Workout = updateExercise(workout, workoutExerciseId) { we ->
        val base = we.sets.lastOrNull { it.type != SetType.WARMUP } ?: return@updateExercise we
        val raw = base.weightKg * DROP_FACTOR
        val weight = when {
            // Con asistencia (peso negativo) «bajar» es ayudarse más
            base.weightKg < 0 -> base.weightKg - (stepKg.takeIf { it > 0 } ?: -base.weightKg * (1 - DROP_FACTOR))
            stepKg > 0 -> (Math.round(raw / stepKg) * stepKg).coerceAtMost(base.weightKg - stepKg).coerceAtLeast(0.0)
            else -> raw
        }
        // Bajar de un peso real a 0 kg no tiene sentido (barra casi vacía); sin peso aún, se añade y se rellena luego
        if (base.weightKg > 0.0 && weight <= 0.0) return@updateExercise we
        val index = we.sets.indexOf(base) + 1
        val drop = WorkoutSet(weightKg = weight, reps = base.reps, durationSec = base.durationSec, type = SetType.DROP)
        we.copy(sets = we.sets.toMutableList().apply { add(index, drop) })
    }

    /**
     * «Copiar a las siguientes»: las series pendientes posteriores del mismo tipo toman la carga
     * de esta (peso, reps, tiempo y distancia). Las hechas no se tocan.
     */
    fun copyToFollowing(workout: Workout, workoutExerciseId: String, setId: String): Workout = updateExercise(workout, workoutExerciseId) { we ->
        val i = we.sets.indexOfFirst { it.id == setId }
        if (i < 0) return@updateExercise we
        val src = we.sets[i]
        we.copy(
            sets = we.sets.mapIndexed { j, s ->
                if (j > i && !s.completed && s.type == src.type) {
                    s.copy(weightKg = src.weightKg, reps = src.reps, repsRight = src.repsRight, durationSec = src.durationSec, distanceM = src.distanceM)
                } else {
                    s
                }
            },
        )
    }

    /** Cuántas series recibirían la carga con [copyToFollowing] (0 = no tiene sentido ofrecerlo). */
    fun followingCount(we: WorkoutExercise, setId: String): Int {
        val i = we.sets.indexOfFirst { it.id == setId }
        if (i < 0) return 0
        return we.sets.drop(i + 1).count { !it.completed && it.type == we.sets[i].type }
    }

    /** Copia de la serie justo debajo (pendiente, sin nota ni horas): repetir una serie suelta. */
    fun duplicateSet(workout: Workout, workoutExerciseId: String, setId: String): Workout = updateExercise(workout, workoutExerciseId) { we ->
        val i = we.sets.indexOfFirst { it.id == setId }
        if (i < 0) return@updateExercise we
        val copy = we.sets[i].asPending()
        we.copy(sets = we.sets.toMutableList().apply { add(i + 1, copy) })
    }

    /**
     * Marca como hechas, con lo que tienen apuntado, las series pendientes del ejercicio que tengan algo
     * (reps, tiempo o distancia). Las vacías se dejan, y un cardio en marcha se cierra con su cronómetro.
     */
    fun completeRemaining(workout: Workout, workoutExerciseId: String, nowEpochMs: Long = System.currentTimeMillis()): Workout =
        updateExercise(workout, workoutExerciseId) { we ->
            we.copy(
                sets = we.sets.map { s ->
                    val started = s.startedAtEpochMs
                    when {
                        s.completed -> s
                        s.isRunning && started != null ->
                            s.copy(durationSec = ((stopwatchEnd(workout, nowEpochMs) - started) / 1000).toInt().coerceAtLeast(1), completed = true, completedAtEpochMs = nowEpochMs)
                        s.hasTarget -> s.copy(completed = true, completedAtEpochMs = nowEpochMs)
                        else -> s
                    }
                },
            )
        }

    /** Series que [completeRemaining] marcaría. */
    fun completableCount(we: WorkoutExercise): Int = we.sets.count { !it.completed && (it.isRunning || it.hasTarget) }

    /**
     * Series de descarga («back-off»): [count] series al [BACK_OFF_FACTOR] de la serie más pesada (las
     * mismas reps), redondeadas al salto del ejercicio, tras la última serie efectiva.
     */
    fun addBackOff(workout: Workout, workoutExerciseId: String, stepKg: Double, count: Int = 2): Workout = updateExercise(workout, workoutExerciseId) { we ->
        val working = we.sets.filter { it.type == SetType.NORMAL || it.type == SetType.FAILURE }
        val top = working.maxByOrNull { it.weightKg }?.takeIf { it.weightKg > 0 } ?: return@updateExercise we
        val raw = top.weightKg * BACK_OFF_FACTOR
        val weight = if (stepKg > 0) (Math.round(raw / stepKg) * stepKg).coerceAtMost(top.weightKg - stepKg).coerceAtLeast(0.0) else raw
        // Con una barra casi vacía el −10 % redondeado daría 0 kg: no tiene sentido
        if (weight <= 0.0) return@updateExercise we
        val at = we.sets.indexOf(working.last()) + 1
        val added = List(count) { WorkoutSet(weightKg = weight, reps = top.reps, repsRight = top.repsRight) }
        we.copy(sets = we.sets.toMutableList().apply { addAll(at, added) })
    }

    /** Lo que se baja el peso en las series de descarga. */
    const val BACK_OFF_FACTOR = 0.9

    /** Lo que se baja el peso en un drop set. */
    const val DROP_FACTOR = 0.8

    /** Añade una serie copiando la última (peso y reps). */
    fun addSet(workout: Workout, workoutExerciseId: String): Workout = updateExercise(workout, workoutExerciseId) { we ->
        // Tras un drop set, otra serie normal con lo de la última efectiva (no otro drop al peso ya bajado)
        val last = we.sets.lastOrNull()?.takeIf { it.type != SetType.DROP } ?: we.sets.lastOrNull { it.type != SetType.DROP } ?: we.sets.lastOrNull()
        we.copy(
            sets = we.sets + WorkoutSet(
                weightKg = last?.weightKg ?: 0.0,
                reps = last?.reps ?: 10,
                durationSec = last?.durationSec ?: 0,
                type = if (last?.type == SetType.WARMUP || last?.type == SetType.DROP) SetType.NORMAL else last?.type ?: SetType.NORMAL,
                // También la distancia y el lado derecho (cardio por distancia y unilaterales)
                distanceM = last?.distanceM ?: 0.0,
                repsRight = last?.repsRight,
            ),
        )
    }

    /** Añade series de aproximación antes de la primera serie de trabajo (sustituye calentamientos pendientes). */
    fun addWarmup(workout: Workout, workoutExerciseId: String, unit: WeightUnit, barKg: Double? = null, loadable: (Double) -> Double = { it }): Workout =
        updateExercise(workout, workoutExerciseId) { we ->
            val working = we.sets.firstOrNull { it.type != SetType.WARMUP }?.weightKg ?: return@updateExercise we
            val warmups = if (barKg != null) WarmupGenerator.generate(working, unit, barKg, loadable) else WarmupGenerator.generate(working, unit, loadable = loadable)
            if (warmups.isEmpty()) return@updateExercise we
            we.copy(sets = we.sets.filter { it.type == SetType.WARMUP && it.completed } + warmups + we.sets.filter { it.type != SetType.WARMUP })
        }

    fun removeSet(workout: Workout, workoutExerciseId: String, setId: String): Workout =
        updateExercise(workout, workoutExerciseId) { we -> we.copy(sets = we.sets.filterNot { it.id == setId }) }
            .let { w ->
                // Hecha alguna vez (también si se desmarcó antes de borrarla): una copia vieja aún marcada no la resucita
                val set = workout.exercises.firstOrNull { it.id == workoutExerciseId }?.sets?.firstOrNull { it.id == setId }
                val known = set != null && (set.completed || set.uncompletedAtEpochMs != null)
                w.copy(deletedIds = w.deletedIds + (setId to if (known) setOf(setId) else emptySet()))
            }

    fun updateSet(workout: Workout, workoutExerciseId: String, setId: String, block: (WorkoutSet) -> WorkoutSet): Workout =
        updateExercise(workout, workoutExerciseId) { we -> we.copy(sets = we.sets.map { if (it.id == setId) block(it).stampEdit(it) else it }) }

    private fun WorkoutSet.logged() = listOf(weightKg, reps, repsRight, durationSec, distanceM)

    /** Marca la hora si cambió lo apuntado (para que la fusión móvil-reloj no pierda esta edición). */
    private fun WorkoutSet.stampEdit(before: WorkoutSet): WorkoutSet =
        if (logged() != before.logged()) {
            copy(editedAtEpochMs = System.currentTimeMillis())
        } else {
            this
        }

    /**
     * Cambia peso y/o reps de una serie y lo propaga a las series siguientes pendientes del mismo tipo
     * que aún tenían el valor antiguo (autocompletar: cambias la primera y se ajustan las demás).
     */
    fun updateSetPropagating(workout: Workout, workoutExerciseId: String, setId: String, weightKg: Double? = null, reps: Int? = null): Workout =
        updateExercise(workout, workoutExerciseId) { we ->
            val i = we.sets.indexOfFirst { it.id == setId }
            if (i < 0) return@updateExercise we
            val old = we.sets[i]
            we.copy(
                sets = we.sets.mapIndexed { j, s ->
                    when {
                        j == i -> s.copy(weightKg = weightKg ?: s.weightKg, reps = reps ?: s.reps).stampEdit(s)
                        j > i && !s.completed && s.type == old.type -> s.copy(
                            weightKg = if (weightKg != null && s.weightKg == old.weightKg) weightKg else s.weightKg,
                            reps = if (reps != null && s.reps == old.reps) reps else s.reps,
                        ).stampEdit(s)
                        else -> s
                    }
                },
            )
        }

    /** Suma [deltaKg] al peso de la serie (botones ±); en ejercicios de carga no baja de 0. */
    fun stepWeight(workout: Workout, workoutExerciseId: String, setId: String, deltaKg: Double, allowNegative: Boolean = false): Workout =
        updateSet(workout, workoutExerciseId, setId) { s ->
            val v = Math.round((s.weightKg + deltaKg) * 1000) / 1000.0
            s.copy(weightKg = if (allowNegative) v else v.coerceAtLeast(0.0))
        }

    fun stepReps(workout: Workout, workoutExerciseId: String, setId: String, delta: Int): Workout =
        updateSet(workout, workoutExerciseId, setId) { it.copy(reps = (it.reps + delta).coerceAtLeast(0)) }

    /** Edición de un entreno ya terminado: quita ejercicios que se quedan sin series. */
    fun cleanupFinished(workout: Workout): Workout = workout.copy(exercises = workout.exercises.filter { it.sets.isNotEmpty() })

    fun toggleSetCompleted(workout: Workout, workoutExerciseId: String, setId: String, nowEpochMs: Long = System.currentTimeMillis()): Workout =
        updateSet(workout, workoutExerciseId, setId) {
            val started = it.startedAtEpochMs
            if (it.isRunning && started != null) {
                // Marcar un cardio en marcha lo termina con el tiempo del cronómetro
                it.copy(durationSec = ((stopwatchEnd(workout, nowEpochMs) - started) / 1000).toInt().coerceAtLeast(1), completed = true, completedAtEpochMs = nowEpochMs)
            } else {
                it.copy(
                    completed = !it.completed,
                    completedAtEpochMs = if (it.completed) null else nowEpochMs,
                    uncompletedAtEpochMs = if (it.completed) nowEpochMs else it.uncompletedAtEpochMs,
                    // Desmarcar un cardio ya terminado no vuelve a poner en marcha su cronómetro
                    startedAtEpochMs = if (it.completed) null else it.startedAtEpochMs,
                )
            }
        }

    // --- Cronómetro de cardio ------------------------------------------------------------------

    /** Arranca el cronómetro de una serie de cardio (solo uno a la vez: los demás se paran sin guardar). */
    fun startCardio(workout: Workout, workoutExerciseId: String, setId: String, nowEpochMs: Long = System.currentTimeMillis()): Workout =
        workout.copy(
            exercises = workout.exercises.map { we ->
                we.copy(
                    sets = we.sets.map { s ->
                        when {
                            we.id == workoutExerciseId && s.id == setId -> s.copy(startedAtEpochMs = nowEpochMs, completed = false, completedAtEpochMs = null)
                            s.isRunning -> s.copy(startedAtEpochMs = null)
                            else -> s
                        }
                    },
                )
            },
            updatedAtEpochMs = nowEpochMs,
        )

    /** Para el cronómetro: la serie queda hecha con el tiempo medido. */
    fun finishCardio(workout: Workout, workoutExerciseId: String, setId: String, nowEpochMs: Long = System.currentTimeMillis()): Workout =
        if (findSet(workout, workoutExerciseId, setId)?.isRunning == true) toggleSetCompleted(workout, workoutExerciseId, setId, nowEpochMs) else workout

    private fun findSet(workout: Workout, workoutExerciseId: String, setId: String): WorkoutSet? =
        workout.exercises.firstOrNull { it.id == workoutExerciseId }?.sets?.firstOrNull { it.id == setId }

    /**
     * Vuelve a dejar pendiente una serie hecha (deshacer). En el cardio se quita también la hora de
     * arranque: si no, el cronómetro volvería a correr desde el principio y falsearía la duración.
     */
    fun uncompleteSet(workout: Workout, workoutExerciseId: String, setId: String, nowEpochMs: Long = System.currentTimeMillis()): Workout =
        updateSet(workout, workoutExerciseId, setId) { it.copy(completed = false, completedAtEpochMs = null, startedAtEpochMs = null, uncompletedAtEpochMs = nowEpochMs) }

    /** Descarta el cronómetro sin completar la serie. */
    fun cancelCardio(workout: Workout, workoutExerciseId: String, setId: String): Workout =
        updateSet(workout, workoutExerciseId, setId) { it.copy(startedAtEpochMs = null) }

    /** El bloque de cardio en marcha, si hay uno. */
    fun runningCardio(workout: Workout): Pair<WorkoutExercise, WorkoutSet>? =
        workout.exercises.firstNotNullOfOrNull { we -> we.sets.firstOrNull { it.isRunning }?.let { we to it } }

    /** Cicla Normal → Calentamiento → Drop → Fallo → Normal. */
    fun cycleSetType(workout: Workout, workoutExerciseId: String, setId: String): Workout =
        updateSet(workout, workoutExerciseId, setId) {
            val next = when (it.type) {
                SetType.NORMAL -> SetType.WARMUP
                SetType.WARMUP -> SetType.DROP
                SetType.DROP -> SetType.FAILURE
                SetType.FAILURE -> SetType.NORMAL
                else -> SetType.NORMAL
            }
            it.copy(type = next)
        }

    // --- Superseries ------------------------------------------------------------------------

    /** Une el ejercicio con el siguiente en una superserie (o lo añade a la del anterior). */
    fun linkWithNext(workout: Workout, workoutExerciseId: String): Workout {
        val i = workout.exercises.indexOfFirst { it.id == workoutExerciseId }
        if (i < 0 || i >= workout.exercises.lastIndex) return workout
        val a = workout.exercises[i]
        val b = workout.exercises[i + 1]
        val group = a.supersetId ?: b.supersetId ?: com.bestrong.core.util.newId()
        val oldB = b.supersetId
        return workout.copy(
            exercises = workout.exercises.map {
                when {
                    it.id == a.id || it.id == b.id -> it.copy(supersetId = group)
                    oldB != null && it.supersetId == oldB -> it.copy(supersetId = group)
                    else -> it
                }
            },
        )
    }

    /** Saca el ejercicio de su superserie; si queda uno solo en el grupo, el grupo desaparece. */
    fun unlinkSuperset(workout: Workout, workoutExerciseId: String): Workout {
        val group = workout.exercises.firstOrNull { it.id == workoutExerciseId }?.supersetId ?: return workout
        val cleared = workout.exercises.map { if (it.id == workoutExerciseId) it.copy(supersetId = null) else it }
        // Si sale uno del medio (A-B-C sin B) quedan dos tramos: cada uno es su propia superserie
        // y el que se queda solo deja de serlo
        val runs = mutableListOf<MutableList<Int>>()
        cleared.forEachIndexed { i, we ->
            if (we.supersetId != group) return@forEachIndexed
            if (runs.lastOrNull()?.last() == i - 1) runs.last().add(i) else runs.add(mutableListOf(i))
        }
        val newGroup = runs.withIndex().flatMap { (n, run) ->
            val id = when {
                run.size <= 1 -> null
                n == 0 -> group
                else -> com.bestrong.core.util.newId()
            }
            run.map { it to id }
        }.toMap()
        return workout.copy(exercises = cleared.mapIndexed { i, we -> if (i in newGroup) we.copy(supersetId = newGroup[i]) else we })
    }

    /** Índices de los ejercicios de la superserie de [index] (solo él mismo si no tiene). */
    fun supersetGroup(workout: Workout, index: Int): List<Int> {
        val group = workout.exercises.getOrNull(index)?.supersetId ?: return listOf(index)
        return workout.exercises.indices.filter { workout.exercises[it].supersetId == group }
    }

    /**
     * Qué hacer tras completar una serie del ejercicio [index]:
     * - en superserie, pasar al siguiente ejercicio del grupo con series pendientes sin descanso;
     * - al cerrar la ronda (o fuera de superserie), descansar el tiempo del ejercicio.
     * Devuelve (índice del siguiente ejercicio o null si se terminó todo, segundos de descanso).
     */
    /** Descanso máximo tras una serie de calentamiento. */
    const val WARMUP_REST_SECONDS = 60

    fun afterSetCompleted(workout: Workout, index: Int, warmupRestSeconds: Int = WARMUP_REST_SECONDS): Pair<Int?, Int> {
        val group = supersetGroup(workout, index)
        val current = workout.exercises.getOrNull(index) ?: return null to 0
        if (group.size > 1) {
            supersetNext(workout, group, index, warmupRestSeconds)?.let { return it }
        } else if (current.sets.any { !it.completed }) {
            // Tras una serie de aproximación basta un descanso corto (no los 3 min de la serie efectiva)
            val justDone = current.sets.filter { it.completed }.maxByOrNull { it.completedAtEpochMs ?: 0L }
            val rest = when {
                // Un drop set se hace seguido, sin descanso: solo el tiempo de quitar discos
                nextIn(current)?.type == SetType.DROP -> 0
                justDone?.type == SetType.WARMUP -> current.restSeconds.coerceAtMost(warmupRestSeconds)
                else -> current.restSeconds
            }
            return index to rest
        }
        val next = nextPendingSet(workout)?.first
        return next to if (next == null) 0 else current.restSeconds
    }

    /** Series que cuentan como rondas de una superserie (ni calentamientos ni drop sets). */
    private fun roundSets(we: WorkoutExercise) = we.sets.count { it.completed && it.type != SetType.WARMUP && it.type != SetType.DROP }

    /** Descanso para seguir en el mismo ejercicio: tras un calentamiento (corto) o antes de un drop set (ninguno). */
    private fun stayOn(current: WorkoutExercise, justDone: WorkoutSet?, warmupRestSeconds: Int): Int? {
        val pendingHere = nextIn(current)
        return when {
            justDone?.type == SetType.WARMUP && pendingHere != null -> current.restSeconds.coerceAtMost(warmupRestSeconds)
            pendingHere?.type == SetType.DROP -> 0
            else -> null
        }
    }

    /** (tiempo de la serie, descanso tras ella) para [estimatedRemainingSeconds], como lo hará [afterSetCompleted]. */
    private fun pendingCost(workout: Workout, i: Int, k: Int, set: WorkoutSet, secondsPerSet: Int, clock: Long, warmupRestSeconds: Int): Pair<Int, Int> {
        val we = workout.exercises[i]
        val group = supersetGroup(workout, i)
        val warm = set.type == SetType.WARMUP
        // La ronda se cuenta con las series efectivas (un calentamiento no la descuadra; un drop set va con la suya)
        val round = (we.sets.take(k + 1).count(::isRoundSet) - 1).coerceAtLeast(0)
        // Se descansa al cerrar la ronda (ningún ejercicio posterior del grupo la tiene pendiente) o tras un calentamiento
        val closesRound = warm || group.filter { it > i }.none { j -> workout.exercises[j].sets.filter(::isRoundSet).getOrNull(round)?.completed == false }
        // Cronómetro en marcha: solo lo que le queda
        val left = set.startedAtEpochMs?.let { (set.durationSec - ((clock - it) / 1000).toInt()).coerceAtLeast(0) } ?: set.durationSec
        // Antes de un drop set no se descansa, y tras un calentamiento basta el descanso corto
        val nextIsDrop = we.sets.drop(k + 1).firstOrNull { !it.completed }?.type == SetType.DROP
        val rest = if (warm) we.restSeconds.coerceAtMost(warmupRestSeconds) else we.restSeconds
        return maxOf(if (set.isRunning) 0 else secondsPerSet, left) to if (closesRound && !nextIsDrop) rest else 0
    }

    private fun isRoundSet(s: WorkoutSet) = s.type != SetType.WARMUP && s.type != SetType.DROP

    /** [afterSetCompleted] dentro de una superserie: (siguiente, descanso), o null si el grupo ya está hecho. */
    private fun supersetNext(workout: Workout, group: List<Int>, index: Int, warmupRestSeconds: Int): Pair<Int, Int>? {
        val current = workout.exercises[index]
        val pos = group.indexOf(index)
        // Tras un calentamiento se sigue con este ejercicio (descanso corto): las rondas son de series efectivas
        val justDone = current.sets.filter { it.completed }.maxByOrNull { it.completedAtEpochMs ?: 0L }
        // y un drop set va justo detrás, sin descanso (como fuera de superserie) y no cuenta como ronda
        stayOn(current, justDone, warmupRestSeconds)?.let { return index to it }
        val doneHere = roundSets(current)
        // Siguiente del grupo que aún no ha hecho la serie de esta ronda
        // En círculo: empezar la ronda por el segundo del grupo lleva al primero sin descanso
        val nextInRound = (group.drop(pos + 1) + group.take(pos)).firstOrNull { i ->
            val ex = workout.exercises[i]
            roundSets(ex) < doneHere && ex.sets.any { !it.completed }
        }
        return nextInRound?.let { it to 0 }
            ?: group.firstOrNull { i -> workout.exercises[i].sets.any { !it.completed } }?.let { it to workout.exercises[group.last()].restSeconds }
    }

    /** Siguiente serie pendiente: (índice de ejercicio, serie) o null si está todo hecho. */
    /**
     * La serie que toca ahora, siguiendo el orden del entreno (superseries y ejercicios hechos fuera de orden): la
     * siguiente tras la última marcada según [afterSetCompleted]; sin nada marcado, la primera pendiente de la lista.
     * La usan el botón de la notificación, las teclas de volumen, el modo una mano y el «siguiente» del descanso.
     */
    fun upcomingSet(workout: Workout): Pair<Int, WorkoutSet>? {
        val lastDone = workout.exercises.withIndex()
            .mapNotNull { (i, we) -> we.sets.filter { it.completed }.maxOfOrNull { it.completedAtEpochMs ?: 0L }?.let { i to it } }
            .maxByOrNull { it.second }?.first
        val next = lastDone?.let { afterSetCompleted(workout, it).first }
        return next?.let { i -> workout.exercises.getOrNull(i)?.let(::nextIn)?.let { i to it } } ?: nextPendingSet(workout)
    }

    /**
     * La siguiente serie pendiente de [we]: la de después de la última hecha (una aproximación que se saltó no vuelve
     * a salir como «siguiente» tras la primera efectiva); si no queda ninguna después, la primera pendiente.
     */
    private fun nextIn(we: WorkoutExercise): WorkoutSet? {
        val last = we.sets.withIndex().filter { it.value.completed }.maxByOrNull { it.value.completedAtEpochMs ?: 0L }?.index ?: -1
        return we.sets.drop(last + 1).firstOrNull { !it.completed } ?: we.sets.firstOrNull { !it.completed }
    }

    /**
     * La serie de [previous] (la última vez) que corresponde a la [index] de [sets]: calentamientos con calentamientos y
     * efectivas con efectivas (si no, con un calentamiento de menos hoy, la primera efectiva se compara con uno).
     */
    fun previousMatch(sets: List<WorkoutSet>, index: Int, previous: List<WorkoutSet>): WorkoutSet? {
        val set = sets.getOrNull(index) ?: return null
        val kind = matchKind(set.type)
        val sameKind = sets.take(index).count { matchKind(it.type) == kind }
        return previous.filter { matchKind(it.type) == kind }.getOrNull(sameKind)
    }

    /** La última serie normal hecha de un ejercicio de peso y reps en todo el entreno (para ponerle el RPE). */
    fun lastCompletedNormal(workout: Workout): Pair<WorkoutExercise, WorkoutSet>? =
        workout.exercises.filter { it.exercise.tracking == TrackingType.WEIGHT_REPS }
            .flatMap { e -> e.sets.filter { it.completed && it.type == SetType.NORMAL }.map { e to it } }
            .maxByOrNull { it.second.completedAtEpochMs ?: 0L }

    fun nextPendingSet(workout: Workout): Pair<Int, WorkoutSet>? {
        workout.exercises.forEachIndexed { i, we ->
            we.sets.firstOrNull { !it.completed }?.let { return i to it }
        }
        return null
    }

    /**
     * Termina el entrenamiento: descarta las series no completadas y los ejercicios vacíos.
     */
    /**
     * El mismo entreno, serie a serie, en otro día ([startMs]–[endMs]): ids nuevos, horas de las series movidas
     * y sin lo medido aquel día (pulso, calorías, valoración).
     */
    fun copyToDay(workout: Workout, startMs: Long, endMs: Long, nowEpochMs: Long, onlyExercises: Set<String>? = null): Workout {
        val shift = startMs - workout.startedAtEpochMs
        return workout.copy(
            id = com.bestrong.core.util.newId(),
            startedAtEpochMs = startMs,
            finishedAtEpochMs = endMs,
            updatedAtEpochMs = nowEpochMs,
            // El tiempo elegido ya es el activo: sin las pausas de aquel día
            pausedAtEpochMs = null,
            pausedTotalMs = 0,
            // Una copia no es otro día del programa (no adelanta su siguiente sesión) ni se hizo con el reloj
            routineId = workout.routineId?.takeUnless { it.startsWith(com.bestrong.core.training.Periodization.ROUTINE_PREFIX) },
            source = WorkoutSource.PHONE,
            // Sin uno de los dos de una superserie, el otro queda suelto (no una «superserie» de uno)
            exercises = normalizedSupersets(
                workout.exercises.filter { onlyExercises == null || it.id in onlyExercises }.map { we ->
                    we.copy(
                        id = com.bestrong.core.util.newId(),
                        sets = we.sets.map { s ->
                            s.copy(
                                id = com.bestrong.core.util.newId(),
                                completedAtEpochMs = s.completedAtEpochMs?.let { (it + shift).coerceIn(startMs, endMs) },
                                startedAtEpochMs = s.startedAtEpochMs?.let { (it + shift).coerceIn(startMs, endMs) },
                            )
                        },
                    )
                },
            ),
            avgHeartRate = null,
            maxHeartRate = null,
            calories = null,
            activeCalories = null,
            caloriesSource = null,
            heartRateSamples = emptyList(),
            rating = null,
        )
    }

    fun finish(workout: Workout, nowEpochMs: Long): Workout {
        // Primero se cierra la pausa (el cronómetro no la cuenta); un cardio en marcha cuenta como hecho hasta ahora
        val resumed = resume(workout, nowEpochMs)
        val stopped = runningCardio(resumed)?.let { (we, set) -> finishCardio(resumed, we.id, set.id, nowEpochMs) } ?: resumed
        return stopped.copy(
            finishedAtEpochMs = nowEpochMs,
            // Lo último que pasó: al fusionarse con una copia de otro dispositivo, gana el terminado
            updatedAtEpochMs = maxOf(workout.updatedAtEpochMs, nowEpochMs),
            exercises = stopped.exercises
                .map { we ->
                    val planned = we.sets.count { it.type != SetType.WARMUP }
                    val done = we.completedSets.count { it.type != SetType.WARMUP }
                    we.copy(sets = we.completedSets, plannedSets = planned.takeIf { it > done } ?: we.plannedSets)
                }
                .filter { it.sets.isNotEmpty() },
        )
    }
}
