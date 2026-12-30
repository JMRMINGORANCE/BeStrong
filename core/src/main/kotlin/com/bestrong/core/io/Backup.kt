package com.bestrong.core.io

import com.bestrong.core.model.BodyMeasurement
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.Routine
import com.bestrong.core.model.Workout
import com.bestrong.core.sync.SyncContract
import com.bestrong.core.training.ActiveProgram
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Contenido completo de una copia de seguridad de BeStrong. */
data class BackupData(
    val history: List<Workout> = emptyList(),
    val routines: List<Routine> = emptyList(),
    val customExercises: List<Exercise> = emptyList(),
    val measurements: List<BodyMeasurement> = emptyList(),
    /** Opcionales (null en copias antiguas): programa activo con sus training max… */
    val activeProgram: ActiveProgram? = null,
    /** …planificación y ajustes, como JSON tal cual (sus tipos viven en la capa de datos)… */
    val planning: JsonObject? = null,
    val settings: JsonObject? = null,
    /** …y notas de técnica por ejercicio. */
    val techniqueNotes: Map<String, String>? = null,
    /** Alimentos y comidas apuntadas (propuesta #11; null en copias antiguas). */
    val nutrition: com.bestrong.core.nutrition.NutritionLog? = null,
    /** Amigos guardados y el id de tu propio perfil (null en copias antiguas). */
    val friends: FriendsBackup? = null,
)

/** Un amigo guardado en la copia: su clave, cuándo lo abriste por última vez y su último perfil. */
@Serializable
data class BackedUpFriend(val key: String, val openedAtEpochMs: Long = 0, val profile: SharedProfile)

/**
 * Amigos en la copia, con su propia versión: si cambia el formato, una copia vieja se sigue leyendo y una de una
 * versión futura se ignora (sin romper el resto de la restauración).
 */
@Serializable
data class FriendsBackup(
    val version: Int = VERSION,
    /** Id al azar de tu perfil: al restaurarlo, tus amigos siguen reconociendo tus enlaces nuevos. */
    val myProfileId: String? = null,
    val friends: List<BackedUpFriend> = emptyList(),
) {
    val isEmpty: Boolean get() = myProfileId.isNullOrBlank() && friends.isEmpty()

    companion object {
        const val VERSION = 1
    }
}

/**
 * Copia completa en JSON. Lleva `schemaVersion` y, al restaurar, cada entreno y rutina pasa
 * por las migraciones de [Persistence], así que una copia antigua se puede restaurar en una
 * versión nueva de la app.
 */
object Backup {
    private val json = SyncContract.json

    fun encode(data: BackupData): String = buildJsonObject {
        put("app", JsonPrimitive("BeStrong"))
        put("schemaVersion", JsonPrimitive(Persistence.CURRENT))
        put("history", JsonArray(data.history.map { json.parseToJsonElement(Persistence.encodeWorkout(it)) }))
        put("routines", JsonArray(data.routines.map { json.parseToJsonElement(Persistence.encodeRoutine(it)) }))
        put("customExercises", json.encodeToJsonElement(ListSerializer(Exercise.serializer()), data.customExercises))
        put("measurements", json.encodeToJsonElement(ListSerializer(BodyMeasurement.serializer()), data.measurements))
        data.activeProgram?.let { put("activeProgram", json.encodeToJsonElement(ActiveProgram.serializer(), it)) }
        data.planning?.let { put("planning", it) }
        data.settings?.let { put("settings", it) }
        data.techniqueNotes?.let { put("techniqueNotes", json.encodeToJsonElement(notesSerializer, it)) }
        data.nutrition?.takeUnless { it.isEmpty }?.let { put("nutrition", json.encodeToJsonElement(com.bestrong.core.nutrition.NutritionLog.serializer(), it)) }
        data.friends?.takeUnless { it.isEmpty }?.let { put("friends", json.encodeToJsonElement(FriendsBackup.serializer(), it)) }
    }.toString()

