package com.bestrong.core.io

import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.library.ExerciseLibrary.normalized
import com.bestrong.core.library.englishNames
import com.bestrong.core.model.Equipment
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.SetType
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.util.WeightUnit
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

enum class CsvFormat(val label: String) { BESTRONG("BeStrong"), HEVY("Hevy"), STRONG("Strong"), FITNOTES("FitNotes"), JEFIT("JEFIT") }

data class ImportResult(
    val format: CsvFormat,
    val workouts: List<Workout>,
    /** Ejercicios que no estaban en la biblioteca y se crean como personalizados. */
    val newExercises: List<Exercise>,
    val skippedRows: Int,
)

class CsvImportException(message: String) : Exception(message)

/**
 * Exportación del historial a CSV e importación desde BeStrong, Hevy y Strong.
 * Los ejercicios se emparejan por nombre (sin tildes/mayúsculas) con la biblioteca;
 * los desconocidos se crean como ejercicios personalizados.
 */
object WorkoutCsv {
    private val HEADER = listOf(
        "workout_id", "date", "end_date", "workout_name", "workout_notes", "exercise_id", "exercise_name",
        "superset_id", "exercise_notes", "set_index", "set_type", "weight_kg", "reps", "duration_s", "rpe",
        "reps_right", "distance_m", "assisted", "set_note", "target_rpe", "tempo", "gym", "athlete",
    )
    private val ISO: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
    private val ISO_OFFSET: DateTimeFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME

    /** Los CSV guardados con Excel en español usan coma decimal («82,5»). */
    private fun num(s: String): Double? = s.replace(',', '.').toDoubleOrNull()

    /** Metros por unidad de distancia de FitNotes (km, mi, ft, yd; m por defecto). */
    private fun metresPer(unit: String): Double = when (unit.trim().lowercase()) {
        "km", "kms", "kilometres", "kilometers" -> 1000.0
        "mi", "mile", "miles" -> 1609.344
        "ft", "feet", "foot" -> 0.3048
        "yd", "yds", "yard", "yards" -> 0.9144
        else -> 1.0
    }

    // --- Exportar ----------------------------------------------------------------------------

    /** Solo un ejercicio (su historial completo, con el mismo formato que el CSV general). */
    fun exportExercise(workouts: List<Workout>, exerciseId: String, zone: ZoneId = ZoneId.systemDefault()): String =
        export(
            workouts.mapNotNull { w -> w.exercises.filter { it.exercise.id == exerciseId }.takeIf { it.isNotEmpty() }?.let { w.copy(exercises = it) } },
            zone,
        )

    fun export(workouts: List<Workout>, zone: ZoneId = ZoneId.systemDefault()): String {
        val rows = mutableListOf(HEADER)
        workouts.filter { it.isFinished }.sortedBy { it.startedAtEpochMs }.forEach { w ->
            // Con su desfase horario: importado en otro huso (o en la hora repetida del cambio de hora) no se mueve
            val start = ISO_OFFSET.format(Instant.ofEpochMilli(w.startedAtEpochMs).atZone(zone))
            val end = ISO_OFFSET.format(Instant.ofEpochMilli(w.finishedAtEpochMs!!).atZone(zone))
            w.exercises.forEach { we ->
                // Solo lo hecho: al importar, cada fila se toma como serie completada
                we.completedSets.forEachIndexed { i, s ->
                    rows += listOf(
                        w.id, start, end, w.name, w.notes, we.exercise.id, we.exercise.name,
                        we.supersetId.orEmpty(), we.notes, i.toString(), s.type.name,
                        s.weightKg.toString(), s.reps.toString(), s.durationSec.toString(), s.rpe?.toString().orEmpty(),
                        s.repsRight?.toString().orEmpty(), s.distanceM.toString(), s.assisted.toString(), s.note,
                        // La prescripción del ejercicio (se repite en cada serie, como sus notas)
                        we.targetRpe?.toString().orEmpty(), we.tempo.orEmpty(),
                        w.gymName.orEmpty(), w.athlete.orEmpty(),
                    )
                }
            }
        }
        return Csv.write(rows)
    }

