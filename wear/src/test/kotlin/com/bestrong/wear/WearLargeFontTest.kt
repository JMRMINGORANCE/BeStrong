package com.bestrong.wear

import android.os.Looper
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Las pantallas del reloj con la letra más grande de Ajustes de Wear OS: Google Play rechaza la app si algún texto
 * o botón se corta por el borde de la esfera. Las capturas (wear_large_*.png) se publican en la rama "capturas".
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "es-w240dp-h240dp-round-watch-xhdpi")
class WearLargeFontTest {
    /** El tamaño de letra se fija antes de abrir la actividad (si no, Compose usa el normal). */
    private val largeFont = object : TestRule {
        override fun apply(base: Statement, description: Description) = object : Statement() {
            override fun evaluate() {
                RuntimeEnvironment.setFontScale(LARGEST_FONT_SCALE)
                base.evaluate()
            }
        }
    }

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(largeFont).around(compose)

    private fun settle(rounds: Int = 15) {
        repeat(rounds) {
            compose.mainClock.advanceTimeBy(100)
            Thread.sleep(20)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/wear_large_$name.png")

    private fun scrollTo(text: String) {
        compose.mainClock.autoAdvance = true
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(text))
        compose.mainClock.autoAdvance = false
        settle()
    }

    private fun addExercise(group: String, name: String) {
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(group))
        compose.onNodeWithText(group).performClick()
        settle()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(name))
        compose.onNodeWithText(name).performClick()
        settle()
    }

    @Test
    fun workout_flow() {
        compose.mainClock.autoAdvance = false
        settle()
        shot("home")
        scrollTo("Entrenamiento vacío")
        compose.onNodeWithText("Entrenamiento vacío").performClick()
        settle()
        shot("workout_empty")
        compose.onNodeWithContentDescription("Añadir ejercicio").performClick()
        settle()
        addExercise("Pecho", "Press banca")
        shot("workout_set")
        compose.onNodeWithContentDescription("Completar serie").performClick()
        settle()
        shot("rest")
    }

    @Test
    fun menu() {
        compose.mainClock.autoAdvance = false
        settle()
        scrollTo("Entrenamiento vacío")
        compose.onNodeWithText("Entrenamiento vacío").performClick()
        settle()
        compose.onNodeWithContentDescription("Añadir ejercicio").performClick()
        settle()
        addExercise("Pecho", "Press banca")
        compose.onNodeWithContentDescription("Más opciones").performClick()
        settle()
        shot("menu")
        scrollTo("Progreso y discos")
        shot("menu_scrolled")
        compose.onNodeWithText("Progreso y discos").performClick()
        settle()
        shot("info")
    }

    @Test
    fun next_exercise() {
        compose.mainClock.autoAdvance = false
        settle()
        scrollTo("Entrenamiento vacío")
        compose.onNodeWithText("Entrenamiento vacío").performClick()
        settle()
        compose.onNodeWithContentDescription("Añadir ejercicio").performClick()
        settle()
        addExercise("Pecho", "Press banca")
        compose.onNodeWithContentDescription("Más opciones").performClick()
        settle()
        scrollTo("Añadir ejercicio")
        compose.onNodeWithText("Añadir ejercicio").performClick()
        settle()
        addExercise("Espalda", "Remo con barra")
        repeat(3) { i ->
            compose.onNodeWithContentDescription("Completar serie").performClick()
            settle()
            if (i < 2) {
                compose.onNodeWithContentDescription("Saltar descanso").performClick()
                settle()
            }
        }
        shot("next_exercise")
    }

    @Test
    fun cardio_and_routine() {
        compose.mainClock.autoAdvance = false
        settle()
        scrollTo("Cardio con GPS")
        compose.onNodeWithText("Cardio con GPS").performClick()
        settle()
        shot("cardio_pick")
        compose.activity.onBackPressedDispatcher.onBackPressed()
        settle()
        repeat(12) {
            if (compose.onAllNodesWithText("Crear rutina").fetchSemanticsNodes().isNotEmpty()) return@repeat
            compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp() }
            settle()
        }
        compose.onNodeWithText("Crear rutina").performClick()
        settle()
        shot("routine_new")
    }

    private companion object {
        /** La letra más grande de Ajustes › Pantalla › Tamaño de letra en Wear OS. */
        const val LARGEST_FONT_SCALE = 1.24f
    }
}