    /** Amigos uno a uno (un perfil dañado no se lleva los demás); una versión futura se ignora. */
    private fun decodeFriends(e: kotlinx.serialization.json.JsonElement): FriendsBackup? {
        val o = (e as? JsonObject)?.takeIf { ((it["version"] as? JsonPrimitive)?.intOrNull ?: 1) <= FriendsBackup.VERSION } ?: return null
        val friends = (o["friends"] as? JsonArray)
            ?.mapNotNull { runCatching { json.decodeFromJsonElement(BackedUpFriend.serializer(), it) }.getOrNull() }.orEmpty()
        val myId = (o["myProfileId"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        return FriendsBackup(myProfileId = myId, friends = friends).takeUnless { it.isEmpty }
    }

    private val notesSerializer = MapSerializer(String.serializer(), String.serializer())

    /** Lanza [IllegalArgumentException] si el archivo no es una copia de BeStrong o es de una versión futura. */
    fun decode(text: String): BackupData {
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: throw IllegalArgumentException("El archivo no es JSON válido")
        require(root["app"]?.jsonPrimitive?.content == "BeStrong") { "No es una copia de BeStrong" }
        val version = root["schemaVersion"]?.jsonPrimitive?.intOrNull ?: 0
        require(version <= Persistence.CURRENT) { "Copia de una versión más nueva de la app ($version)" }
        // Cada elemento hereda la versión del archivo si no lleva la suya
        fun stamped(e: kotlinx.serialization.json.JsonElement): String {
            val o = e.jsonObject
            return if ("schemaVersion" in o) o.toString() else kotlinx.serialization.json.JsonObject(o + ("schemaVersion" to JsonPrimitive(version))).toString()
        }
        return BackupData(
            history = root["history"]?.jsonArray?.mapNotNull { runCatching { Persistence.decodeWorkout(stamped(it)) }.getOrNull() }.orEmpty(),
            routines = root["routines"]?.jsonArray?.mapNotNull { runCatching { Persistence.decodeRoutine(stamped(it)) }.getOrNull() }.orEmpty(),
            // Uno a uno: un elemento dañado no se lleva por delante los demás
            customExercises = (root["customExercises"] as? kotlinx.serialization.json.JsonArray)
                ?.mapNotNull { runCatching { json.decodeFromJsonElement(Exercise.serializer(), it) }.getOrNull() }.orEmpty(),
            measurements = (root["measurements"] as? kotlinx.serialization.json.JsonArray)
                ?.mapNotNull { runCatching { json.decodeFromJsonElement(BodyMeasurement.serializer(), it) }.getOrNull() }.orEmpty(),
            activeProgram = root["activeProgram"]?.let { runCatching { json.decodeFromJsonElement(ActiveProgram.serializer(), it) }.getOrNull() },
            planning = root["planning"] as? JsonObject,
            settings = root["settings"] as? JsonObject,
            techniqueNotes = root["techniqueNotes"]?.let { runCatching { json.decodeFromJsonElement(notesSerializer, it) }.getOrNull() },
            nutrition = root["nutrition"]?.let { runCatching { json.decodeFromJsonElement(com.bestrong.core.nutrition.NutritionLog.serializer(), it) }.getOrNull() },
            friends = root["friends"]?.let(::decodeFriends),
        )
    }
}

/** Lo que trae una copia, para enseñarlo antes de restaurar. */
data class BackupSummary(
    val workouts: Int,
    val routines: Int,
    val measurements: Int,
    val firstWorkoutEpochMs: Long?,
    val lastWorkoutEpochMs: Long?,
    val hasSettings: Boolean,
) {
    companion object {
        fun of(data: BackupData) = BackupSummary(
            workouts = data.history.size,
            routines = data.routines.size,
            measurements = data.measurements.size,
            firstWorkoutEpochMs = data.history.minOfOrNull { it.startedAtEpochMs },
            lastWorkoutEpochMs = data.history.maxOfOrNull { it.startedAtEpochMs },
            hasSettings = data.settings != null || data.planning != null || data.activeProgram != null,
        )
    }
}
