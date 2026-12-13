package com.bestrong.core.io

import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.library.ExerciseLibrary.normalized
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.Routine
import com.bestrong.core.model.RoutineExercise
import com.bestrong.core.model.RoutineSet
import com.bestrong.core.model.TrackingType
import com.bestrong.core.training.RestPolicy

/**
 * Rutinas pegadas como texto (de las notas, un mensaje u otra app), una línea por ejercicio:
 * «Press banca 4x8 60kg», «- Sentadilla: 5 x 5 @ 100», «Dominadas 3x8-10», «Plancha 3x30s», «Curl 3 series de 12».
 * Una línea sin series que no es un ejercicio («Día 1 - Empuje», «Lunes:») empieza otra rutina con ese nombre.
 * Lo que no está en la biblioteca se crea como ejercicio propio con ese nombre.
 */
object RoutineText {
    private const val MAX_CHARS = 20_000
    private const val MAX_ROUTINES = 14
    private const val MAX_EXERCISES = 40
    private const val MAX_SETS = 20
    private const val MAX_REPS = 100
    private const val MAX_SECONDS = 3_600
    private const val MAX_KG = 1_000.0
    private const val LB_PER_KG = 2.2046226218
    private const val DEFAULT_SETS = 3

    /** Un ejercicio leído: la línea original y si se ha creado como propio (no estaba en la biblioteca). */
    data class Line(val text: String, val exercise: RoutineExercise, val created: Boolean)

    data class Parsed(val name: String, val lines: List<Line>) {
        val routine: Routine get() = Routine(name = name, exercises = lines.map { it.exercise })
    }

    // 4x8, 4 x 8-10, 3×30s, 3 x 45 seg
    private val SETS_X = Regex("""(\d{1,2})\s*[x×X*]\s*(\d{1,4})(?:\s*[-–/]\s*\d{1,4})?\s*(s|seg|segs|sec|secs|segundos|seconds|"|''|min|mins|minutos|minutes)?(?![\p{L}\d])""")

    // 3 series de 12, 4 sets of 10, 3 sèries de 10…
    private val SETS_WORDS = Regex("""(\d{1,2})\s*(?:series|serie|sets|set|sèries|séries|sätze|satz)\s*(?:de|of|x|à|a|da|mit)?\s*(\d{1,4})(?:\s*[-–/]\s*\d{1,4})?""", RegexOption.IGNORE_CASE)
    private val WEIGHT_UNIT = Regex("""(\d{1,4}(?:[.,]\d{1,2})?)\s*(kg|kgs|kilos?|lb|lbs|libras?)(?![\p{L}])""", RegexOption.IGNORE_CASE)
    private val WEIGHT_AT = Regex("""@\s*(\d{1,4}(?:[.,]\d{1,2})?)""")
    private val TRAILING_NUMBER = Regex("""^\s*[-–:,(]?\s*(\d{1,4}(?:[.,]\d{1,2})?)\s*\)?\s*$""")
    private val BULLET = Regex("""^\s*(?:[-–•*·>]+|\d{1,2}[.)]|[a-zA-Z][.)](?=\s))\s*""")

    /**
     * Lee el texto. [known] son los ejercicios del usuario (biblioteca y propios), [nameOf] su nombre en el idioma
     * de la app, [unitKg] cuántos kg es una unidad sin escribir (1 en kg, 0,4536 en lb) y [defaultName] el nombre
     * de la rutina si el texto no trae uno. Vacío si no hay ningún ejercicio.
     */
    fun parse(
        text: String,
        known: List<Exercise>,
        defaultName: String,
        unitKg: Double = 1.0,
        nameOf: (Exercise) -> String = { it.name },
    ): List<Parsed> {
        val resolver = Resolver(known, nameOf)
        val out = mutableListOf<Parsed>()
        var name: String? = null
        var lines = mutableListOf<Line>()
        fun flush() {
            if (lines.isNotEmpty() && out.size < MAX_ROUTINES) out += Parsed((name ?: defaultName).take(60), lines)
            lines = mutableListOf()
        }
        for (raw in text.take(MAX_CHARS).lines()) {
            val line = raw.replace('\t', ' ').trim()
            if (line.isEmpty()) continue
            val parsed = parseLine(line, resolver, unitKg)
            when {
                parsed != null -> if (lines.size < MAX_EXERCISES) lines += parsed
                else -> header(line)?.let { h ->
                    flush()
                    name = h
                }
            }
        }
        flush()
        return out
    }

    /** Una cabecera: texto con letras y sin series («Día 1 - Empuje», «## Lunes:»). */
    private fun header(line: String): String? = line.trim('#', '*', '=', '-', '_', ':', ' ').takeIf { h -> h.any { it.isLetter() } && h.length <= 80 }

    private fun parseLine(line: String, resolver: Resolver, unitKg: Double): Line? {
        val body = line.replace(BULLET, "")
        val match = SETS_X.find(body) ?: SETS_WORDS.find(body)
        val name = cleanName(if (match != null) body.substring(0, match.range.first) else body)
        // Sin series solo vale si es un ejercicio que se conoce (si no, es una cabecera)
        val resolved = when {
            name.none { it.isLetter() } -> null
            match != null -> resolver.resolve(name)
            else -> resolver.find(name)?.let { it to false }
        }
        return resolved?.let { (found, created) -> buildLine(line, body, match, found, created, unitKg) }
    }

