package com.bestrong.mobile

import android.os.Looper
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Routine
import com.bestrong.core.model.RoutineExercise
import com.bestrong.core.model.RoutineSet
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.nutrition.FoodEntry
import com.bestrong.core.nutrition.Meal
import com.bestrong.core.nutrition.NutritionTarget
import com.bestrong.mobile.di.WorkerEntryPoint
import com.bestrong.mobile.ui.TopLevel
import com.bestrong.mobile.ui.components.displayName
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
 * Capturas para la ficha de Google Play, en cada idioma de la ficha, con datos de ejemplo y en tema oscuro: Hoy, la serie,
 * el descanso, Progreso, Fuerza, Comida, la Biblioteca y la ficha de un ejercicio.
 * 411×822 dp a xxhdpi = 1233×2466 px (Play pide que el lado largo no pase del doble del corto).
 * Salen como play_<idioma>_<n>_<pestaña>.png; el flujo «Capturas de Play» las copia a fastlane/metadata/android/<idioma>/images.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h822dp-night-xxhdpi")
class PlayScreenshotsTest(private val qualifier: String, private val play: String) {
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

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun shot(n: Int, name: String) = captureScreenRoboImage("build/outputs/roborazzi/play_${play}_${n}_$name.png")

    private fun tab(tab: TopLevel) {
        compose.onAllNodesWithContentDescription(context.getString(tab.label))[0].performClick()
        settle(25)
    }

    private fun tapText(text: String) {
        compose.onAllNodes(hasText(text, substring = true) and hasClickAction())[0].performClick()
        settle(25)
    }

