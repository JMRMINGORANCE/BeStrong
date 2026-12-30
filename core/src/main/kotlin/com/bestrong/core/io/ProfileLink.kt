package com.bestrong.core.io

import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.Routine
import com.bestrong.core.model.SetType
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.stats.Strength
import com.bestrong.core.stats.WorkoutStats
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Una serie hecha en un entreno compartido: peso, reps, segundos (planchas, cardio) y tipo. */
@Serializable
data class SharedSet(
    @SerialName("w") val weightKg: Double = 0.0,
    @SerialName("r") val reps: Int = 0,
    @SerialName("s") val durationSec: Int = 0,
    @SerialName("t") val type: SetType = SetType.NORMAL,
)

/**
 * Un ejercicio de un entreno compartido. Los de la biblioteca van solo con su id; los propios llevan además su nombre,
 * tipo y músculo para que el otro móvil pueda enseñarlos y copiarlos.
 */
@Serializable
data class SharedExercise(
    @SerialName("i") val id: String,
    @SerialName("s") val sets: List<SharedSet> = emptyList(),
    @SerialName("n") val name: String? = null,
    @SerialName("k") val tracking: TrackingType? = null,
    @SerialName("m") val muscle: MuscleGroup? = null,
) {
    /** El ejercicio de la biblioteca o, si es propio del amigo, uno con su nombre. */
    fun exercise(): Exercise = ExerciseLibrary.byId(id) ?: Exercise(
        id = id,
        name = name ?: id,
        primaryMuscle = muscle ?: MuscleGroup.FULL_BODY,
        tracking = tracking ?: TrackingType.WEIGHT_REPS,
        isCustom = true,
    )
}

/** Un entreno terminado del perfil compartido: nombre, día, duración y lo hecho. */
@Serializable
data class SharedWorkout(
    @SerialName("n") val name: String,
    /** Día del entreno (días desde 1970-01-01). */
    @SerialName("d") val epochDay: Long,
    @SerialName("t") val durationSec: Long = 0,
    @SerialName("e") val exercises: List<SharedExercise> = emptyList(),
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)
    val setCount: Int get() = exercises.sumOf { it.sets.size }
    val volumeKg: Double get() = exercises.sumOf { e -> e.sets.filter { it.type != SetType.WARMUP }.sumOf { it.weightKg.coerceAtLeast(0.0) * it.reps } }

    /** Como entreno terminado (con sus series hechas), para copiarlo como rutina o repetirlo. */
    fun toWorkout(zone: ZoneId = ZoneId.systemDefault()): Workout {
        val start = date.atTime(NOON, 0).atZone(zone).toInstant().toEpochMilli()
        return Workout(
            name = name,
            startedAtEpochMs = start,
            finishedAtEpochMs = start + durationSec * 1000,
            exercises = exercises.map { e ->
                WorkoutExercise(
                    exercise = e.exercise(),
                    sets = e.sets.map { WorkoutSet(weightKg = it.weightKg, reps = it.reps, durationSec = it.durationSec, type = it.type, completed = true) },
                )
            },
        )
    }

    /** Rutina nueva con los ejercicios y series de este entreno. */
    fun toRoutine(): Routine = Routine.fromWorkout(toWorkout())

    private companion object {
        const val NOON = 12
    }
}

/** Totales del perfil: entrenos terminados, volumen total y racha de semanas. */
@Serializable
data class SharedTotals(
    @SerialName("w") val workouts: Int = 0,
    @SerialName("v") val volumeKg: Double = 0.0,
    @SerialName("s") val streakWeeks: Int = 0,
)

/** Una semana del perfil (de lunes a domingo): entrenos terminados y volumen, para comparar sin enviar cada entreno. */
@Serializable
data class SharedWeek(
    /** Lunes de la semana (días desde 1970-01-01). */
    @SerialName("d") val mondayEpochDay: Long,
    @SerialName("s") val sessions: Int = 0,
    @SerialName("v") val volumeKg: Double = 0.0,
)

/**
 * Lo que se comparte de un perfil por enlace o QR, sin servidor: nombre, desde cuándo entrena, rango, totales, mejor
 * 1RM estimado de los básicos y los últimos entrenos.
 */