    // --- Importar ----------------------------------------------------------------------------

    /**
     * @param known ejercicios disponibles (biblioteca + personalizados) para emparejar por nombre.
     * @param strongUnit Strong no indica la unidad: se usa esta.
     */
    fun import(
        text: String,
        known: List<Exercise>,
        zone: ZoneId = ZoneId.systemDefault(),
        strongUnit: WeightUnit = WeightUnit.KG,
    ): ImportResult {
        val rows = Csv.parse(text)
        if (rows.isEmpty()) throw CsvImportException("El archivo está vacío")
        // JEFIT exporta varias tablas; la de registros tiene las columnas «ename» y «logs»
        val jefitHeader = rows.indexOfFirst { r -> r.map { it.trim().lowercase() }.let { "ename" in it && "logs" in it } }
        if (jefitHeader >= 0) return importJefit(rows.drop(jefitHeader), known, zone, strongUnit)
        val header = rows.first().map { it.trim().lowercase() }
        val format = when {
            "workout_id" in header && "exercise_id" in header -> CsvFormat.BESTRONG
            "exercise_title" in header && "start_time" in header -> CsvFormat.HEVY
            "exercise name" in header && "workout name" in header -> CsvFormat.STRONG
            "exercise" in header && "category" in header && "date" in header -> CsvFormat.FITNOTES
            else -> throw CsvImportException("Formato no reconocido. Se admiten CSV de BeStrong, Hevy, Strong, FitNotes y JEFIT.")
        }
        val col = header.withIndex().associate { (i, h) -> h to i }
        fun List<String>.get(name: String): String = col[name]?.let { getOrNull(it) }?.trim().orEmpty().let(Csv::restoreFormula)

        val resolver = ExerciseResolver(known)
        var skipped = 0
        data class Row(
            val key: String, val name: String, val start: Long, val end: Long?, val notes: String, val exercise: Exercise,
            val exNotes: String, val superset: String?, val set: WorkoutSet,
            val targetRpe: Double? = null, val tempo: String? = null,
            val gym: String? = null, val athlete: String? = null,
            /** En nuestro formato, la serie 0 empieza una entrada nueva aunque repita ejercicio (press pesado y ligero). */
            val startsEntry: Boolean = false,
        )

        val parsed = rows.drop(1).mapNotNull { r ->
            try {
                when (format) {
                    CsvFormat.BESTRONG -> {
                        val ex = resolver.resolve(r.get("exercise_name"), r.get("exercise_id"))
                        Row(
                            startsEntry = r.get("set_index") == "0",
                            key = r.get("workout_id"), name = r.get("workout_name"),
                            start = parseIso(r.get("date"), zone), end = r.get("end_date").takeIf { it.isNotBlank() }?.let { parseIso(it, zone) },
                            notes = r.get("workout_notes"), exercise = ex, exNotes = r.get("exercise_notes"),
                            superset = r.get("superset_id").ifBlank { null },
                            set = WorkoutSet(
                                weightKg = num(r.get("weight_kg")) ?: 0.0,
                                reps = num(r.get("reps"))?.toInt() ?: 0,
                                durationSec = num(r.get("duration_s"))?.toInt() ?: 0,
                                type = runCatching { SetType.valueOf(r.get("set_type")) }.getOrDefault(SetType.NORMAL),
                                rpe = num(r.get("rpe")),
                                completed = true,
                                repsRight = num(r.get("reps_right"))?.toInt(),
                                distanceM = num(r.get("distance_m")) ?: 0.0,
                                assisted = r.get("assisted").equals("true", ignoreCase = true),
                                note = r.get("set_note"),
                            ),
                            // Columnas nuevas: los CSV antiguos no las tienen y quedan vacías
                            targetRpe = num(r.get("target_rpe"))?.takeIf { it in 1.0..10.0 },
                            tempo = r.get("tempo").ifBlank { null }?.let { com.bestrong.core.training.Tempo.parse(it)?.toString() },
                            gym = r.get("gym").ifBlank { null },
                            athlete = r.get("athlete").ifBlank { null },
                        )
                    }
                    CsvFormat.HEVY -> {
                        val start = parseHevy(r.get("start_time"), zone)
                        val ex = resolver.resolve(r.get("exercise_title"))
                        val weightKg = num(r.get("weight_kg")) ?: num(r.get("weight_lbs"))?.let { WeightUnit.LB.toKg(it) } ?: 0.0
                        Row(
                            key = r.get("title") + "|" + r.get("start_time"), name = r.get("title"),
                            start = start, end = r.get("end_time").takeIf { it.isNotBlank() }?.let { parseHevy(it, zone) },
                            notes = r.get("description"), exercise = ex, exNotes = r.get("exercise_notes"),
                            superset = r.get("superset_id").ifBlank { null },
                            set = WorkoutSet(
                                weightKg = weightKg,
                                reps = num(r.get("reps"))?.toInt() ?: 0,
                                durationSec = num(r.get("duration_seconds"))?.toInt() ?: 0,
                                // La distancia del cardio (en km o millas según la cuenta)
                                distanceM = num(r.get("distance_km"))?.times(1000) ?: num(r.get("distance_miles"))?.times(METERS_PER_MILE) ?: 0.0,
                                type = when (r.get("set_type").lowercase()) {
                                    "warmup" -> SetType.WARMUP
                                    "dropset" -> SetType.DROP
                                    "failure" -> SetType.FAILURE
                                    else -> SetType.NORMAL
                                },
                                rpe = num(r.get("rpe")),
                                completed = true,
                            ),
                        )
                    }
                    CsvFormat.FITNOTES -> {
                        // FitNotes: una fila por serie; el entreno es el día
                        val date = r.get("date")
                        val start = parseDay(date, zone)
                        val ex = resolver.resolve(r.get("exercise"))
                        val lbs = r.get("weight unit").lowercase().startsWith("lb") || col.containsKey("weight (lbs)")
                        val w = (r.get("weight").ifBlank { r.get("weight (kgs)") }.ifBlank { r.get("weight (lbs)") }).replace(',', '.').toDoubleOrNull() ?: 0.0
                        Row(
                            key = date, name = "FitNotes $date", start = start, end = null,
                            notes = "", exercise = ex, exNotes = r.get("comment"), superset = null,
                            set = WorkoutSet(
                                weightKg = if (lbs) WeightUnit.LB.toKg(w) else w,
                                reps = num(r.get("reps"))?.toInt() ?: 0,
                                durationSec = parseClock(r.get("time")),
                                distanceM = num(r.get("distance"))?.let { d -> d * metresPer(r.get("distance unit")) } ?: 0.0,
                                completed = true,
                            ),
                        )
                    }
                    CsvFormat.JEFIT -> error("JEFIT se importa aparte")
                    CsvFormat.STRONG -> {
                        val start = parseStrong(r.get("date"), zone)
                        val ex = resolver.resolve(r.get("exercise name"))
                        val order = r.get("set order")
                        // Strong 6 mete filas del temporizador de descanso entre las series: no son series
                        if (order.equals("rest timer", ignoreCase = true)) return@mapNotNull null
                        // Strong antiguo: «Workout Duration» y la unidad de cada fila («lbs», «mi»), aunque la app use otra
                        val durationMin = parseStrongDuration(r.get("duration").ifBlank { r.get("workout duration") })
                        val rowUnit = r.get("weight unit").lowercase().let { u ->
                            if (u.startsWith("lb")) {
                                WeightUnit.LB
                            } else if (u.startsWith("kg")) {
                                WeightUnit.KG
                            } else {
                                strongUnit
                            }
                        }
                        Row(
                            key = r.get("date") + "|" + r.get("workout name"), name = r.get("workout name"),
                            // El formato nuevo trae la duración del entreno en segundos («Duration (sec)»)
                            start = start,
                            end = durationMin?.let { start + it * 60_000L } ?: num(r.get("duration (sec)"))?.takeIf { it > 0 }?.let { start + (it * 1000).toLong() },
                            notes = r.get("workout notes"), exercise = ex, exNotes = r.get("notes"), superset = null,
                            set = WorkoutSet(
                                // Strong antiguo: «Weight» en la unidad elegida; el nuevo: «Weight (kg)» o «Weight (lbs)»
                                weightKg = num(r.get("weight"))?.let(rowUnit::toKg) ?: num(r.get("weight (kg)"))
                                    ?: num(r.get("weight (lbs)"))?.let { WeightUnit.LB.toKg(it) } ?: 0.0,
                                reps = num(r.get("reps"))?.toInt() ?: 0,
                                // «Duration (sec)» es la del entreno entero, no la de la serie
                                durationSec = num(r.get("seconds"))?.toInt() ?: 0,
                                distanceM = num(r.get("distance (meters)")) ?: num(r.get("distance"))?.let { d ->
                                    r.get("distance unit").ifBlank { null }?.let { d * metresPer(it) } ?: if (strongUnit == WeightUnit.LB) d * METERS_PER_MILE else d * 1000
                                } ?: 0.0,
                                type = when (order.uppercase()) { "W" -> SetType.WARMUP; "D" -> SetType.DROP; "F" -> SetType.FAILURE; else -> SetType.NORMAL },
                                rpe = num(r.get("rpe")),
                                completed = true,
                            ),
                        )
                    }
                }
            } catch (e: Exception) {
                skipped++
                null
            }
        }

        // Los ejercicios nuevos se apuntan según lo que traen sus series (una plancha por tiempo, una carrera por distancia)
        val fitted = resolver.created.associate { ex -> ex.id to fitTracking(ex, parsed.filter { it.exercise.id == ex.id }.map { it.set }) }
        val workouts = parsed.map { row -> fitted[row.exercise.id]?.let { row.copy(exercise = it) } ?: row }.groupBy { it.key }.values.map { group ->
            val first = group.first()
            // Ejercicios en orden de aparición; un mismo ejercicio consecutivo se agrupa
            val exercises = mutableListOf<WorkoutExercise>()
            group.forEach { row ->
                val last = exercises.lastOrNull()
                if (last != null && last.exercise.id == row.exercise.id && !row.startsEntry) {
                    exercises[exercises.lastIndex] = last.copy(sets = last.sets + row.set)
                } else {
                    exercises += WorkoutExercise(exercise = row.exercise, sets = listOf(row.set), notes = row.exNotes, supersetId = row.superset, targetRpe = row.targetRpe, tempo = row.tempo)
                }
            }
            val end = first.end ?: (first.start + 60 * 60_000L)
            Workout(
                id = if (format == CsvFormat.BESTRONG) first.key else com.bestrong.core.util.newId(),
                name = first.name.ifBlank { "Entrenamiento importado" },
                startedAtEpochMs = first.start,
                finishedAtEpochMs = end,
                updatedAtEpochMs = end,
                notes = first.notes,
                exercises = exercises,
                gymName = first.gym,
                athlete = first.athlete,
            )
        }.sortedByDescending { it.startedAtEpochMs }

        return ImportResult(format, workouts, resolver.created.map { fitted[it.id] ?: it }, skipped)
    }

