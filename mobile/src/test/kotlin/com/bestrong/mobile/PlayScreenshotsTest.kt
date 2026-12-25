package com.bestrong.mobile

import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.bestrong.mobile.ui.TopLevel
import com.github.takahirom.roborazzi.captureScreenRoboImage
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
 * Capturas para la ficha de Google Play, en cada idioma de la ficha: las cuatro pestañas principales en tema oscuro.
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

    @Test
    fun play_tabs() {
        RuntimeEnvironment.setQualifiers("+$qualifier")
        compose.mainClock.autoAdvance = false
        scenario = ActivityScenario.launch(MainActivity::class.java)
        settle()
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        listOf(TopLevel.TRAIN, TopLevel.HISTORY, TopLevel.FOOD, TopLevel.EXERCISES).forEachIndexed { i, tab ->
            if (i > 0) {
                compose.onAllNodesWithContentDescription(context.getString(tab.label))[0].performClick()
                settle()
            }
            captureScreenRoboImage("build/outputs/roborazzi/play_${play}_${i + 1}_${tab.route}.png")
        }
    }

    companion object {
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
