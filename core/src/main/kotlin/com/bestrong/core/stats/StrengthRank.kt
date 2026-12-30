package com.bestrong.core.stats

import com.bestrong.core.model.Workout
import kotlin.math.floor

/** Rango de fuerza, de menos a más. Los nombres son estables: van en los enlaces para compartir el perfil. */
enum class Rank {
    HIERRO,
    BRONCE,
    PLATA,
    ORO,
    PLATINO,
    DIAMANTE,
    ELITE,
    ;

    /** El rango siguiente (null en Élite). */
    val next: Rank? get() = entries.getOrNull(ordinal + 1)

    companion object {
        /** El rango de un id compartido («ORO»), sin distinguir mayúsculas; null si no existe. */
        fun fromId(id: String?): Rank? = entries.firstOrNull { it.name.equals(id, ignoreCase = true) }
    }
}

/**
 * Rango de un básico: [progress] (0..1) es lo andado hacia el rango siguiente y [kgToNext] los kg de 1RM que faltan
 * (null en Élite).
 */
data class LiftRank(
    val liftId: String,
    val oneRepMaxKg: Double,
    val rank: Rank,
    val progress: Double,
    val kgToNext: Double?,
) {
    /** Puntuación continua: índice del rango más lo avanzado hacia el siguiente (Élite = 6). */
    val score: Double get() = if (rank.next == null) rank.ordinal.toDouble() else rank.ordinal + progress
}

/** Rango global: la media de las puntuaciones de los básicos con datos, redondeada hacia abajo. */
data class StrengthRankSummary(
    val overall: Rank,
    /** Avance (0..1) del rango global hacia el siguiente; 1 en Élite. */
    val progress: Double,
    val lifts: List<LiftRank>,
) {
    /** El básico más cerca de subir de rango (el de más avance que aún no es Élite); null si todos son Élite. */
    val closest: LiftRank? get() = lifts.filter { it.kgToNext != null }.maxByOrNull { it.progress }
}

/**
 * Una subida de rango al terminar un entreno: la global ([liftId] null) o la de un básico. [progress] y [kgToNext] son
 * los del rango nuevo (lo que falta para el siguiente; [kgToNext] null en Élite o en la global) y [oneRepMaxKg] el 1RM
 * estimado del básico (null en la global).
 */
data class RankUp(
    val liftId: String?,
    val from: Rank,
    val to: Rank,
    val progress: Double,
    val oneRepMaxKg: Double? = null,
    val kgToNext: Double? = null,
) {
    val isOverall: Boolean get() = liftId == null
}

object StrengthRank {
    /**
     * Estándares de fuerza aproximados de población (1RM ÷ peso corporal, hombres) para entrar en Bronce, Plata,
     * Oro, Platino, Diamante y Élite; por debajo del primero, Hierro. Son orientativos: no salen de un estudio
     * concreto sino de tablas habituales de niveles (principiante → élite) redondeadas. En mujeres se multiplican
     * por [FEMALE_FACTOR]; sin sexo conocido se usa la media de ambos.
     */
    private val MALE_STANDARDS: Map<String, List<Double>> = mapOf(
        "squat" to listOf(0.75, 1.0, 1.5, 2.0, 2.5, 3.0),
        "bench_press" to listOf(0.5, 0.75, 1.0, 1.5, 1.75, 2.0),
        "deadlift" to listOf(1.0, 1.25, 1.75, 2.25, 2.75, 3.25),
        "overhead_press" to listOf(0.35, 0.5, 0.7, 0.9, 1.1, 1.3),
        "barbell_row" to listOf(0.4, 0.6, 0.85, 1.1, 1.35, 1.6),
    )

    /** Factor de los estándares femeninos frente a los masculinos, por básico. */
    private val FEMALE_FACTOR: Map<String, Double> = mapOf(
        "squat" to 0.7,
        "deadlift" to 0.7,
        "bench_press" to 0.6,
        "overhead_press" to 0.6,
        "barbell_row" to 0.6,
    )

    /** Básicos con estándar, en el orden en que se muestran. */
    val LIFTS: List<String> = Strength.STANDARD_LIFTS.filter { it in MALE_STANDARDS }