    /**
     * Tipo de registro de un ejercicio creado al importar, según sus series: con peso o repeticiones, como siempre (solo
     * repeticiones si nunca lleva peso); sin ellas, cardio si trae distancia y por tiempo si solo trae segundos.
     */
    internal fun fitTracking(ex: Exercise, sets: List<WorkoutSet>): Exercise {
        if (sets.isEmpty() || !ex.isCustom) return ex
        val weighted = sets.any { it.weightKg > 0 }
        val reps = sets.any { it.reps > 0 }
        return when {
            weighted -> ex
            reps -> ex.copy(tracking = TrackingType.REPS_ONLY)
            sets.any { it.distanceM > 0 } -> ex.copy(tracking = TrackingType.CARDIO, primaryMuscle = MuscleGroup.CARDIO)
            sets.any { it.durationSec > 0 } -> ex.copy(tracking = TrackingType.DURATION)
            else -> ex
        }
    }

    /** JEFIT: cada fila es un ejercicio de un día con «logs» = «100x5,100x5,90x8». */
    private fun importJefit(rows: List<List<String>>, known: List<Exercise>, zone: ZoneId, unit: WeightUnit): ImportResult {
        val header = rows.first().map { it.trim().lowercase() }
        val col = header.withIndex().associate { (i, h) -> h to i }
        fun List<String>.get(name: String): String = col[name]?.let { getOrNull(it) }?.trim().orEmpty()
        val resolver = ExerciseResolver(known)
        var skipped = 0
        val byDay = linkedMapOf<String, MutableList<WorkoutExercise>>()
        rows.drop(1).forEach { r ->
            // Fin de la tabla de registros: empieza otra sección
            if (r.firstOrNull()?.startsWith("#") == true) return@forEach
            val date = r.get("mydate")
            val name = r.get("ename")
            val logs = r.get("logs")
            if (date.isBlank() || name.isBlank() || logs.isBlank()) {
                skipped++
                return@forEach
            }
            val sets = logs.split(',').mapNotNull { entry ->
                val parts = entry.trim().lowercase().split('x')
                val w = parts.getOrNull(0)?.toDoubleOrNull() ?: return@mapNotNull null
                val reps = parts.getOrNull(1)?.toDoubleOrNull()?.toInt() ?: return@mapNotNull null
                WorkoutSet(weightKg = unit.toKg(w), reps = reps, completed = true)
            }
            if (sets.isEmpty()) {
                skipped++
                return@forEach
            }
            byDay.getOrPut(date) { mutableListOf() } += WorkoutExercise(exercise = resolver.resolve(name), sets = sets)
        }
        val workouts = byDay.mapNotNull { (date, exercises) ->
            val start = runCatching { parseDay(date, zone) }.getOrNull() ?: return@mapNotNull null
            Workout(name = "JEFIT $date", startedAtEpochMs = start, finishedAtEpochMs = start + 3_600_000L, updatedAtEpochMs = start + 3_600_000L, exercises = exercises)
        }.sortedByDescending { it.startedAtEpochMs }
        return ImportResult(CsvFormat.JEFIT, workouts, resolver.created, skipped)
    }