    private fun buildLine(line: String, body: String, match: MatchResult?, found: Exercise, created: Boolean, unitKg: Double): Line {
        val sets = (match?.groupValues?.get(1)?.toIntOrNull() ?: DEFAULT_SETS).coerceIn(1, MAX_SETS)
        val amount = match?.groupValues?.get(2)?.toIntOrNull()
        val unit = match?.groupValues?.getOrNull(3).orEmpty().lowercase()
        // Uno nuevo escrito en segundos («Plancha lateral 3x30s») es por tiempo
        val ex = if (created && unit.isNotEmpty()) found.copy(tracking = TrackingType.DURATION) else found
        val routineSets = when {
            amount == null || ex.tracking == TrackingType.DISTANCE -> RoutineSet.defaultsFor(ex.tracking, sets)
            ex.tracking == TrackingType.DURATION || ex.tracking == TrackingType.CARDIO -> {
                val seconds = (if (unit.startsWith("min")) amount * 60 else amount).coerceIn(1, MAX_SECONDS)
                List(sets) { RoutineSet(reps = 0, durationSec = seconds) }
            }
            else -> {
                val weight = if (ex.tracking == TrackingType.WEIGHT_REPS) weightKg(body, match?.let { body.substring(it.range.last + 1) }.orEmpty(), unitKg) else 0.0
                List(sets) { RoutineSet(reps = amount.coerceIn(1, MAX_REPS), weightKg = weight) }
            }
        }
        return Line(line, RoutineExercise(exercise = ex, sets = routineSets, restSeconds = RestPolicy.defaultFor(ex)), created)
    }

    private fun weightKg(body: String, after: String, unitKg: Double): Double {
        val withUnit = WEIGHT_UNIT.find(body)
        val value = withUnit?.groupValues?.get(1) ?: WEIGHT_AT.find(body)?.groupValues?.get(1) ?: TRAILING_NUMBER.find(after)?.groupValues?.get(1)
        val number = value?.replace(',', '.')?.toDoubleOrNull() ?: return 0.0
        val perUnit = when {
            withUnit == null -> unitKg
            withUnit.groupValues[2].lowercase().startsWith("l") -> 1 / LB_PER_KG
            else -> 1.0
        }
        return (number * perUnit).coerceIn(0.0, MAX_KG)
    }

    private fun cleanName(s: String): String = s.replace(WEIGHT_UNIT, "").replace(WEIGHT_AT, "")
        .trim().trimEnd(':', '-', '–', ',', '(', '·', '|', '=').trim()
        .replace(Regex("\\s+"), " ").take(60)

    /** Empareja nombres con la biblioteca: exacto en cualquier idioma, alias de otras apps y, si no, la búsqueda. */
    private class Resolver(private val known: List<Exercise>, private val nameOf: (Exercise) -> String) {
        private val exact: Map<String, Exercise> = buildMap {
            known.forEach { ex ->
                listOf(ex.name, nameOf(ex), ExerciseLibrary.displayName(ex, "en"), ExerciseLibrary.displayName(ex, "es"))
                    .forEach { putIfAbsent(it.normalized(), ex) }
            }
        }
        private val aliases = ExerciseLibrary.englishAliases.mapKeys { it.key.normalized() }
        private val created = mutableMapOf<String, Exercise>()

        fun find(name: String): Exercise? {
            val n = name.normalized()
            return exact[n] ?: aliases[n]?.let { id -> known.firstOrNull { it.id == id } } ?: search(n)
        }

        // Búsqueda (sinónimos incluidos), solo si encuentra uno claro: con varias palabras o un único resultado. El más
        // general: el que empieza por lo escrito y, si no, el de nombre más corto («press banca» → el de barra)
        private fun search(n: String): Exercise? = ExerciseLibrary.search(known, n, nameOf = nameOf)
            .takeIf { it.size == 1 || n.split(' ').size >= 2 }
            ?.minWithOrNull(compareBy({ if (nameOf(it).normalized().startsWith(n)) 0 else 1 }, { nameOf(it).length }))

        /** El ejercicio y si se ha creado nuevo (como propio). */
        fun resolve(name: String): Pair<Exercise, Boolean> = find(name)?.let { it to false } ?: (create(name) to true)

        private fun create(name: String): Exercise {
            val n = name.normalized()
            created[n]?.let { return it }
            val slug = n.replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "x" }
            val ex = Exercise(
                id = "custom_text_" + slug + "_" + n.hashCode().toUInt().toString(16),
                name = name.replaceFirstChar { it.uppercase() },
                primaryMuscle = MuscleGroup.FULL_BODY,
                equipment = Equipment.OTHER,
                tracking = TrackingType.WEIGHT_REPS,
                isCustom = true,
            )
            created[n] = ex
            return ex
        }
    }
}