@Serializable
data class SharedProfile(
    @SerialName("v") val version: Int = ProfileLink.VERSION,
    /** Id al azar de quien comparte (el mismo siempre): un enlace más nuevo de la misma persona actualiza su perfil. */
    @SerialName("i") val id: String = "",
    @SerialName("n") val name: String,
    /** Cuándo se generó el enlace (ms): si llega uno más viejo, no pisa al que ya hay. */
    @SerialName("a") val createdAtEpochMs: Long = 0,
    @SerialName("m") val memberSinceEpochDay: Long? = null,
    /** Id del rango por levantamientos (lo rellena la función de rangos); null = sin rango. */
    @SerialName("k") val rankId: String? = null,
    @SerialName("t") val totals: SharedTotals = SharedTotals(),
    /** Mejor 1RM estimado (kg) de cada básico con barra que ha hecho, por id de ejercicio. */
    @SerialName("r") val records: Map<String, Double> = emptyMap(),
    /** Los últimos entrenos terminados, el más reciente primero. */
    @SerialName("w") val recent: List<SharedWorkout> = emptyList(),
    /**
     * Las últimas [ProfileLink.WEEKS] semanas (la del enlace primero), para comparar y retarse; vacío en enlaces de
     * versiones anteriores (entonces se cuenta con [recent]).
     */
    @SerialName("p") val weeks: List<SharedWeek> = emptyList(),
) {
    val memberSince: LocalDate? get() = memberSinceEpochDay?.let(LocalDate::ofEpochDay)
}

/**
 * Perfil compartido como enlace o QR: JSON compacto, comprimido (Deflate) y en Base64 URL-safe dentro de
 * «bestrong://profile?d=…», como [RoutineLink]. Cabe en un QR: si no, se quitan los entrenos más viejos y series.
 */
object ProfileLink {
    const val VERSION = 1
    const val SCHEME = RoutineLink.SCHEME
    const val HOST = "profile"
    const val PARAM = "d"

    /** Últimos entrenos que se comparten. */
    const val RECENT = 5

    /** Semanas de resumen que viajan en el enlace (la actual y las cuatro anteriores). */
    const val WEEKS = 5

