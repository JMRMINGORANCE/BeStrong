package com.bestrong.mobile.data

import android.content.Context
import androidx.core.content.edit
import com.bestrong.core.io.BackedUpFriend
import com.bestrong.core.io.FriendsBackup
import com.bestrong.core.io.ProfileLink
import com.bestrong.core.io.SharedProfile
import com.bestrong.core.util.newId
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Un amigo guardado: el último perfil suyo que abriste y cuándo. */
data class Friend(val key: String, val profile: SharedProfile, val openedAtEpochMs: Long)

/**
 * Amigos sin servidor: cada perfil que abres por enlace o QR se guarda en el móvil (el último de cada persona) para
 * volver a verlo desde Tú › Amigos. También guarda el id al azar con el que se reconoce tu propio perfil.
 */
@Singleton
class FriendsStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("friends", Context.MODE_PRIVATE)

    private val _friends = MutableStateFlow(read())
    val friends: StateFlow<List<Friend>> = _friends

    /** Id al azar de tu perfil (el mismo siempre en este móvil): un enlace nuevo tuyo actualiza el que tienen tus amigos. */
    val myProfileId: String
        @Synchronized get() = prefs.getString(KEY_MY_ID, null) ?: newId().also { prefs.edit { putString(KEY_MY_ID, it) } }

    private fun read(): List<Friend> = prefs.all.filterKeys { it.startsWith(PREFIX) }.mapNotNull { (k, v) ->
        val text = v as? String ?: return@mapNotNull null
        val opened = text.substringBefore('|').toLongOrNull() ?: 0L
        ProfileLink.fromJson(text.substringAfter('|'))?.let { Friend(k.removePrefix(PREFIX), it, opened) }
    }.sortedByDescending { it.openedAtEpochMs }

    /**
     * Guarda (o actualiza) el perfil de un amigo y devuelve su clave. Un enlace más viejo que el guardado de la misma
     * persona no lo pisa: solo cuenta como abierto ahora.
     */
    @Synchronized
    fun save(profile: SharedProfile, nowEpochMs: Long = System.currentTimeMillis()): String {
        val key = keyOf(profile)
        val current = _friends.value.firstOrNull { it.key == key }?.profile
        val keep = if (current != null && current.createdAtEpochMs > profile.createdAtEpochMs) current else profile
        prefs.edit { putString(PREFIX + key, "$nowEpochMs|" + ProfileLink.toJson(keep)) }
        _friends.value = read()
        return key
    }

    @Synchronized
    fun remove(key: String) {
        prefs.edit { remove(PREFIX + key) }
        _friends.value = read()
    }

    /** Amigos e id propio para la copia de seguridad. */
    fun backup(): FriendsBackup = FriendsBackup(
        myProfileId = myProfileId,
        friends = _friends.value.map { BackedUpFriend(it.key, it.openedAtEpochMs, it.profile) },
    )

    /**
     * Restaura una copia: el id propio de la copia sustituye al de este móvil (así tus amigos siguen reconociendo tus
     * enlaces) y los amigos se añaden sin pisar un perfil más nuevo de la misma persona. Devuelve cuántos amigos nuevos.
     */
    @Synchronized
    fun restoreBackup(backup: FriendsBackup): Int {
        val current = _friends.value.associateBy { it.key }
        var added = 0
        prefs.edit {
            backup.myProfileId?.takeIf { it.isNotBlank() }?.let { putString(KEY_MY_ID, it) }
            backup.friends.forEach { f ->
                val key = f.key.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(MAX_KEY).ifBlank { keyOf(f.profile) }
                val mine = current[key]
                if (mine == null) added++
                val profile = if (mine != null && mine.profile.createdAtEpochMs > f.profile.createdAtEpochMs) mine.profile else f.profile
                val opened = maxOf(mine?.openedAtEpochMs ?: 0L, f.openedAtEpochMs)
                putString(PREFIX + key, "$opened|" + ProfileLink.toJson(profile))
            }
        }
        _friends.value = read()
        return added
    }

    fun friend(key: String): Friend? = _friends.value.firstOrNull { it.key == key }

    /** Clave de un amigo: su id; los perfiles sin id, por el nombre. */
    fun keyOf(p: SharedProfile): String = p.id.ifBlank { "name_" + p.name.trim().lowercase() }.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(MAX_KEY)

    private companion object {
        const val PREFIX = "friend_"
        const val KEY_MY_ID = "my_profile_id"
        const val MAX_KEY = 64
    }
}
