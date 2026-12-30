package com.bestrong.mobile

import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.bestrong.core.io.ProfileLink
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Exercise
import com.bestrong.core.model.MuscleGroup
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.mobile.di.WorkerEntryPoint
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dagger.hilt.android.EntryPointAccessors
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Social sin servidor: el perfil de un amigo abierto por enlace (y copiar su entreno) y «Compartir mi perfil», con capturas. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "es-w411dp-h891dp-night-xxhdpi")
class SocialScreenshotTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun settle(rounds: Int = 15) {
        repeat(rounds) {
            compose.mainClock.advanceTimeBy(100)
            Thread.sleep(30)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    private fun shot(name: String) = captureScreenRoboImage("build/outputs/roborazzi/$name.png")

    private val entry get() = EntryPointAccessors.fromApplication(ApplicationProvider.getApplicationContext<android.app.Application>(), WorkerEntryPoint::class.java)

    private fun scrollTo(text: String) {
        compose.mainClock.autoAdvance = true
        compose.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText(text, ignoreCase = true))
        compose.mainClock.autoAdvance = false
        settle()
    }

    /** Seis semanas de torso/pierna, con un ejercicio propio, empezando hace [daysAgo] días. */
    private fun sampleHistory(upper: String, lower: String): List<Workout> {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        val bench = ExerciseLibrary.byId("bench_press")!!
        val squat = ExerciseLibrary.byId("squat")!!
        val row = ExerciseLibrary.byId("barbell_row")!!
        val landmine = Exercise(id = "custom_landmine", name = "Press Landmine", primaryMuscle = MuscleGroup.SHOULDERS, isCustom = true)
        return (0 until 12).map { i ->
            val start = now - (40 - i * 3L) * day
            val w = 60.0 + i * 1.25
            fun sets(kg: Double, n: Int, reps: Int) = List(n) { WorkoutSet(weightKg = kg, reps = reps, completed = true) }
            Workout(
                name = if (i % 2 == 1) upper else lower,
                startedAtEpochMs = start,
                finishedAtEpochMs = start + 3_600_000L,
                exercises = if (i % 2 == 1) {
                    listOf(WorkoutExercise(exercise = bench, sets = sets(w, 4, 6)), WorkoutExercise(exercise = row, sets = sets(w * 0.85, 3, 8)), WorkoutExercise(exercise = landmine, sets = sets(25.0, 3, 10)))
                } else {
                    listOf(WorkoutExercise(exercise = squat, sets = sets(w * 1.4, 4, 5) + WorkoutSet(weightKg = w * 1.5, reps = 3, completed = true)))
                },
            )
        }
    }

    @Test
    fun friendProfileFromLink() {
        val friend = ProfileLink.build("friend-lucia", "Lucía", sampleHistory("Torso fuerza", "Pierna"), System.currentTimeMillis(), ZoneId.systemDefault())
        val link = ProfileLink.encode(friend)
        assertTrue(link.length <= ProfileLink.MAX_LINK_CHARS)
        compose.mainClock.autoAdvance = false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).setClass(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
        scenario = ActivityScenario.launch(intent)
        settle(40)
        assertNotNull(compose.onNodeWithText("Perfil de Lucía").fetchSemanticsNode())
        shot("social_friend_profile")
        scrollTo("Copiar como rutina")
        shot("social_friend_workouts")
        compose.onAllNodesWithText("Copiar como rutina")[0].performClick()
        settle(20)
        val routines = runBlocking { entry.repository().routinesOnce() }
        assertEquals(listOf("Torso fuerza"), routines.map { it.name })
        // Su ejercicio propio pasa a tu biblioteca
        assertNotNull(entry.repository().exercise("custom_landmine"))
        // Atrás: la lista de Amigos, con Lucía guardada
        compose.onNode(hasContentDescription("Volver") and hasClickAction()).performClick()
        settle(20)
        assertNotNull(compose.onNodeWithText("Lucía").fetchSemanticsNode())
        shot("social_friends")
    }

    @Test
    fun compareWithFriendAndChallenge() {
        // Enlace de Lucía de hace 3 días: la comparación lo dice y pide uno nuevo
        val linkAt = System.currentTimeMillis() - 3 * 86_400_000L
        val friend = ProfileLink.build("friend-lucia", "Lucía", sampleHistory("Torso fuerza", "Pierna"), linkAt, ZoneId.systemDefault())
        assertTrue(friend.weeks.isNotEmpty())
        // Lo tuyo: lo mismo más dos sesiones esta semana (hoy y ayer): vas por delante
        val bench = ExerciseLibrary.byId("bench_press")!!
        val now = System.currentTimeMillis()
        val recent = (0..1).map { d ->
            val start = now - d * 86_400_000L - 3_600_000L
            Workout(name = "Hoy $d", startedAtEpochMs = start, finishedAtEpochMs = start + 1_800_000L, exercises = listOf(WorkoutExercise(exercise = bench, sets = List(3) { WorkoutSet(weightKg = 80.0, reps = 6, completed = true) })))
        }
        runBlocking { entry.repository().saveWorkouts(sampleHistory("Torso A", "Pierna A").drop(2) + recent) }
        entry.settings().update { it.copy(displayName = "Ana") }
        compose.mainClock.autoAdvance = false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(ProfileLink.encode(friend))).setClass(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
        scenario = ActivityScenario.launch(intent)
        settle(40)
        compose.onNodeWithText("Comparar").performClick()
        settle(20)
        assertNotNull(compose.onNodeWithText("Datos de hace 3 días · pídele un enlace nuevo").fetchSemanticsNode())
        assertNotNull(compose.onNodeWithText("Reto de la semana", ignoreCase = true).fetchSemanticsNode())
        assertNotNull(compose.onNodeWithText("Vas por delante").fetchSemanticsNode())
        shot("social_compare_week")
        // El reto por volumen: cambia el marcador
        compose.onAllNodesWithText("Volumen")[0].performClick()
        settle()
        assertNotNull(compose.onNodeWithText("Compartir reto").fetchSemanticsNode())
        shot("social_compare_volume")
        scrollTo("Mejor 1RM estimado")
        shot("social_compare_lifts")
    }

    @Test
    fun shareMyProfile() {
        compose.mainClock.autoAdvance = false
        scenario = ActivityScenario.launch(MainActivity::class.java)
        settle()
        runBlocking { entry.repository().saveWorkouts(sampleHistory("Torso A", "Pierna A")) }
        settle(30)
        compose.onAllNodes(hasContentDescription("Tú") and hasClickAction())[0].performClick()
        settle(20)
        scrollTo("Compartir mi perfil")
        compose.onNodeWithText("Compartir mi perfil").performClick()
        settle(20)
        // La primera vez pide el nombre
        shot("social_share_name")
        compose.onNode(hasSetTextAction()).performTextInput("Ana")
        settle()
        compose.onNodeWithText("Guardar").performClick()
        settle(40)
        assertEquals("Ana", entry.settings().settings.value.displayName)
        shot("social_share_profile")
        scrollTo("Compartir enlace")
        shot("social_share_qr")
        assertNotNull(compose.onNodeWithText("Compartir imagen").fetchSemanticsNode())
    }
}
