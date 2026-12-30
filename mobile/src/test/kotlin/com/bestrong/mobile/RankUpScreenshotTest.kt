package com.bestrong.mobile

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.core.stats.Sex
import com.bestrong.core.stats.StrengthRank
import com.bestrong.core.util.WeightUnit
import com.bestrong.mobile.data.Appearance
import com.bestrong.mobile.share.RankUpShareCard
import com.bestrong.mobile.ui.theme.BeStrongTheme
import com.bestrong.mobile.ui.workout.FinishedSummary
import com.bestrong.mobile.ui.workout.WorkoutSummaryDialog
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** La subida de rango en el resumen final (escudo, «¡Has subido a Oro!», barra y Compartir) y su imagen para compartir. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "es-w411dp-h891dp-night-xxhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class RankUpScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun workout(at: Long, vararg lifts: Pair<String, Double>) = Workout(
        name = "Torso A",
        startedAtEpochMs = at,
        finishedAtEpochMs = at + 3_600_000,
        exercises = lifts.map { (id, kg) ->
            WorkoutExercise(exercise = ExerciseLibrary.byId(id)!!, sets = List(3) { WorkoutSet(weightKg = kg, reps = 1, completed = true) })
        },
    )

    @Test
    fun rankUp_summary() {
        // Antes: sentadilla 120 (Oro) y banca 70 (Plata) a 80 kg → global Plata; hoy la banca a 90 (1,125×) → Oro en ambos
        val old = workout(1_700_000_000_000, "squat" to 120.0, "bench_press" to 70.0)
        val today = workout(1_700_500_000_000, "bench_press" to 90.0)
        val history = listOf(today, old)
        val ups = StrengthRank.rankUps(history, today, 80.0, Sex.MALE)
        assertEquals(listOf(null, "bench_press"), ups.map { it.liftId })
        val summary = FinishedSummary(today, emptyList(), rankUps = ups, rank = StrengthRank.summary(history, 80.0, Sex.MALE))
        compose.setContent { BeStrongTheme(Appearance()) { androidx.compose.material3.Surface { WorkoutSummaryDialog(summary, onSaveRoutine = {}, onDone = {}) } } }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        compose.onNodeWithText("¡Has subido a Oro!").assertExists()
        captureScreenRoboImage("build/outputs/roborazzi/rankup_summary.png")

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val card = RankUpShareCard.render(context, ups.first(), summary.rank, WeightUnit.KG)
        File("build/outputs/roborazzi").mkdirs()
        File("build/outputs/roborazzi/rankup_card.png").outputStream().use { card.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
