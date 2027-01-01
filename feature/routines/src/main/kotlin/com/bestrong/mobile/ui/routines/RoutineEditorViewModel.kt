package com.bestrong.mobile.ui.routines

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bestrong.core.model.Routine
import com.bestrong.core.model.RoutineExercise
import com.bestrong.core.model.RoutineSet
import com.bestrong.core.model.SetType
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.moveKeepingSupersets
import com.bestrong.core.model.normalizedSupersets
import com.bestrong.core.model.withDayToggled
import com.bestrong.core.training.Tempo
import com.bestrong.mobile.data.BeStrongRepository
import com.bestrong.mobile.shared.R
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class RoutineEditorViewModel @Inject constructor(
    private val repo: BeStrongRepository,
    private val savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val settingsStore: com.bestrong.mobile.data.SettingsStore,
) : ViewModel() {
    /** Rango elegido para toda la rutina, pendiente de guardar (así «Descartar» lo deshace como lo demás). */
    private data class RangeChange(val range: String?)

    // En el estado guardado, como el borrador: si Android cierra la app en segundo plano no se pierde
    private var pendingRange: RangeChange? =
        if (savedStateHandle.get<Boolean>(KEY_RANGE_SET) == true) RangeChange(savedStateHandle[KEY_RANGE]) else null
        set(v) {
            field = v
            savedStateHandle[KEY_RANGE_SET] = v != null
            savedStateHandle[KEY_RANGE] = v?.range
        }

    /** Pone (o quita) el mismo rango de repeticiones a todos los ejercicios con peso de la rutina (al guardar). */
    fun setRangeForAll(range: String?) {
        pendingRange = RangeChange(range)
    }

    private fun applyPendingRange() {
        val change = pendingRange ?: return
        val ids = _routine.value.exercises.filter { it.exercise.tracking == com.bestrong.core.model.TrackingType.WEIGHT_REPS }.map { it.exercise.id }
        val range = change.range
        settingsStore.update { s -> s.copy(exerciseRepRange = if (range == null) s.exerciseRepRange - ids.toSet() else s.exerciseRepRange + ids.associateWith { range }) }
        pendingRange = null
    }

    /** El rango común de la rutina; [MIXED_RANGE] si sus ejercicios tienen rangos distintos (no se marca ninguno). */
    fun commonRange(): String? {
        pendingRange?.let { return it.range }
        val ids = _routine.value.exercises.filter { it.exercise.tracking == com.bestrong.core.model.TrackingType.WEIGHT_REPS }.map { it.exercise.id }
        val ranges = ids.map { settingsStore.settings.value.exerciseRepRange[it] }.distinct()
        return if (ranges.size == 1) ranges.single() else MIXED_RANGE
    }

    companion object {
        /** Ejercicios con rangos distintos: no coincide con ningún chip. */
        const val MIXED_RANGE = "mixed"
        private const val KEY_DRAFT = "routine_draft"
        private const val KEY_ORIGINAL = "routine_original"
        private const val KEY_RANGE_SET = "routine_range_set"
        private const val KEY_RANGE = "routine_range"
    }

    /** Argumento de navegación "id" (null = rutina nueva). */
    private val routineId: String? = savedStateHandle.get<String>("id")

    /** Lo que se estaba editando si Android cerró la app en segundo plano (se recupera tal cual). */
    private fun savedRoutine(key: String): Routine? =
        savedStateHandle.get<String>(key)?.let { runCatching { com.bestrong.core.io.Persistence.decodeRoutine(it) }.getOrNull() }

    private val draft: Routine? = savedRoutine(KEY_DRAFT)

    private val _routine = MutableStateFlow(
        draft ?: routineId?.let { id -> repo.routines.value.firstOrNull { it.id == id } } ?: Routine(name = ""),
    )
    val routine: StateFlow<Routine> = _routine.asStateFlow()

    /** El borrador era de una rutina que ya no existe: se guardará como nueva (no se puede borrar). */
    private val _recoveredAsNew = MutableStateFlow(false)
    val recoveredAsNew: StateFlow<Boolean> = _recoveredAsNew.asStateFlow()
    val isNew: Boolean get() = routineId == null || _recoveredAsNew.value

    /** [isNew] observable: el título y el botón de borrar cambian si el borrador pasa a ser rutina nueva. */
    val isNewState: StateFlow<Boolean> = _recoveredAsNew.map { routineId == null || it }
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, routineId == null)

    /** El aviso de «se guardará como nueva» se enseña una vez (no en cada giro). */
    var recoveredNoticeShown = false

    /** Rutina tal y como se abrió, para saber si hay cambios sin guardar al salir. */
    private var original: Routine = savedRoutine(KEY_ORIGINAL) ?: _routine.value
        set(value) {
            field = value
            savedStateHandle[KEY_ORIGINAL] = com.bestrong.core.io.Persistence.encodeRoutine(value)
        }
    val hasChanges: Boolean get() = _routine.value != original || pendingRange != null

    /** La rutina pedida ya no existe (borrada, enlace antiguo): la pantalla se cierra en vez de crear otra vacía. */
    private val _missing = MutableStateFlow(false)
    val missing: StateFlow<Boolean> = _missing.asStateFlow()

    init {
        savedStateHandle[KEY_ORIGINAL] = com.bestrong.core.io.Persistence.encodeRoutine(original)
        // Si la app se reabrió desde cero, las rutinas aún no estaban cargadas: las leemos de la BD
        // Con borrador recuperado, la rutina tiene que seguir existiendo (se pudo borrar con la app en segundo plano)
        // con lo escrito: así no se pierde y al guardar sale como rutina nueva
        if (draft != null && routineId != null) {
            viewModelScope.launch {
                if (repo.routine(routineId) == null) {
                    _recoveredAsNew.value = true
                    _routine.update { it.copy(id = com.bestrong.core.util.newId()) }
                }
            }
        }
        if (draft == null && routineId != null && _routine.value.id != routineId) {
            viewModelScope.launch {
                val stored = repo.routine(routineId)
                if (stored == null) _missing.value = true
                stored?.let {
                    _routine.value = it
                    original = it
                }
            }
        }
        viewModelScope.launch { _routine.collect { savedStateHandle[KEY_DRAFT] = com.bestrong.core.io.Persistence.encodeRoutine(it) } }
    }

    /** Une el ejercicio con el siguiente en superserie (o lo saca si ya lo está). */
    fun toggleSupersetWithNext(id: String) = _routine.update { r ->
        val i = r.exercises.indexOfFirst { it.id == id }
        if (i < 0 || i >= r.exercises.lastIndex) return@update r
        val a = r.exercises[i]
        val b = r.exercises[i + 1]
        if (a.supersetId != null && a.supersetId == b.supersetId) {
            // Separar: lo que va desde b forma su propio grupo (A | B-C), no se rompe todo
            val newGroup = com.bestrong.core.util.newId()
            r.copy(exercises = r.exercises.mapIndexed { j, e -> if (j > i && e.supersetId == a.supersetId) e.copy(supersetId = newGroup) else e }).normalizedSupersets()
        } else {
            // Unir: si los dos ya tenían superserie, el grupo de b entero pasa al de a (no se queda nadie suelto)
            val group = a.supersetId ?: b.supersetId ?: com.bestrong.core.util.newId()
            val joining = setOfNotNull(a.supersetId, b.supersetId)
            r.copy(
                exercises = r.exercises.map { if (it.id == a.id || it.id == b.id || it.supersetId in joining) it.copy(supersetId = group) else it },
            ).normalizedSupersets()
        }
    }

    fun rename(name: String) = _routine.update { it.copy(name = name) }

    /** Las rutinas guardadas, para sumar las series de toda la semana. */
    val storedRoutines: StateFlow<List<Routine>> = repo.routines

    /** Series por músculo que el usuario se propone como mínimo a la semana. */
    val weeklySetsTarget: Int get() = settingsStore.settings.value.weeklySetsTarget

    /** Gimnasios para elegir el de la rutina. */
    val gyms: List<com.bestrong.core.training.GymProfile> get() = settingsStore.settings.value.gyms

    /** 2 si las mancuernas se apuntan como total del par (como en el entreno y el historial); si no, 1. */
    fun weightFactor(exercise: com.bestrong.core.model.Exercise): Int =
        if (settingsStore.settings.value.dumbbellTotal && exercise.equipment == com.bestrong.core.model.Equipment.DUMBBELL) 2 else 1
    fun setGym(id: String?) = _routine.update { it.copy(gymId = id) }

    /** Pone o quita el día ISO [day] (1 = lunes … 7 = domingo) de la rutina. */
    fun toggleDay(day: Int) = _routine.update { it.withDayToggled(day) }
    fun setNotes(notes: String) = _routine.update { it.copy(notes = notes) }
    fun setEmoji(emoji: String?) = _routine.update { it.copy(emoji = emoji) }
    fun setFolder(folder: String) = _routine.update { it.copy(folder = folder.trim().ifEmpty { null }) }

    /** Biblioteca para el editor en tablero (Fold desplegado): integrada y propia, sin los ejercicios ocultos. */
    val library: StateFlow<List<com.bestrong.core.model.Exercise>> =
        kotlinx.coroutines.flow.combine(repo.exercises, settingsStore.settings) { all, s -> all.filterNot { it.id in s.hiddenExercises } }
            .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), repo.exercises.value)

    /** Carpetas que ya existen, para elegirlas sin volver a escribirlas. */
    val folders: List<String> get() = repo.routines.value.mapNotNull { it.folder?.takeIf(String::isNotBlank) }.distinct().sorted()

    fun addExercises(ids: List<String>) {
        val lookup = repo.previousSetsLookup.value
        _routine.update { r ->
            r.copy(
                exercises = r.exercises + ids.mapNotNull { repo.exercise(it) }.map { ex ->
                    val prev = lookup(ex.id)
                    // Las reps planificadas, no las hechas: hacer 10/8/7 en un 3×10 no baja el plan
                    val sets = if (prev.isNotEmpty()) {
                        prev.map { RoutineSet(it.weightKg, it.targetReps ?: it.reps, it.durationSec, it.type) }
                    } else {
                        RoutineSet.defaultsFor(ex.tracking)
                    }
                    RoutineExercise(exercise = ex, sets = sets)
                },
            )
        }
    }

    private fun updateExercise(id: String, block: (RoutineExercise) -> RoutineExercise) =
        _routine.update { r -> r.copy(exercises = r.exercises.map { if (it.id == id) block(it) else it }) }

    /** Rutina antes del último borrado y la de justo después (para «Deshacer» del aviso). */
    private var undo: Pair<Routine, Routine>? = null

    private val _removed = kotlinx.coroutines.flow.MutableSharedFlow<Int>(extraBufferCapacity = 1)

    /** Aviso de borrado (texto) para ofrecer «Deshacer»: un toque de más en ✕ no se lleva series, notas ni tempo. */
    val removed: kotlinx.coroutines.flow.SharedFlow<Int> = _removed

    fun removeExercise(id: String) = removeWithUndo(R.string.undo_exercise_deleted) { r -> r.copy(exercises = r.exercises.filterNot { it.id == id }).normalizedSupersets() }

    private fun removeWithUndo(message: Int, block: (Routine) -> Routine) {
        val before = _routine.value
        val after = block(before)
        if (after == before) return
        _routine.value = after
        undo = before to after
        _removed.tryEmit(message)
    }

    /** Deshace el último borrado si no se ha tocado nada desde entonces (si no, se perderían esos cambios). */
    fun undoRemove() {
        val (before, after) = undo ?: return
        undo = null
        if (_routine.value == after) _routine.value = before
    }

    /** Copia del ejercicio justo debajo (p. ej. un bloque de series de descarga), fuera de superserie. */
    fun duplicateExercise(id: String) = _routine.update { r ->
        val i = r.exercises.indexOfFirst { it.id == id }
        if (i < 0) return@update r
        // Después de toda su superserie (no en medio, que la partiría)
        val src = r.exercises[i]
        val end = src.supersetId?.let { g -> r.exercises.indexOfLast { it.supersetId == g } } ?: i
        r.copy(exercises = r.exercises.toMutableList().apply { add(end + 1, src.copy(id = com.bestrong.core.util.newId(), supersetId = null)) })
    }

    /** Flechas ↑/↓: un puesto, sin partir superseries (se mueven como bloque). */
    fun moveExercise(from: Int, to: Int) = _routine.update { r -> r.moveKeepingSupersets(from, down = to > from).normalizedSupersets() }

    fun addSet(id: String) = updateExercise(id) { re -> re.copy(sets = re.sets + (re.sets.lastOrNull() ?: RoutineSet())) }
    fun removeSet(id: String, index: Int) = removeWithUndo(R.string.undo_set_deleted) { r ->
        r.copy(exercises = r.exercises.map { re -> if (re.id == id) re.copy(sets = re.sets.filterIndexed { i, _ -> i != index }) else re })
    }
    fun updateSet(id: String, index: Int, block: (RoutineSet) -> RoutineSet) =
        updateExercise(id) { re -> re.copy(sets = re.sets.mapIndexed { i, s -> if (i == index) block(s) else s }) }
    fun setRest(id: String, seconds: Int) = updateExercise(id) { it.copy(restSeconds = seconds) }

    /** El mismo descanso en todos los ejercicios (una rutina nueva sale con el de serie en todos). */
    fun setRestForAll(seconds: Int) = _routine.update { r -> r.copy(exercises = r.exercises.map { it.copy(restSeconds = seconds) }) }
    fun setExerciseNotes(id: String, notes: String) = updateExercise(id) { it.copy(notes = notes) }

    private val _tempoVersion = MutableStateFlow(0)

    /** Cambia al poner el tempo a toda la rutina: los campos de cada ejercicio vuelven a leerlo. */
    val tempoVersion: StateFlow<Int> = _tempoVersion

    /** El mismo tempo (o ninguno, con null) en todos los ejercicios que no son de cardio. */
    fun setTempoForAll(tempo: String?) {
        val normalized = tempo?.let { Tempo.parse(it)?.toString() }
        _routine.update { r ->
            r.copy(exercises = r.exercises.map { if (it.exercise.tracking != com.bestrong.core.model.TrackingType.CARDIO) it.copy(tempo = normalized) else it })
        }
        _tempoVersion.value++
    }

    /** El mismo RPE objetivo (o ninguno) en todos los ejercicios de peso × reps de la rutina. */
    fun setTargetRpeForAll(rpe: Double?) = _routine.update { r ->
        r.copy(exercises = r.exercises.map { if (it.exercise.tracking == com.bestrong.core.model.TrackingType.WEIGHT_REPS) it.copy(targetRpe = rpe) else it })
    }

    /** RPE objetivo de las series efectivas; null lo quita. */
    fun setTargetRpe(id: String, rpe: Double?) = updateExercise(id) { it.copy(targetRpe = rpe) }

    /** Tempo («3-1-1-0»); vacío o no válido lo quita. */
    fun setTempo(id: String, tempo: String) = updateExercise(id) { it.copy(tempo = Tempo.parse(tempo)?.toString()) }

    /** Tipo de serie como en el entreno: normal → calentamiento → drop → al fallo → normal. */
    fun cycleSetType(id: String, index: Int) = updateSet(id, index) { s ->
        s.copy(
            type = when (s.type) {
                SetType.NORMAL -> SetType.WARMUP
                SetType.WARMUP -> SetType.DROP
                SetType.DROP -> SetType.FAILURE
                else -> SetType.NORMAL
            },
        )
    }

    /** Guardando: un doble toque no guarda (ni cierra la pantalla) dos veces. */
    private var busy = false

    fun save(onSaved: () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            val r = _routine.value
            repo.saveRoutine(r.copy(name = r.name.ifBlank { context.getString(R.string.routine_untitled) }))
            applyPendingRange()
            onSaved()
        }
    }

    fun delete(onDeleted: () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            repo.deleteRoutine(_routine.value.id)
            onDeleted()
        }
    }
}
