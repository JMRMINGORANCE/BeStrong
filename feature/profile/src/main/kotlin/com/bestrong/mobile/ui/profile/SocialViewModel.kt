package com.bestrong.mobile.ui.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bestrong.core.io.ProfileLink
import com.bestrong.core.io.SharedProfile
import com.bestrong.core.io.SharedWorkout
import com.bestrong.core.model.Routine
import com.bestrong.mobile.data.BeStrongRepository
import com.bestrong.mobile.data.Friend
import com.bestrong.mobile.data.FriendsStore
import com.bestrong.mobile.data.SettingsStore
import com.bestrong.mobile.shared.R
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Páginas de la pantalla social (parte de la ruta de navegación). */
object SocialPages {
    const val SHARE = "share"
    const val FRIENDS = "friends"
}

/** Tu perfil para compartir (con su enlace ya recortado para el QR). */
data class MyProfile(val profile: SharedProfile, val link: String)

/** Social sin servidor: compartir tu perfil por enlace o QR y ver (y copiar) los entrenos de tus amigos. */
@HiltViewModel
class SocialViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: BeStrongRepository,
    private val settingsStore: SettingsStore,
    private val friendsStore: FriendsStore,
) : ViewModel() {

    val name: StateFlow<String> = settingsStore.settings.map { it.displayName }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsStore.settings.value.displayName)

    /** Cuándo se instaló la app (la primera vez), para «Entrena desde». */
    private val installTime: Long? by lazy {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime }.getOrNull()?.takeIf { it > 0 }
    }

    /** Tu perfil y su enlace; null mientras no hayas puesto tu nombre. */
    val myProfile: StateFlow<MyProfile?> = combine(
        repo.history,
        name,
        repo.measurements,
        settingsStore.settings.map { it.sex }.distinctUntilChanged(),
    ) { history, n, measures, sex ->
        if (n.isBlank()) return@combine null
        // El rango por levantamientos viaja en el enlace (con el último peso apuntado)
        val bodyWeight = measures.sortedByDescending { it.dateEpochMs }.firstNotNullOfOrNull { it.weightKg }
        val rank = com.bestrong.core.stats.StrengthRank.summary(history, bodyWeight, sex)?.overall
        val profile = ProfileLink.fit(ProfileLink.build(friendsStore.myProfileId, n, history, System.currentTimeMillis(), ZoneId.systemDefault(), installTime, rank?.name))
        MyProfile(profile, ProfileLink.encode(profile))
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    val friends: StateFlow<List<Friend>> = friendsStore.friends

    /** Tu historial, para comparar con el perfil de un amigo. */
    val history: StateFlow<List<com.bestrong.core.model.Workout>> = repo.history

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    /** El amigo que se está viendo (clave de [FriendsStore]). */
    val openFriend = MutableStateFlow<String?>(null)

    fun setName(value: String) = settingsStore.update { it.copy(displayName = value.trim().take(MAX_NAME)) }

    /**
     * Un enlace de perfil recibido (abierto, escaneado o pegado): se guarda en Amigos (o actualiza el que había) y se
     * abre. Si no se puede leer o es el tuyo, se dice.
     */
    fun importLink(link: String) {
        val profile = ProfileLink.decode(link)
        when {
            profile == null -> _messages.tryEmit(context.getString(R.string.social_invalid_link))
            profile.id.isNotEmpty() && profile.id == friendsStore.myProfileId -> _messages.tryEmit(context.getString(R.string.social_own_profile))
            else -> {
                val known = friendsStore.friend(friendsStore.keyOf(profile)) != null
                openFriend.value = friendsStore.save(profile)
                if (!known) _messages.tryEmit(context.getString(R.string.social_friend_saved, profile.name))
            }
        }
    }

    fun removeFriend(key: String) {
        friendsStore.remove(key)
        if (openFriend.value == key) openFriend.value = null
    }

    /**
     * La rutina de un entreno de un amigo, con tus ejercicios: uno propio suyo que tienes con el mismo nombre y tipo
     * pasa a ser el tuyo (como al importar una rutina por enlace).
     */
    fun routineOf(workout: SharedWorkout): Routine {
        val routine = workout.toRoutine()
        val byName = repo.exercises.value.associateBy { it.name.trim().lowercase() }
        return routine.copy(
            exercises = routine.exercises.map { re ->
                if (repo.exercise(re.exercise.id) != null) {
                    re
                } else {
                    byName[re.exercise.name.trim().lowercase()]?.takeIf { it.tracking == re.exercise.tracking }?.let { re.copy(exercise = it) } ?: re
                }
            },
        )
    }

    /** Copia el entreno como rutina nueva en «Mis rutinas» (sus ejercicios propios pasan a tu biblioteca). */
    fun copyAsRoutine(workout: SharedWorkout) = viewModelScope.launch {
        val routine = withOwnExercises(workout)
        repo.saveRoutine(routine)
        _messages.tryEmit(context.getString(R.string.social_routine_copied, routine.name))
    }

    /** Para empezar el entreno de un amigo: la rutina, con sus ejercicios propios ya en tu biblioteca. */
    fun startWorkout(workout: SharedWorkout, onReady: (Routine) -> Unit) = viewModelScope.launch {
        onReady(withOwnExercises(workout))
    }

    private suspend fun withOwnExercises(workout: SharedWorkout): Routine {
        val routine = routineOf(workout)
        routine.exercises.map { it.exercise }.distinctBy { it.id }.filter { repo.exercise(it.id) == null }
            .forEach { repo.saveCustomExercise(it.copy(isCustom = true)) }
        return routine
    }

    private companion object {
        const val MAX_NAME = 40
        const val STOP_MS = 5_000L
    }
}