    private fun parseDay(s: String, zone: ZoneId): Long {
        val d = s.trim().take(10)
        return java.time.LocalDate.parse(d).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
    }

    /** «0:01:30» o «90» → segundos. */
    private fun parseClock(s: String): Int {
        if (s.isBlank()) return 0
        s.toIntOrNull()?.let { return it }
        val p = s.split(':').mapNotNull { it.trim().toIntOrNull() }
        return p.fold(0) { acc, v -> acc * 60 + v }
    }

    // Con desfase (exportados desde ahora) o sin él (los de antes: en el huso de este móvil)
    private fun parseIso(s: String, zone: ZoneId): Long =
        runCatching { java.time.OffsetDateTime.parse(s, ISO_OFFSET).toInstant().toEpochMilli() }
            .getOrElse { LocalDateTime.parse(s, ISO).atZone(zone).toInstant().toEpochMilli() }

    private val hevyFormats = listOf("d MMM yyyy, HH:mm", "dd MMM yyyy, HH:mm", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss")
        .map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }

    /**
     * Hevy escribe la fecha con el mes abreviado en el idioma de la cuenta («26 nov 2024, 18:05», «26. Nov. 2024, 18:05»,
     * «Nov 26, 2024, 6:05 PM»…): el mes se busca por sus tres primeras letras en los idiomas habituales (propuesta #12).
     */
    private val hevyLoose = Regex(
        """^\s*(?:(\d{1,2})\.?\s+(?:de\s+)?([\p{L}]+)\.?|([\p{L}]+)\.?\s+(\d{1,2}))(?:\s+de)?,?\s+(\d{4}),?\s+(?:às\s+|a las\s+|um\s+|à\s+|at\s+)?(\d{1,2})[:.h](\d{2})(?::\d{2})?\s*([ap])?\.?\s*m?\.?\s*$""",
        RegexOption.IGNORE_CASE,
    )

