package com.bestrong.mobile

import android.os.Looper
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.window.layout.FoldingFeature
import androidx.window.testing.layout.FoldingFeature
import androidx.window.testing.layout.TestWindowLayoutInfo
import androidx.window.testing.layout.WindowLayoutInfoPublisherRule
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.util.WeightUnit
import com.bestrong.mobile.share.WorkoutShareCard
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Pruebas de interfaz en JVM (Robolectric) con capturas (Roborazzi) en los tamaños del
 * Galaxy Z Fold: pantalla exterior (plegado), interior (desplegado) y modo mesa.
 * Las capturas quedan en mobile/build/outputs/roborazzi y la CI las sube como artefacto.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
@OptIn(ExperimentalRoborazziApi::class)
class UiFlowTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    private val publisher = WindowLayoutInfoPublisherRule()

    @get:Rule
    val rules: TestRule = RuleChain.outerRule(publisher).around(compose)

    /** Deja avanzar la UI, Room (hilos reales) y el looper principal. */
    private fun settle(rounds: Int = 15) {
        repeat(rounds) {
            compose.mainClock.advanceTimeBy(100)
            Thread.sleep(30)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    /**
     * Como [settle], pero hasta que aparezca [text] (o pasen [timeoutMs]): tras una escritura en Room el flujo
     * puede tardar más que unas rondas fijas si la máquina va cargada.
     */
    private fun settleUntil(text: String, timeoutMs: Long = 10_000) {
        val end = System.currentTimeMillis() + timeoutMs
        while (compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() && System.currentTimeMillis() < end) settle(1)
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")

    private fun startEmptyWorkoutWithBench() {
        compose.mainClock.autoAdvance = false
        settle()
        compose.onNodeWithText("Entrenamiento vacío").performClick()
        settle()
        compose.onNodeWithText("Añadir ejercicios").performClick()
        settle()
        compose.onNode(hasSetTextAction()).performTextInput("press banca")
        settle()
        compose.onNodeWithText("Press banca").performClick()
        settle(3)
        compose.onNode(hasText("Añadir 1"), useUnmergedTree = true).performClick()
        settle()
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun home_folded() {
        compose.mainClock.autoAdvance = false
        settle()
        assertNotNull(compose.onNodeWithText("Entrenamiento vacío").fetchSemanticsNode())
        shot("home_folded")
    }

    @Test
    @Config(qualifiers = "es-w884dp-h1104dp-xhdpi")
    fun home_unfolded() {
        compose.mainClock.autoAdvance = false
        settle()
        shot("home_unfolded")
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun workout_flow_folded() {
        startEmptyWorkoutWithBench()
        assertNotNull(compose.onNodeWithText("Press banca").fetchSemanticsNode())
        shot("workout_folded")
        compose.onNodeWithContentDescription("Biblioteca").assertDoesNotExistCompat()
    }

    @Test
    @Config(qualifiers = "es-w884dp-h1104dp-xhdpi")
    fun workout_unfolded() {
        startEmptyWorkoutWithBench()
        shot("workout_unfolded")
    }

    @Test
    @Config(qualifiers = "es-w884dp-h1104dp-xhdpi")
    fun workout_tabletop() {
        startEmptyWorkoutWithBench()
        val fold = FoldingFeature(
            activity = compose.activity,
            state = FoldingFeature.State.HALF_OPENED,
            orientation = FoldingFeature.Orientation.HORIZONTAL,
        )
        publisher.overrideWindowLayoutInfo(TestWindowLayoutInfo(listOf(fold)))
        settle()
        shot("workout_tabletop")
    }

    @Test
    @Config(qualifiers = "es-w884dp-h1104dp-xhdpi")
    fun exercises_unfolded() {
        compose.mainClock.autoAdvance = false
        settle()
        compose.onAllNodes(hasClickAction() and (hasContentDescription("Biblioteca") or hasText("Biblioteca")))[0].performClick()
        settle()
        compose.onNode(hasSetTextAction()).performTextInput("sentadilla")
        settle()
        compose.onNodeWithText("Sentadilla").performClick()
        settle()
        shot("exercises_unfolded")
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun programs_folded() {
        compose.mainClock.autoAdvance = false
        settle()
        openPrograms()
        settle()
        // Con un diálogo hay dos raíces: se captura la pantalla entera
        captureScreenRoboImage("build/outputs/roborazzi/programs_folded.png")
        // Con más programas el elegido queda abajo: el desplazamiento necesita que avance el reloj
        compose.mainClock.autoAdvance = true
        programsList().performScrollToNode(hasText("Full Body 3 días"))
        compose.onNodeWithText("Full Body 3 días").performClick()
        compose.mainClock.autoAdvance = false
        settleUntil("Full Body 3 días · A")
        // Aparece en «Te toca» y en la lista de rutinas
        assertTrue(compose.onAllNodesWithText("Full Body 3 días · A").fetchSemanticsNodes().isNotEmpty())
        shot("programs_added_folded")
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun pause_substitute_undo() {
        startEmptyWorkoutWithBench()
        // El entreno se abre en modo gimnasio: la lista de series está en «Ver lista»
        compose.onNodeWithContentDescription("Ver lista").performClick()
        settle()
        // Pausa: el cronómetro se detiene y aparece el aviso
        compose.onNodeWithContentDescription("Pausar entreno").performClick()
        settle()
        assertNotNull(compose.onNodeWithText("Entreno en pausa").fetchSemanticsNode())
        shot("workout_paused_folded")
        compose.onNodeWithText("Entreno en pausa").performClick()
        settle()
        // Cambiar de ejercicio por una alternativa del mismo músculo
        compose.onNodeWithContentDescription("Opciones de Press banca").performClick()
        settle()
        compose.onNodeWithText("Cambiar por otro ejercicio").performClick()
        settle()
        captureScreenRoboImage("build/outputs/roborazzi/substitute_folded.png")
        compose.onNodeWithText("Press banca con mancuernas").performClick()
        settle()
        assertTrue(compose.onAllNodesWithText("Press banca con mancuernas").fetchSemanticsNodes().isNotEmpty())
        // Quitar el ejercicio y deshacer
        compose.onNodeWithContentDescription("Opciones de Press banca con mancuernas").performClick()
        settle()
        compose.onNodeWithText("Quitar ejercicio").performClick()
        settle()
        compose.onNodeWithText("Deshacer").performClick()
        settle(20)
        assertTrue(compose.onAllNodesWithText("Press banca con mancuernas").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun step_bar_autofills_following_sets() {
        startEmptyWorkoutWithBench()
        // El entreno se abre en modo gimnasio: la lista de series está en «Ver lista»
        compose.onNodeWithContentDescription("Ver lista").performClick()
        settle()
        // Al tocar el peso aparece la barra ±; sumar en la primera serie rellena las siguientes
        compose.onAllNodes(hasContentDescription("Peso en kg"))[0].performClick()
        settle()
        compose.onNodeWithContentDescription("Sumar 2,5 kg").performClick()
        settle()
        compose.onNodeWithContentDescription("Sumar 2,5 kg").performClick()
        settle()
        shot("step_bar_folded")
        // Press banca sin historial empieza con la barra vacía (20 kg): 20 + 2,5 + 2,5 = 25 en las tres series
        assertEquals(3, compose.onAllNodes(hasContentDescription("Peso en kg") and hasText("25")).fetchSemanticsNodes().size)
    }

    /** Biblioteca → Rutinas: «Programas listos» abre los clásicos de Entrenar (antes era un hueco del rediseño). */
    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun library_ready_programs() {
        compose.mainClock.autoAdvance = false
        settle()
        compose.onAllNodes(hasClickAction() and (hasContentDescription("Biblioteca") or hasText("Biblioteca")))[0].performClick()
        settle()
        compose.onNodeWithText("Rutinas").performClick()
        settle()
        shot("library_routines_programs")
        compose.onNodeWithText("Programas listos").performClick()
        settle(30)
        assertNotNull(compose.onNodeWithText("Programas clásicos").fetchSemanticsNode())
        shot("library_ready_programs_open")
    }

    /** Hoy: el aviso inteligente (falta una sesión para el objetivo semanal) en su tarjeta, y descartarlo. */
    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun home_nudge_card() {
        compose.mainClock.autoAdvance = false
        settle()
        val entry = dagger.hilt.android.EntryPointAccessors.fromApplication(compose.activity.application, com.bestrong.mobile.di.WorkerEntryPoint::class.java)
        val bench = ExerciseLibrary.byId("bench_press")!!
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.LocalDate.now(zone)
        val monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        // Dos sesiones esta semana antes de hoy (o la semana pasada si hoy es lunes: entonces el aviso no sale)
        val days = (1..2).map { today.minusDays(it.toLong()) }.filter { !it.isBefore(monday) }
        val workouts = days.map { d ->
            val start = d.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
            Workout(name = "Torso", startedAtEpochMs = start, finishedAtEpochMs = start + 3_600_000L, exercises = listOf(WorkoutExercise(exercise = bench, sets = List(3) { WorkoutSet(weightKg = 60.0, reps = 8, completed = true) })))
        }
        kotlinx.coroutines.runBlocking { entry.repository().saveWorkouts(workouts) }
        entry.settings().update { it.copy(weeklyGoal = days.size + 1) }
        settleUntil("Te falta 1 sesión para tu objetivo semanal")
        if (days.isEmpty()) return
        compose.mainClock.autoAdvance = true
        compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction())[0].performScrollToNode(hasText("Te falta 1 sesión para tu objetivo semanal"))
        compose.mainClock.autoAdvance = false
        settle()
        shot("home_nudge_card")
        compose.onNodeWithContentDescription("Descartar aviso").performClick()
        settle(10)
        assertTrue(compose.onAllNodesWithText("Te falta 1 sesión para tu objetivo semanal").fetchSemanticsNodes().isEmpty())
    }

    /** Selector con dos marcados y «Añadir como superserie»: entran juntos en una superserie. */
    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun picker_adds_superset() {
        compose.mainClock.autoAdvance = false
        settle()
        compose.onNodeWithText("Entrenamiento vacío").performClick()
        settle()
        compose.onNodeWithText("Añadir ejercicios").performClick()
        settle()
        compose.onNode(hasSetTextAction()).performTextInput("press banca")
        settle()
        compose.onNodeWithText("Press banca").performClick()
        settle(3)
        compose.onNode(hasSetTextAction()).performTextReplacement("sentadilla")
        settle()
        compose.onNodeWithText("Sentadilla").performClick()
        settle(3)
        compose.onNodeWithText("Añadir como superserie").performClick()
        settle(3)
        captureScreenRoboImage("build/outputs/roborazzi/picker_superset.png")
        compose.onNode(hasText("Añadir 2"), useUnmergedTree = true).performClick()
        settle(20)
        val entry = dagger.hilt.android.EntryPointAccessors.fromApplication(compose.activity.application, com.bestrong.mobile.di.WorkerEntryPoint::class.java)
        val groups = kotlinx.coroutines.runBlocking { entry.repository().activeOnce() }!!.exercises.map { it.supersetId }
        assertEquals(2, groups.size)
        assertNotNull(groups[0])
        assertEquals(groups[0], groups[1])
    }

    /** Sin rutinas el botón de programas queda bajo la ilustración: se desplaza con el reloj en marcha. */
    private fun openPrograms() {
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Crear mi programa").performScrollTo()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Crear mi programa").performClick()
    }

    /** Lista del diálogo de programas (la rejilla de Inicio también es desplazable). */
    private fun programsList() = compose.onNode(hasTestTag("programs_list"))

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun generated_program_folded() {
        compose.mainClock.autoAdvance = false
        settle()
        openPrograms()
        settle()
        // Objetivo y días: el programa a medida cambia al momento
        compose.onNodeWithText("Perder grasa").performClick()
        compose.mainClock.autoAdvance = true
        // Cuántos días a la semana: 4 deja el programa en cuatro rutinas
        programsList().performScrollToNode(hasText("4"))
        compose.onNodeWithText("4").performClick()
        compose.mainClock.autoAdvance = false
        settle()
        captureScreenRoboImage("build/outputs/roborazzi/builder_folded.png")
        compose.onNodeWithText("Crear programa").performClick()
        settle(25)
        // Sus cuatro rutinas, juntas en la carpeta del programa
        assertTrue(compose.onAllNodesWithText("Perder grasa · 4 días", substring = true).fetchSemanticsNodes().isNotEmpty())
        shot("generated_added_folded")
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun periodized_program_today() {
        compose.mainClock.autoAdvance = false
        settle()
        openPrograms()
        settle()
        compose.mainClock.autoAdvance = true
        programsList().performScrollToNode(hasText("5/3/1 Boring But Big"))
        compose.onNodeWithText("5/3/1 Boring But Big").performClick()
        compose.mainClock.autoAdvance = false
        settle()
        // Sin TM en todos los básicos no se puede empezar
        compose.onNodeWithText("Empezar programa").assertIsNotEnabled()
        val tmFields = compose.onAllNodes(hasSetTextAction() and hasText("TM ", substring = true))
        repeat(tmFields.fetchSemanticsNodes().size) { tmFields[it].performTextReplacement("100") }
        // TM del press militar
        compose.onNode(hasSetTextAction() and hasText("TM Press militar", substring = true)).performTextReplacement("60")
        settle()
        shot("program_setup_folded")
        compose.onNodeWithText("Empezar programa").performClick()
        settleUntil("40–50 kg")
        // Semana 1 del 5/3/1 con TM 60: 65/75/85 % → de 40 a 50 kg
        assertNotNull(compose.onNodeWithText("40–50 kg").fetchSemanticsNode())
        shot("today_folded")
        compose.onAllNodesWithText("Empezar")[0].performClick()
        settle()
        assertTrue(compose.onAllNodesWithText("Press militar", substring = true).fetchSemanticsNodes().isNotEmpty())
        shot("today_workout_folded")
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun share_card() {
        compose.mainClock.autoAdvance = false
        settle()
        val bench = ExerciseLibrary.byId("bench_press")!!
        val squat = ExerciseLibrary.byId("squat")!!
        val start = 1_760_000_000_000L
        val w = Workout(
            name = "Empuje",
            startedAtEpochMs = start,
            finishedAtEpochMs = start + 62 * 60_000,
            exercises = listOf(
                WorkoutExercise(exercise = bench, sets = List(4) { WorkoutSet(weightKg = 80.0, reps = 8, completed = true) }),
                WorkoutExercise(exercise = squat, sets = List(3) { WorkoutSet(weightKg = 100.0, reps = 5, completed = true) }),
            ),
            avgHeartRate = 128,
            calories = 410,
        )
        val bmp = WorkoutShareCard.render(compose.activity, w, emptyList(), WeightUnit.KG)
        bmp.captureRoboImage("build/outputs/roborazzi/share_card.png")
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun monthly_report() {
        compose.mainClock.autoAdvance = false
        settle()
        val month = java.time.YearMonth.of(2026, 9)
        val summary = com.bestrong.core.stats.PeriodSummary(
            workouts = 13,
            volume = 84_250.0,
            sets = 260,
            durationSec = 13 * 3_900L,
            records = emptyList(),
            volumeChange = 0.12,
            topExercises = listOf("squat" to 21_000.0, "bench_press" to 15_500.0, "deadlift" to 12_000.0),
        )
        val days = setOf(1, 3, 5, 8, 10, 12, 15, 17, 19, 22, 24, 26, 29).map { month.atDay(it) }.toSet()
        com.bestrong.mobile.share.MonthlyReport.render(compose.activity, month, summary, days, WeightUnit.KG)
            .captureRoboImage("build/outputs/roborazzi/monthly_report.png")
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-xxhdpi")
    fun profile_folded() {
        compose.mainClock.autoAdvance = false
        settle()
        compose.onAllNodesWithContentDescription("Tú")[0].performClick()
        settle()
        shot("profile_folded")
        // Ajustes en tema claro: el menú y la pantalla de permisos
        compose.onNodeWithText("Ajustes").performClick()
        settle()
        shot("settings_folded")
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Permisos y conexiones").performScrollTo()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Permisos y conexiones").performClick()
        settle()
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/outputs/roborazzi/permissions_folded.png")
    }
}

/** Misma app en inglés: comprueba que la traducción se aplica. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class UiEnglishTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun settle(rounds: Int = 15) {
        repeat(rounds) {
            compose.mainClock.advanceTimeBy(100)
            Thread.sleep(30)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    @Test
    @Config(qualifiers = "en-w411dp-h891dp-xxhdpi")
    fun workout_folded_en() {
        compose.mainClock.autoAdvance = false
        settle()
        compose.onNodeWithText("Empty workout").performClick()
        settle()
        compose.onNodeWithText("Add exercises").performClick()
        settle()
        compose.onNode(hasSetTextAction()).performTextInput("bench")
        settle()
        compose.onNodeWithText("Bench Press").performClick()
        settle(3)
        compose.onNode(hasText("Add 1"), useUnmergedTree = true).performClick()
        settle()
        assertNotNull(compose.onNodeWithText("Bench Press").fetchSemanticsNode())
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/workout_folded_en.png")
    }

    @Test
    @Config(qualifiers = "en-w884dp-h1104dp-xhdpi")
    fun profile_unfolded_en() {
        compose.mainClock.autoAdvance = false
        settle()
        compose.onAllNodesWithContentDescription("You")[0].performClick()
        settle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/profile_unfolded_en.png")
    }
}

/** La barra de navegación se oculta durante el entreno. */
private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertDoesNotExistCompat() = assertDoesNotExist()

/** Modo oscuro: capturas de referencia de Inicio y Perfil con el tema oscuro del sistema. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class UiDarkTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun settle(rounds: Int = 15) {
        repeat(rounds) {
            compose.mainClock.advanceTimeBy(100)
            Thread.sleep(30)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-night-xxhdpi")
    fun home_folded_dark() {
        compose.mainClock.autoAdvance = false
        settle()
        assertNotNull(compose.onNodeWithText("Entrenamiento vacío").fetchSemanticsNode())
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/home_folded_dark.png")
    }

    @Test
    @Config(qualifiers = "es-w411dp-h891dp-night-xxhdpi")
    fun profile_folded_dark() {
        compose.mainClock.autoAdvance = false
        settle()
        compose.onAllNodesWithContentDescription("Tú")[0].performClick()
        settle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/profile_folded_dark.png")
    }
}
