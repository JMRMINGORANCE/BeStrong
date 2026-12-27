package com.bestrong.mobile

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Accesibilidad: la app con el texto al 200 % (máximo de Android 14+) en la pantalla
 * exterior del Fold, y comprobación de que todo lo pulsable tiene etiqueta para TalkBack.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "es-w411dp-h891dp-xxhdpi")
class UiAccessibilityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun launch(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        compose.mainClock.autoAdvance = false
        scenario = ActivityScenario.launch(MainActivity::class.java)
        settle()
    }

    private fun settle(rounds: Int = 15) {
        repeat(rounds) {
            compose.mainClock.advanceTimeBy(100)
            Thread.sleep(30)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")

    /** Todo nodo pulsable debe tener texto o descripción (si no, TalkBack dice solo «botón»). */
    private fun assertClickablesLabelled() {
        val unlabeled = compose.onAllNodes(
            hasClickAction() and
                !SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and
                !SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription) and
                !SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText),
        ).fetchSemanticsNodes()
        assertTrue("Elementos pulsables sin etiqueta: ${unlabeled.map { it.config }}", unlabeled.isEmpty())
    }

    /**
     * Zonas táctiles: todo lo pulsable que se ve entero mide al menos 40 dp de lado (Material pide 48; con 40 se
     * detectan los botones claramente pequeños sin contar los que el desplazamiento deja a medias).
     */
    private fun assertTouchTargets(screen: String) {
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val density = compose.onRoot().fetchSemanticsNode().layoutInfo.density.density
        val min = MIN_TOUCH_DP * density
        val small = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { node ->
            val b = node.boundsInRoot
            val visible = b.width > 0f && b.height > 0f && b.top > root.top + EDGE && b.bottom < root.bottom - EDGE
            val touch = node.touchBoundsInRoot
            visible && (touch.width < min || touch.height < min)
        }
        assertTrue(
            "$screen: zonas táctiles de menos de $MIN_TOUCH_DP dp: " +
                small.map { "${it.config.getOrNull(SemanticsProperties.Text) ?: it.config.getOrNull(SemanticsProperties.ContentDescription)} ${it.touchBoundsInRoot.width / density}x${it.touchBoundsInRoot.height / density}" },
            small.isEmpty(),
        )
    }

    @Test
    fun touch_targets_tabs() {
        launch(1.0f)
        assertTouchTargets("Hoy")
        listOf("Progreso", "Comida", "Biblioteca").forEach { tab ->
            compose.onAllNodesWithContentDescription(tab)[0].performClick()
            settle()
            assertTouchTargets(tab)
        }
    }

    @Test
    fun home_large_font() {
        launch(2.0f)
        shot("a11y_home_font200")
        assertClickablesLabelled()
    }

    @Test
    fun workout_large_font() {
        launch(2.0f)
        compose.onNodeWithText("Entrenamiento vacío").performClick()
        settle()
        compose.onNodeWithText("Añadir ejercicios").performClick()
        settle()
        compose.onNode(hasSetTextAction()).performTextInput("press banca")
        settle()
        compose.onNodeWithText("Press banca").performClick()
        settle(3)
        // Selector con un ejercicio marcado: casillas y botón «Añadir 1» deben tener etiqueta
        assertClickablesLabelled()
        // El botón debe anunciarse como «Añadir 1» en el árbol que ve TalkBack (fusionado)
        compose.onNode(hasContentDescription("Añadir 1") or hasText("Añadir 1")).assertExists()
        compose.onNode(hasText("Añadir 1"), useUnmergedTree = true).performClick()
        settle()
        shot("a11y_workout_font200")
        assertClickablesLabelled()
    }

    @Test
    fun profile_large_font() {
        launch(2.0f)
        compose.onAllNodesWithContentDescription("Tú")[0].performClick()
        settle()
        shot("a11y_profile_font200")
        assertClickablesLabelled()
    }

    private companion object {
        const val MIN_TOUCH_DP = 40f

        /** Píxeles de margen con los bordes: lo que toca el borde está cortado por el desplazamiento. */
        const val EDGE = 2f
    }
}