    private val monthPrefixes: Map<String, Int> = listOf(
        // en, es, ca, de, fr, gl, pt, it, nl
        listOf("jan", "ene", "gen", "jän", "janv", "xan"),
        listOf("feb", "fév", "fev"),
        listOf("mar", "mär", "mrt"),
        listOf("apr", "abr", "avr"),
        listOf("may", "mai", "mag", "mei"),
        listOf("jun", "juin", "xuñ", "giu"),
        listOf("jul", "juil", "xul", "lug"),
        listOf("aug", "ago", "août", "aoû", "aou"),
        listOf("sep", "set"),
        listOf("oct", "okt", "out", "ott"),
        listOf("nov"),
        listOf("dec", "dic", "des", "dez", "déc"),
    ).flatMapIndexed { i, names -> names.map { it to i + 1 } }.toMap()

    /** Número del mes a partir de su nombre o abreviatura en varios idiomas; null si no se reconoce. */
    private fun monthNumber(name: String): Int? {
        val n = name.lowercase(Locale.ROOT)
        // «març», «juny», «xuño», «outubro»…: se prueba de la abreviatura más larga a la más corta
        return (minOf(n.length, 4) downTo 3).firstNotNullOfOrNull { len -> monthPrefixes[n.take(len)] }
    }

    private fun parseHevy(s: String, zone: ZoneId): Long =
        hevyFormats.firstNotNullOfOrNull { f -> runCatching { LocalDateTime.parse(s, f).atZone(zone).toInstant().toEpochMilli() }.getOrNull() }
            ?: runCatching { Instant.parse(s).toEpochMilli() }.getOrNull()
            ?: runCatching { java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli() }.getOrNull()
            ?: parseHevyLoose(s, zone)