    /** Diez semanas de entrenos de torso y pierna, una rutina para hoy y lo comido hoy, con nombres en el idioma de la ficha. */
    private fun seed() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = EntryPointAccessors.fromApplication(app, WorkerEntryPoint::class.java).repository()
        val names = DEMO[play] ?: DEMO.getValue("en-US")
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        val bench = ExerciseLibrary.byId("bench_press")!!
        val squat = ExerciseLibrary.byId("squat")!!
        val row = ExerciseLibrary.byId("barbell_row")!!
        val ohp = ExerciseLibrary.byId("overhead_press") ?: bench
        // Dos sesiones por semana durante diez semanas, con la carga subiendo poco a poco (y algún récord)
        val workouts = (0 until 20).map { i ->
            // La última, ayer: la semana actual ya suma volumen y Hoy sigue ofreciendo la rutina del día
            val weeksAgo = 9 - i / 2
            val start = now - (weeksAgo * 7L + (1 - i % 2) * 3L + 1L) * day - 5_400_000L
            val w = 55.0 + i * 1.25
            fun sets(kg: Double, n: Int, reps: Int) = List(n) { WorkoutSet(weightKg = kg, reps = reps, completed = true, completedAtEpochMs = start + 150_000L * (it + 1)) }
            Workout(
                name = if (i % 2 == 0) names.upper else names.lower,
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
        // Peso corporal (~80 kg): con él sale el rango de fuerza en Progreso › Fuerza y en Tú
        repo.saveMeasurement(com.bestrong.core.model.BodyMeasurement(dateEpochMs = now - 2 * day, weightKg = 79.6))
        val today = java.time.LocalDate.now()
        fun rs(kg: Double, reps: Int, n: Int) = List(n) { RoutineSet(weightKg = kg, reps = reps) }
        repo.saveRoutine(
            Routine(
                name = names.upper,
                emoji = "💪",
                days = listOf(1, 4).plus(today.dayOfWeek.value).distinct().sorted(),
                exercises = listOf(
                    RoutineExercise(exercise = bench, sets = rs(80.0, 6, 4), restSeconds = 150),
                    RoutineExercise(exercise = row, sets = rs(67.5, 8, 3)),
                    RoutineExercise(exercise = ohp, sets = rs(47.5, 8, 3)),
                ),
            ),
        )
        repo.saveRoutine(Routine(name = names.lower, emoji = "🦵", days = listOf(2, 6), exercises = listOf(RoutineExercise(exercise = squat, sets = rs(110.0, 5, 4)))))
        val epochDay = today.toEpochDay()
        val morning = today.atTime(8, 15).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val noon = today.atTime(14, 5).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        repo.updateNutrition { log ->
            log.copy(
                customTarget = NutritionTarget(kcal = 2500, proteinG = 160, carbsG = 280, fatG = 75),
                entries = listOf(
                    FoodEntry(epochDay = epochDay, meal = Meal.BREAKFAST, name = names.breakfast, grams = 350.0, kcal = 520.0, proteinG = 32.0, carbsG = 68.0, fatG = 12.0, loggedAtEpochMs = morning),
                    FoodEntry(epochDay = epochDay, meal = Meal.LUNCH, name = names.lunch, grams = 450.0, kcal = 780.0, proteinG = 55.0, carbsG = 92.0, fatG = 18.0, loggedAtEpochMs = noon),
                ),
            )
        }
    }

    @Test
    fun play_tabs() {
        RuntimeEnvironment.setQualifiers("+$qualifier")
        compose.mainClock.autoAdvance = false
        scenario = ActivityScenario.launch(MainActivity::class.java)
        settle()
        seed()
        settle(40)
        // Orden de la ficha = orden de los nombres; el entreno va al final porque deja uno abierto
        shot(1, "hoy")
        tab(TopLevel.HISTORY)
        shot(4, "progreso")
        tapText(context.getString(com.bestrong.mobile.shared.R.string.enf_prog_strength))
        shot(5, "fuerza")
        tab(TopLevel.FOOD)
        shot(6, "comida")
        tab(TopLevel.EXERCISES)
        shot(7, "biblioteca")
        tapText(ExerciseLibrary.byId("bench_press")!!.displayName(context))
        shot(8, "ficha")
        compose.activityRule { it.onBackPressedDispatcher.onBackPressed() }
        tab(TopLevel.TRAIN)
        tapText(context.getString(com.bestrong.mobile.shared.R.string.enf_home_start))
        settle(20)
        shot(2, "serie")
        tapText(context.getString(com.bestrong.mobile.shared.R.string.enf_wo_done))
        settle(20)
        shot(3, "descanso")
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.activityRule(block: (MainActivity) -> Unit) {
        scenario?.onActivity(block)
        settle(20)
    }

    private class Demo(val upper: String, val lower: String, val breakfast: String, val lunch: String)

    companion object {
        private val DEMO = mapOf(
            "es-ES" to Demo("Torso A", "Pierna A", "Avena con yogur y fruta", "Pollo con arroz"),
            "en-US" to Demo("Upper A", "Lower A", "Oats with yogurt and fruit", "Chicken and rice"),
            "ca" to Demo("Tors A", "Cama A", "Civada amb iogurt i fruita", "Pollastre amb arròs"),
            "gl-ES" to Demo("Torso A", "Perna A", "Avea con iogur e froita", "Polo con arroz"),
            "de-DE" to Demo("Oberkörper A", "Beine A", "Haferflocken mit Joghurt und Obst", "Hähnchen mit Reis"),
            "fr-FR" to Demo("Haut du corps A", "Jambes A", "Flocons d’avoine, yaourt et fruits", "Poulet et riz"),
            "pt-PT" to Demo("Tronco A", "Pernas A", "Aveia com iogurte e fruta", "Frango com arroz"),
        )

        /** Calificador de Android → código del idioma en Play (y carpeta de fastlane). */
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{1}")
        fun languages() = listOf(
            arrayOf("es", "es-ES"),
            arrayOf("en", "en-US"),
            arrayOf("ca", "ca"),
            arrayOf("gl", "gl-ES"),
            arrayOf("de", "de-DE"),
            arrayOf("fr", "fr-FR"),
            arrayOf("pt", "pt-PT"),
        )
    }
}