    /** Umbrales (múltiplos del peso corporal) de Bronce a Élite de [liftId]; null si no es un básico con estándar. */
    fun thresholds(liftId: String, sex: Sex?): List<Double>? {
        val male = MALE_STANDARDS[liftId] ?: return null
        val female = FEMALE_FACTOR.getValue(liftId)
        val factor = when (sex) {
            Sex.MALE -> 1.0
            Sex.FEMALE -> female
            null -> (1.0 + female) / 2
        }
        return male.map { it * factor }
    }

    /** Rango de un básico con su mejor 1RM estimado; null si no hay estándar, 1RM o peso corporal. */
    fun liftRank(liftId: String, oneRepMaxKg: Double, bodyWeightKg: Double, sex: Sex?): LiftRank? {
        val limits = thresholds(liftId, sex)?.takeIf { oneRepMaxKg > 0 && bodyWeightKg > 0 } ?: return null
        val ratio = oneRepMaxKg / bodyWeightKg
        val reached = limits.count { ratio >= it }
        val rank = Rank.entries[reached]
        val to = limits.getOrNull(reached)
        return if (to == null) {
            LiftRank(liftId, oneRepMaxKg, rank, 1.0, null)
        } else {
            val from = if (reached == 0) 0.0 else limits[reached - 1]
            val progress = ((ratio - from) / (to - from)).coerceIn(0.0, 1.0)
            LiftRank(liftId, oneRepMaxKg, rank, progress, (to * bodyWeightKg - oneRepMaxKg).coerceAtLeast(0.0))
        }
    }

    /** Rango global a partir de los mejores 1RM por ejercicio; null sin peso corporal o sin ningún básico. */
    fun summary(bestOneRepMax: Map<String, Double>, bodyWeightKg: Double?, sex: Sex?): StrengthRankSummary? {
        val bw = bodyWeightKg?.takeIf { it > 0 }
        val lifts = if (bw == null) emptyList() else LIFTS.mapNotNull { id -> bestOneRepMax[id]?.let { liftRank(id, it, bw, sex) } }
        if (lifts.isEmpty()) return null
        val mean = lifts.map { it.score }.average()
        val overall = Rank.entries[floor(mean).toInt().coerceIn(0, Rank.entries.lastIndex)]
        val progress = if (overall.next == null) 1.0 else (mean - overall.ordinal).coerceIn(0.0, 1.0)
        return StrengthRankSummary(overall, progress, lifts)
    }

    /** Igual que [summary], con los mejores 1RM sacados del historial. */
    fun summary(history: List<Workout>, bodyWeightKg: Double?, sex: Sex?): StrengthRankSummary? =
        summary(Strength.bestOneRepMax(history), bodyWeightKg, sex)

    /**
     * Qué rangos han subido de [before] a [after]: primero el global y luego cada básico, en el orden de [after]. Un
     * básico que antes no tenía rango (la primera vez que se hace) no cuenta como subida, ni el global sin rango previo.
     */
    fun rankUps(before: StrengthRankSummary?, after: StrengthRankSummary?): List<RankUp> {
        if (before == null || after == null) return emptyList()
        val overall = RankUp(null, before.overall, after.overall, after.progress).takeIf { after.overall > before.overall }
        val previous = before.lifts.associateBy { it.liftId }
        val lifts = after.lifts.mapNotNull { now ->
            val was = previous[now.liftId] ?: return@mapNotNull null
            RankUp(now.liftId, was.rank, now.rank, now.progress, now.oneRepMaxKg, now.kgToNext).takeIf { now.rank > was.rank }
        }
        return listOfNotNull(overall) + lifts
    }

    /** Las subidas de rango que trae [finished]: el historial sin él frente al historial con él, mismo peso y sexo. */
    fun rankUps(history: List<Workout>, finished: Workout, bodyWeightKg: Double?, sex: Sex?): List<RankUp> {
        val others = history.filter { it.id != finished.id }
        return rankUps(summary(others, bodyWeightKg, sex), summary(others + finished, bodyWeightKg, sex))
    }
}