    /** Largo máximo del enlace: un QR versión 40 con corrección media admite 2331 bytes; con margen. */
    const val MAX_LINK_CHARS = 2_200
    private const val MAX_JSON_BYTES = 64 * 1024
    private const val MAX_NAME = 40
    private const val MAX_EXERCISES = 15
    private const val MAX_SETS = 10

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
        coerceInputValues = true
    }

    /** Arma el perfil a partir del historial (solo entrenos terminados). */
    fun build(
        id: String,
        name: String,
        history: List<Workout>,
        nowEpochMs: Long,
        zone: ZoneId,
        memberSinceEpochMs: Long? = null,
        rankId: String? = null,
    ): SharedProfile {
        val done = history.filter { it.isFinished }.sortedByDescending { it.startedAtEpochMs }
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zone).toLocalDate()
        val best = Strength.bestOneRepMax(done)
        val since = listOfNotNull(memberSinceEpochMs, done.lastOrNull()?.startedAtEpochMs).minOrNull()
        return SharedProfile(
            id = id,
            name = name.trim().take(MAX_NAME),
            createdAtEpochMs = nowEpochMs,
            memberSinceEpochDay = since?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toEpochDay() },
            rankId = rankId,
            totals = SharedTotals(done.size, round1(done.sumOf { it.totalVolume }), WorkoutStats.weeklyStreak(done, today, zone)),
            records = Strength.STANDARD_LIFTS.mapNotNull { lift -> best[lift]?.takeIf { it > 0 }?.let { lift to round1(it) } }.toMap(),
            recent = done.take(RECENT).map { shared(it, zone) }.filter { it.exercises.isNotEmpty() },
            weeks = weeks(done, today, zone),
        )
    }

    /** Entrenos y volumen de la semana de [today] y las [WEEKS] − 1 anteriores. */
    private fun weeks(done: List<Workout>, today: LocalDate, zone: ZoneId): List<SharedWeek> {
        val monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val byWeek = done.groupBy { w ->
            Instant.ofEpochMilli(w.startedAtEpochMs).atZone(zone).toLocalDate().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        }
        return (0 until WEEKS).map { i ->
            val m = monday.minusWeeks(i.toLong())
            val list = byWeek[m].orEmpty()
            SharedWeek(m.toEpochDay(), list.size, round1(list.sumOf { it.totalVolume }))
        }
    }

    private fun shared(w: Workout, zone: ZoneId) = SharedWorkout(
        name = w.name.take(MAX_NAME),
        epochDay = Instant.ofEpochMilli(w.startedAtEpochMs).atZone(zone).toLocalDate().toEpochDay(),
        durationSec = w.durationSeconds(),
        exercises = w.exercises.mapNotNull { we ->
            val sets = we.completedSets.take(MAX_SETS).map { SharedSet(round1(it.weightKg), it.totalReps, it.durationSec, it.type) }
            if (sets.isEmpty()) return@mapNotNull null
            val custom = ExerciseLibrary.byId(we.exercise.id) == null
            SharedExercise(
                id = we.exercise.id,
                sets = sets,
                name = we.exercise.name.take(MAX_NAME).takeIf { custom },
                tracking = we.exercise.tracking.takeIf { custom },
                muscle = we.exercise.primaryMuscle.takeIf { custom },
            )
        }.take(MAX_EXERCISES),
    )

    private fun round1(v: Double) = kotlin.math.round(v * 10) / 10

    /** El enlace del perfil, recortado hasta que quepa en [MAX_LINK_CHARS] (ver [fit]). */
    fun encode(profile: SharedProfile): String = raw(fit(profile))

    /**
     * El perfil que cabe en un QR: se quitan primero los entrenos más viejos y, si con uno solo aún no cabe, sus últimos
     * ejercicios y series; en el peor caso se comparte sin entrenos.
     */
    fun fit(profile: SharedProfile): SharedProfile {
        var p = profile
        while (raw(p).length > MAX_LINK_CHARS) {
            p = shrink(p) ?: return p
        }
        return p
    }

    /** Un paso más pequeño del perfil, o null si ya no se puede quitar nada. */
    private fun shrink(p: SharedProfile): SharedProfile? {
        val last = p.recent.lastOrNull()
        val lastExercise = last?.exercises?.lastOrNull()
        return when {
            last == null -> p.records.takeIf { it.isNotEmpty() }?.let { p.copy(records = emptyMap()) }
            p.recent.size > 1 -> p.copy(recent = p.recent.dropLast(1))
            lastExercise != null && lastExercise.sets.size > 1 ->
                p.copy(recent = listOf(last.copy(exercises = last.exercises.dropLast(1) + lastExercise.copy(sets = lastExercise.sets.dropLast(1)))))
            last.exercises.size > 1 -> p.copy(recent = listOf(last.copy(exercises = last.exercises.dropLast(1))))
            else -> p.copy(recent = emptyList())
        }
    }

    private fun raw(profile: SharedProfile): String {
        val bytes = json.encodeToString(SharedProfile.serializer(), profile).encodeToByteArray()
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(bytes)
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) out.write(buf, 0, deflater.deflate(buf))
        deflater.end()
        return "$SCHEME://$HOST?$PARAM=" + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    /** Si el texto es un enlace de perfil (para distinguirlo de uno de rutina al escanear o pegar). */
    fun isProfileLink(text: String): Boolean = text.trim().startsWith("$SCHEME://$HOST?")

    /** Lee el enlace (o solo su parámetro «d»); null si está cortado, dañado o es de una versión que esta no entiende. */
    fun decode(linkOrData: String): SharedProfile? = runCatching {
        val data = linkOrData.trim().substringAfter("$PARAM=", linkOrData.trim()).substringBefore('&')
        // Enlaces de cualquier web: se limitan tamaño y descompresión (evita «bombas zip»)
        require(data.isNotEmpty() && data.length <= MAX_LINK_CHARS * 2)
        val bytes = Base64.getUrlDecoder().decode(data)
        val inflater = Inflater()
        val out = ByteArrayOutputStream()
        try {
            inflater.setInput(bytes)
            val buf = ByteArray(1024)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                out.write(buf, 0, n)
                require(out.size() <= MAX_JSON_BYTES)
            }
            require(inflater.finished())
        } finally {
            inflater.end()
        }
        json.decodeFromString(SharedProfile.serializer(), out.toByteArray().decodeToString()).also { p ->
            require(p.version == VERSION && p.name.isNotBlank())
            require(p.weeks.size <= WEEKS * 2)
            require(p.recent.size <= RECENT * 2 && p.recent.all { w -> w.exercises.size <= MAX_EXERCISES * 2 && w.exercises.all { it.sets.size <= MAX_SETS * 3 } })
        }
    }.getOrNull()

    /** El perfil como texto JSON (para guardar los de los amigos en el móvil). */
    fun toJson(profile: SharedProfile): String = json.encodeToString(SharedProfile.serializer(), profile)

    fun fromJson(text: String): SharedProfile? = runCatching { json.decodeFromString(SharedProfile.serializer(), text) }.getOrNull()
}