    /** Fecha de Hevy con el mes en palabras, en cualquier idioma habitual (ver [hevyLoose]). */
    private fun parseHevyLoose(s: String, zone: ZoneId): Long {
        val m = hevyLoose.matchEntire(s) ?: throw DateTimeParseException("Fecha de Hevy no válida", s, 0)
        val g = m.groupValues
        val day = (g[1].ifEmpty { g[4] }).toInt()
        val month = monthNumber(g[2].ifEmpty { g[3] }) ?: throw DateTimeParseException("Mes no reconocido", s, 0)
        var hour = g[6].toInt()
        when (g[8].lowercase()) {
            "p" -> if (hour < 12) hour += 12
            "a" -> if (hour == 12) hour = 0
        }
        return LocalDateTime.of(g[5].toInt(), month, day, hour, g[7].toInt()).atZone(zone).toInstant().toEpochMilli()
    }

    private val strongFormats = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm").map { DateTimeFormatter.ofPattern(it) }

    private fun parseStrong(s: String, zone: ZoneId): Long {
        strongFormats.forEach { f ->
            try { return LocalDateTime.parse(s, f).atZone(zone).toInstant().toEpochMilli() } catch (_: DateTimeParseException) {}
        }
        throw DateTimeParseException("Fecha no válida", s, 0)
    }

