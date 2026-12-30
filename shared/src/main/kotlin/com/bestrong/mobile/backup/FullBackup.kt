package com.bestrong.mobile.backup

import com.bestrong.core.io.BackupData
import com.bestrong.mobile.data.BeStrongRepository
import com.bestrong.mobile.data.ExerciseMediaStore
import com.bestrong.mobile.data.FriendsStore
import com.bestrong.mobile.data.SettingsStore
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Copia completa: lo de la base de datos (historial, rutinas, ejercicios, medidas, programa activo)
 * más ajustes, notas de técnica y amigos, que se guardan fuera de ella (la planificación de copias antiguas se ignora).
 */
@Singleton
class FullBackup @Inject constructor(
    private val repo: BeStrongRepository,
    private val settings: SettingsStore,
    private val media: ExerciseMediaStore,
    private val friends: FriendsStore,
) {
    suspend fun data(): BackupData = repo.backupData().copy(
        settings = settings.backupJson(),
        techniqueNotes = media.allNotes(),
        friends = friends.backup(),
    )

    /** Añade lo que falte (no borra nada); los ajustes de la copia sustituyen a los actuales. Devuelve cuántos elementos se añadieron. */
    suspend fun restore(data: BackupData): Int {
        val added = repo.restore(data)
        data.settings?.let { settings.restoreBackup(it) }
        val friendsAdded = data.friends?.let { friends.restoreBackup(it) } ?: 0
        return added + friendsAdded + (data.techniqueNotes?.let { media.restoreNotes(it) } ?: 0)
    }
}
