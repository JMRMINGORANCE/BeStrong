package com.bestrong.mobile

import android.os.Looper
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.BodyMeasurement
import com.bestrong.core.model.Routine
import com.bestrong.core.model.RoutineExercise
import com.bestrong.core.model.RoutineSet
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.nutrition.FoodEntry
import com.bestrong.core.nutrition.Meal
import com.bestrong.core.nutrition.NutritionTarget
import com.bestrong.mobile.data.VisualStyle
import com.bestrong.mobile.di.WorkerEntryPoint
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Revisión pantalla a pantalla de Aurora claro (letra normal) y de Aurora oscuro con la letra a 1,5×, con datos de
 * ejemplo: Hoy, el entreno (serie, descanso, lista y resumen), Progreso (Historial, Cuerpo, Fuerza), Comida, Biblioteca
 * (rutinas, ejercicios y ficha), Tú, Ajustes, Medidas, Amigos, compartir perfil e Ideas.
 * Salen como <variante>_<n>_<pantalla>.png (variante = light o large).
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "es-w411dp-h891dp-xxhdpi")
class LightAndLargeFontTest(private val variant: String, private val style: VisualStyle, private val fontScale: Float) {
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

    private var n = 0

    private fun shot(name: String) {
        n++
        captureScreenRoboImage("build/outputs/roborazzi/${variant}_${n.toString().padStart(2, '0')}_$name.png")
    }

    private val entry get() = EntryPointAccessors.fromApplication(ApplicationProvider.getApplicationContext<android.app.Application>(), WorkerEntryPoint::class.java)

    private fun tab(label: String) {
        compose.onAllNodes(hasContentDescription(label) and hasClickAction())[0].performClick()
        settle(25)
    }

    private fun tapText(text: String, substring: Boolean = false) {
        compose.onAllNodes(hasText(text, substring = substring) and hasClickAction())[0].performClick()
        settle(25)
    }