    /** "1h 5m", "45m", "3600" (s) → minutos. */
    private fun parseStrongDuration(s: String): Long? {
        if (s.isBlank()) return null
        s.toLongOrNull()?.let { return it / 60 }
        val h = Regex("(\\d+)\\s*h").find(s)?.groupValues?.get(1)?.toLong() ?: 0
        val m = Regex("(\\d+)\\s*m").find(s)?.groupValues?.get(1)?.toLong() ?: 0
        return (h * 60 + m).takeIf { it > 0 }
    }

    /** Empareja nombres de otras apps con la biblioteca. */
    private class ExerciseResolver(known: List<Exercise>) {
        private val byId = known.associateBy { it.id }
        private val byName = (known + ExerciseLibrary.all).associateBy { it.name.normalized() }
        private val aliases = (ExerciseLibrary.englishAliases + EXTRA_ALIASES).mapKeys { it.key.normalized() }

        /** Nombre en inglés de la biblioteca («Romanian Deadlift»…): lo que suele exportar Hevy o Strong en inglés. */
        private val byEnglish = ExerciseLibrary.all.mapNotNull { ex -> englishNames[ex.id]?.let { it.normalized() to ex } }.toMap()
        val created = mutableListOf<Exercise>()

        fun resolve(name: String, id: String = ""): Exercise {
            if (id.isNotBlank()) byId[id]?.let { return it }
            // Un propio de otro móvil (copia de BeStrong) conserva su id: si luego se restaura la copia completa, es el mismo
            if (id.isNotBlank() && ExerciseLibrary.byId(id) == null) created.firstOrNull { it.id == id }?.let { return it }
            if (name.isBlank()) throw IllegalArgumentException("Ejercicio sin nombre")
            val n = name.normalized()
            byName[n]?.let { return it }
            // Hevy/Strong: "Bench Press (Barbell)" → alias
            val base = n.substringBefore(" (").trim()
            // El nombre sin «(…)» solo si el material entre paréntesis es el del ejercicio: «Overhead Press (Dumbbell)» no es
            // el press militar con barra (si no, las mancuernas iban a los récords de la barra)
            (aliases[n] ?: aliases[base]?.takeIf { sameEquipment(n, it) })?.let { aliasId -> ExerciseLibrary.byId(aliasId)?.let { return it } }
            byEnglish[n]?.let { return it }
            // Hevy en español: «Sentadilla (Barra)», «Jalón al pecho (Polea)» → el de la biblioteca si el material encaja
            if (base != n) (byName[base] ?: byEnglish[base])?.takeIf { !it.isCustom && sameEquipment(n, it.id) }?.let { return it }
            created.firstOrNull { it.name.normalized() == n }?.let { return it }
            val equipment = equipmentIn(n) ?: when {
                "barbell" in n -> Equipment.BARBELL
                "dumbbell" in n -> Equipment.DUMBBELL
                "cable" in n -> Equipment.CABLE
                "machine" in n -> Equipment.MACHINE
                "bodyweight" in n -> Equipment.BODYWEIGHT
                "kettlebell" in n -> Equipment.KETTLEBELL
                else -> Equipment.OTHER
            }
            val ex = Exercise(
                // Con nombres en otro alfabeto (ruso, chino…) el texto queda vacío: se añade un resumen del nombre para
                // que dos ejercicios distintos no compartan id
                id = id.takeIf { it.isNotBlank() && ExerciseLibrary.byId(it) == null } ?: "custom_import_" + n.replace(Regex("[^a-z0-9]+"), "_").trim('_').let { slug ->
                    if (slug.isEmpty() || slug.length < n.count { it.isLetterOrDigit() }) slug.ifEmpty { "x" } + "_" + n.hashCode().toUInt().toString(16) else slug
                },
                name = name.trim(),
                primaryMuscle = MuscleGroup.FULL_BODY,
                equipment = equipment,
                tracking = TrackingType.WEIGHT_REPS,
                isCustom = true,
            )
            created += ex
            return ex
        }
    }
}

