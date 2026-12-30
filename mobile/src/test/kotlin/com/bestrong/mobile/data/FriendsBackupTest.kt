package com.bestrong.mobile.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bestrong.core.io.Backup
import com.bestrong.core.io.BackupData
import com.bestrong.core.io.SharedProfile
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Los amigos y el id del perfil propio viajan en la copia completa y sobreviven a un cambio de móvil. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FriendsBackupTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before fun clear() {
        context.getSharedPreferences("friends", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun friendsAndProfileIdSurviveAPhoneChange() {
        val old = FriendsStore(context)
        val myId = old.myProfileId
        old.save(SharedProfile(id = "ana", name = "Ana", createdAtEpochMs = 10), nowEpochMs = 100)
        old.save(SharedProfile(id = "", name = "Luis", createdAtEpochMs = 20), nowEpochMs = 200)
        val file = Backup.encode(BackupData(friends = old.backup()))

        // Móvil nuevo: otro id y un perfil de Ana más nuevo que el de la copia
        clear()
        val fresh = FriendsStore(context)
        fresh.save(SharedProfile(id = "ana", name = "Ana nueva", createdAtEpochMs = 50), nowEpochMs = 300)
        val added = fresh.restoreBackup(Backup.decode(file).friends!!)

        assertEquals(1, added)
        assertEquals(myId, fresh.myProfileId)
        assertEquals(setOf("Ana nueva", "Luis"), fresh.friends.value.map { it.profile.name }.toSet())
        // Restaurar dos veces no duplica
        assertEquals(0, fresh.restoreBackup(Backup.decode(file).friends!!))
        assertEquals(2, FriendsStore(context).friends.value.size)
    }
}