    private fun scrollTo(text: String) {
        compose.mainClock.autoAdvance = true
        compose.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText(text))
        compose.mainClock.autoAdvance = false
        settle()
    }

    private fun back() {
        compose.onAllNodesWithContentDescription("Volver").onLast().performClick()
        settle(20)
    }

    private fun exists(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    /** Diez semanas de torso y pierna, una rutina para hoy, peso corporal y lo comido hoy (como las capturas de Play). */
    private fun seed() = runBlocking {
        val repo = entry.repository()
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        val bench = ExerciseLibrary.byId("bench_press")!!
        val squat = ExerciseLibrary.byId("squat")!!
        val row = ExerciseLibrary.byId("barbell_row")!!
        val ohp = ExerciseLibrary.byId("overhead_press") ?: bench
        val workouts = (0 until 20).map { i ->
            val weeksAgo = 9 - i / 2
            val start = now - (weeksAgo * 7L + (1 - i % 2) * 3L + 1L) * day - 5_400_000L
            val w = 55.0 + i * 1.25
            fun sets(kg: Double, n: Int, reps: Int) = List(n) { WorkoutSet(weightKg = kg, reps = reps, completed = true, completedAtEpochMs = start + 150_000L * (it + 1)) }
            Workout(
                name = if (i % 2 == 0) "Torso A" else "Pierna A",
                startedAtEpochMs = start,
                finishedAtEpochMs = start + 3_480_000L,
                exercises = if (i % 2 == 0) {
                    listOf(WorkoutExercise(exercise = bench, sets = sets(w, 4, 6)), WorkoutExercise(exercise = row, sets = sets(w * 0.85, 3, 8)), WorkoutExercise(exercise = ohp, sets = sets(w * 0.6, 3, 8)))
                } else {
                    listOf(WorkoutExercise(exercise = squat, sets = sets(w * 1.4, 4, 5)))
                },
            )
        }
        repo.saveWorkouts(workouts)
        repo.saveMeasurement(BodyMeasurement(dateEpochMs = now - 30 * day, weightKg = 81.2, waistCm = 86.0))
        repo.saveMeasurement(BodyMeasurement(dateEpochMs = now - 2 * day, weightKg = 79.6, waistCm = 84.5))
        val today = java.time.LocalDate.now()
        fun rs(kg: Double, reps: Int, n: Int) = List(n) { RoutineSet(weightKg = kg, reps = reps) }
        repo.saveRoutine(
            Routine(
                name = "Torso A",
                emoji = "💪",
                days = listOf(1, 4).plus(today.dayOfWeek.value).distinct().sorted(),
                exercises = listOf(
                    RoutineExercise(exercise = bench, sets = rs(80.0, 6, 4), restSeconds = 150),
                    RoutineExercise(exercise = row, sets = rs(67.5, 8, 3)),
                    RoutineExercise(exercise = ohp, sets = rs(47.5, 8, 3)),
                ),
            ),
        )
        repo.saveRoutine(Routine(name = "Pierna A", emoji = "🦵", days = listOf(2, 6), exercises = listOf(RoutineExercise(exercise = squat, sets = rs(110.0, 5, 4)))))
        val epochDay = today.toEpochDay()
        val morning = today.atTime(8, 15).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val noon = today.atTime(14, 5).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        repo.updateNutrition { log ->
            log.copy(
                customTarget = NutritionTarget(kcal = 2500, proteinG = 160, carbsG = 280, fatG = 75),
                entries = listOf(
                    FoodEntry(epochDay = epochDay, meal = Meal.BREAKFAST, name = "Avena con yogur y fruta", grams = 350.0, kcal = 520.0, proteinG = 32.0, carbsG = 68.0, fatG = 12.0, loggedAtEpochMs = morning),
                    FoodEntry(epochDay = epochDay, meal = Meal.LUNCH, name = "Pollo con arroz", grams = 450.0, kcal = 780.0, proteinG = 55.0, carbsG = 92.0, fatG = 18.0, loggedAtEpochMs = noon),
                ),
            )
        }
    }

    @Test
    fun screens() {
        RuntimeEnvironment.setFontScale(fontScale)
        entry.settings().update { it.copy(appearance = it.appearance.copy(style = style), displayName = "Ana") }
        compose.mainClock.autoAdvance = false
        scenario = ActivityScenario.launch(MainActivity::class.java)
        settle()
        seed()
        settle(40)
        shot("hoy")

        // Progreso: Historial, Cuerpo y Fuerza (con la tarjeta del rango)
        tab("Progreso")
        shot("progreso_historial")
        tapText("Cuerpo")
        shot("progreso_cuerpo")
        tapText("Fuerza")
        shot("progreso_fuerza")

        tab("Comida")
        shot("comida")

        // Biblioteca: rutinas, ejercicios y la ficha de uno
        tab("Biblioteca")
        tapText("Rutinas")
        shot("biblioteca_rutinas")
        tapText("Ejercicios")
        shot("biblioteca_ejercicios")
        compose.onNode(hasSetTextAction()).performTextInput("press banca")
        settle()
        tapText("Press banca")
        shot("ficha")
        back()

        // Tú, Ajustes, Medidas, Amigos, compartir perfil e Ideas
        tab("Tú")
        shot("tu")
        scrollTo("Medidas corporales")
        tapText("Medidas corporales")
        shot("medidas")
        back()
        scrollTo("Amigos")
        tapText("Amigos")
        shot("amigos")
        back()
        scrollTo("Compartir mi perfil")
        tapText("Compartir mi perfil")
        shot("compartir_perfil")
        back()
        compose.onAllNodes(hasContentDescription("Abrir ajustes") and hasClickAction())[0].click()
        shot("ajustes")
        back()
        if (!exists("Comunidad")) tab("Tú")
        scrollTo("Comunidad")
        tapText("Comunidad")
        shot("comunidad")
        tapText("Proponer una mejora")
        shot("ideas")
        while (compose.onAllNodesWithContentDescription("Hoy").fetchSemanticsNodes().isEmpty()) back()

        // El entreno: serie (modo gimnasio), descanso, lista y resumen
        tab("Hoy")
        tapText(scenarioString(com.bestrong.mobile.shared.R.string.enf_home_start))
        settle(20)
        shot("serie")
        tapText(scenarioString(com.bestrong.mobile.shared.R.string.enf_wo_done))
        settle(20)
        shot("descanso")
        compose.onAllNodes(hasContentDescription("Ver lista") and hasClickAction()).fetchSemanticsNodes().takeIf { it.isNotEmpty() }?.let {
            compose.onAllNodes(hasContentDescription("Ver lista") and hasClickAction())[0].click()
        }
        shot("lista")
        compose.onAllNodes(hasText("Terminar") and hasClickAction())[0].click()
        compose.onAllNodes(hasText("Terminar") and hasClickAction()).fetchSemanticsNodes().takeIf { it.size > 1 }?.let {
            compose.onAllNodes(hasText("Terminar") and hasClickAction())[1].click()
        }
        settle(30)
        shot("resumen")
    }

    private fun SemanticsNodeInteraction.click() {
        performClick()
        settle(25)
    }

    private fun scenarioString(id: Int) = ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants() = listOf(
            arrayOf<Any>("light", VisualStyle.AURORA_CLARO, 1.0f),
            arrayOf<Any>("large", VisualStyle.AURORA, 1.5f),
        )
    }
}