/**
 * Alias que faltan en [ExerciseLibrary.englishAliases]: nombres habituales de Strong y Hevy (también de Hevy en español)
 * para los básicos, para que no acaben como ejercicios propios y cuenten para récords y rangos.
 */
private val EXTRA_ALIASES: Map<String, String> = mapOf(
    "Barbell Bench Press" to "bench_press", "Dumbbell Bench Press" to "db_bench_press", "Incline Dumbbell Press" to "db_incline_press",
    "Barbell Squat" to "squat", "Back Squat" to "squat", "Back Squat (Barbell)" to "squat", "Barbell Deadlift" to "deadlift", "Conventional Deadlift" to "deadlift",
    "Barbell Row" to "barbell_row", "Military Press" to "overhead_press", "Shoulder Press (Barbell)" to "overhead_press", "Standing Overhead Press" to "overhead_press",
    "Dumbbell Shoulder Press" to "db_shoulder_press", "Barbell Curl" to "barbell_curl", "Dumbbell Curl" to "db_curl", "Hammer Curl" to "hammer_curl",
    "Skull Crusher" to "skull_crusher", "Calf Raise" to "standing_calf_raise", "Ab Wheel Rollout" to "ab_wheel",
    "Seated Cable Row - V Grip (Cable)" to "seated_cable_row", "Seated Cable Row - Bar Grip" to "seated_cable_row", "Lat Pulldown (Machine)" to "lat_pulldown",
    "Lat Pulldown - Close Grip (Cable)" to "neutral_grip_pulldown", "Running (Treadmill)" to "treadmill", "Rowing" to "rowing_machine",
    // Hevy en español
    "Press de banca" to "bench_press", "Press de banca (Barra)" to "bench_press", "Press de banca inclinado (Barra)" to "incline_bench_press",
    "Press de banca (Mancuerna)" to "db_bench_press", "Press de banca inclinado (Mancuerna)" to "db_incline_press",
    "Peso muerto (Barra)" to "deadlift", "Press militar de pie (Barra)" to "overhead_press", "Remo inclinado (Barra)" to "barbell_row",
    "Dominada" to "pull_up", "Fondos" to "dips", "Flexión" to "push_up", "Flexiones de brazos" to "push_up",
)

/** Metros en una milla. */
private const val METERS_PER_MILE = 1609.344

/**
 * Material escrito entre paréntesis en Hevy/Strong («Bench Press (Smith Machine)», «Sentadilla (Barra)»), con el
 * nombre ya normalizado (sin tildes ni mayúsculas); null si no dice ninguno.
 */
private fun equipmentIn(name: String): Equipment? {
    val paren = name.substringAfter(" (", "").substringBefore(")")
    if (paren.isEmpty()) return null
    return EQUIPMENT_WORDS.firstOrNull { (words, _) -> words.any { it in paren } }?.second
}

/** Palabras (inglés y español, sin tildes) que nombran cada material, en orden: «smith machine» es multipower, no máquina. */
private val EQUIPMENT_WORDS: List<Pair<List<String>, Equipment>> = listOf(
    listOf("smith", "multipower") to Equipment.SMITH,
    listOf("barbell", "barra") to Equipment.BARBELL,
    listOf("dumbbell", "mancuerna") to Equipment.DUMBBELL,
    listOf("cable", "polea") to Equipment.CABLE,
    listOf("machine", "maquina") to Equipment.MACHINE,
    listOf("kettlebell", "pesa rusa") to Equipment.KETTLEBELL,
    listOf("band", "banda", "goma") to Equipment.BAND,
)

/** El ejercicio [aliasId] encaja con el material que dice [name] (o [name] no dice ninguno). */
private fun sameEquipment(name: String, aliasId: String): Boolean =
    // «Pull Up (Assisted)»: el peso es la ayuda (en positivo); como dominada con lastre falsearía récords y progresión
    "(assisted" !in name && equipmentIn(name)?.let { it == ExerciseLibrary.byId(aliasId)?.equipment } ?: true
