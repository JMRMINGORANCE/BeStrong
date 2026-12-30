package com.bestrong.wear

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.os.Looper
import android.speech.RecognizerIntent
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.wear.compose.material3.AppScaffold
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.model.TrackingType
import com.bestrong.core.model.Workout
import com.bestrong.core.model.WorkoutExercise
import com.bestrong.core.model.WorkoutSet
import com.bestrong.wear.session.CardioType
import com.bestrong.wear.session.Summary
import com.bestrong.wear.session.WorkoutSession
import com.bestrong.wear.ui.AmbientWorkoutScreen
import com.bestrong.wear.ui.BeStrongWearTheme
import com.bestrong.wear.ui.CalibrationScreen
import com.bestrong.wear.ui.ExerciseInfoScreen
import com.bestrong.wear.ui.ExercisePickerScreen
import com.bestrong.wear.ui.RoutineCreateScreen
import com.bestrong.wear.ui.SummaryRings
import com.bestrong.wear.ui.WatchSettingsScreen
import com.github.takahirom.roborazzi.captureRoboImage
import kotlin.math.hypot
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Google Play rechaza la app del reloj si un texto o un botón se corta por el borde de la esfera o queda tapado por
 * otro, con cualquier tamaño de letra. Aquí se **mide** en las pantallas que no son listas, en esferas pequeñas
 * (192 dp), medianas y grandes, con la letra normal y la más grande, y en idiomas de textos largos.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class WearScreenFitTest(private val lang: String, private val sizeDp: Int, private val font: Float) {
    /** Esfera, idioma y letra se fijan antes de abrir la actividad. */
    private val device = object : TestRule {
        override fun apply(base: Statement, description: Description) = object : Statement() {
            override fun evaluate() {
                RuntimeEnvironment.setQualifiers("$lang-w${sizeDp}dp-h${sizeDp}dp-round-watch-xhdpi")
                RuntimeEnvironment.setFontScale(font)
                // Con reconocimiento de voz (como los relojes reales): sale también el botón del micrófono
                val app = RuntimeEnvironment.getApplication()
                val voice = ComponentName(app.packageName, "com.bestrong.wear.FakeVoice")
                shadowOf(app.packageManager).apply {
                    addActivityIfNotPresent(voice)
                    addIntentFilterForActivity(voice, IntentFilter(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { addCategory(Intent.CATEGORY_DEFAULT) })
                }
                base.evaluate()
            }
        }
    }

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(device).around(compose)

    private val container get() = (compose.activity.application as BeStrongWearApp).container
    private val session: WorkoutSession get() = container.session
    private val problems = mutableListOf<String>()

    /** Con el nombre más largo de la biblioteca sí vale que acabe en puntos suspensivos. */
    private var longName = false

    private fun settle(rounds: Int = 12) {
        repeat(rounds) {
            compose.mainClock.advanceTimeBy(100)
            Thread.sleep(10)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    private fun act(block: () -> Unit) {
        compose.activity.runOnUiThread(block)
        settle()
    }

    private fun exercise(id: String) = ExerciseLibrary.byId(id)!!

    private fun click(description: Int) {
        compose.onNodeWithContentDescription(compose.activity.getString(description)).performClick()
        settle()
    }

    /** Cifra con el separador decimal del idioma de la prueba («12,34» en español). */
    private fun dec(text: String) = text.replace('.', java.text.DecimalFormatSymbols.getInstance().decimalSeparator)

    /**
     * Captura la pantalla y apunta lo que se sale de la esfera, se corta o queda tapado. Un texto secundario puede quedar
     * entero debajo, a un gesto del dedo; los botones y los textos de [essential], no.
     */
    private fun check(name: String, vararg essential: String) {
        val label = "${name}_${lang}_${sizeDp}_${(font * 100).toInt()}"
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/wear_fit_$label.png")
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val nodes = compose.onAllNodes(SemanticsMatcher("todos") { true }, useUnmergedTree = true).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced }
        for (text in essential) {
            val seen = nodes.any { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { text in it.text } && n.boundsInRoot.height > 1f }
            if (!seen) problems += "$label: no se ve «$text»"
        }
        nodes.forEach { n -> textProblems(n, root).forEach { problems += "$label: $it" } }
        val buttons = nodes.filter { SemanticsActions.OnClick in it.config }
        for (n in nodes.filter { SemanticsProperties.Text in it.config }) {
            val ancestors = generateSequence(n) { it.parent }.map { it.id }.toSet()
            buttons.filter { it.id !in ancestors && it.boundsInRoot.deflate(1f).overlaps(n.boundsInRoot) }
                .forEach { problems += "$label: ${describe(it)} tapa ${describe(n)}" }
        }
        buttons.forEach { b -> buttonProblem(b, root)?.let { problems += "$label: $it" } }
        for (i in buttons.indices) {
            for (j in i + 1 until buttons.size) {
                val shared = buttons[i].boundsInRoot.intersect(buttons[j].boundsInRoot)
                if (shared.width > 1f && shared.height > 1f) problems += "$label: se pisan ${describe(buttons[i])} y ${describe(buttons[j])}"
            }
        }
    }

    private fun describe(n: SemanticsNode) =
        "«" + (n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: n.config.getOrNull(SemanticsProperties.Text)?.joinToString() ?: "#${n.id}") + "»"

    private fun textProblems(n: SemanticsNode, root: Rect): List<String> {
        val action = n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: return emptyList()
        val layout = mutableListOf<TextLayoutResult>().also { action(it) }.firstOrNull() ?: return emptyList()
        val visible = n.boundsInRoot
        if (visible.height <= 0f) return emptyList()
        val out = mutableListOf<String>()
        if (layout.hasVisualOverflow && !longName) out += "no cabe el texto ${describe(n)}"
        for (line in 0 until layout.lineCount) {
            val base = layout.getLineBaseline(line)
            // La tinta de la línea: de la altura de las mayúsculas a la base
            val ink = Rect(layout.getLineLeft(line), base - (base - layout.getLineTop(line)) * CAP_HEIGHT, layout.getLineRight(line), base).translate(n.positionInRoot)
            if (ink.top < visible.top - 1f || ink.bottom > visible.bottom + 1f) out += "línea ${line + 1} cortada en ${describe(n)}"
            if (!inCircle(ink, root)) out += "línea ${line + 1} fuera de la esfera en ${describe(n)}"
        }
        return out
    }

    private fun inCircle(r: Rect, root: Rect): Boolean {
        val radius = root.width / 2
        return listOf(r.topLeft, r.topRight, r.bottomLeft, r.bottomRight).all { (it - root.center).getDistance() <= radius }
    }

    /** Un botón redondo (tan ancho como alto) tiene que estar entero dentro de la esfera. */
    private fun buttonProblem(n: SemanticsNode, root: Rect): String? {
        val full = Rect(n.positionInRoot, Size(n.size.width.toFloat(), n.size.height.toFloat()))
        if (full.width > full.height * 1.2f) return null
        val cut = n.boundsInRoot.height < full.height - 1f || n.boundsInRoot.width < full.width - 1f
        val far = hypot(full.center.x - root.center.x, full.center.y - root.center.y) + full.width / 2 > root.width / 2 + 1f
        return if (cut || far) "botón ${describe(n)} cortado por el borde" else null
    }

    private fun assertFits() = assertTrue(problems.distinct().joinToString("\n", prefix = "\n"), problems.isEmpty())

    private fun start() {
        compose.mainClock.autoAdvance = false
        settle()
    }

    @Test
    fun workout() {
        start()
        act { session.startEmpty() }
        check("empty")
        act {
            session.addExercise(exercise("db_incline_press"))
            session.addExercise(exercise("barbell_row"))
            session.selectExercise(0)
            session.onCalories(2.0)
        }
        check("set", "× 10", "1/3")
        act {
            session.setCurrentWeight(102.5)
            session.onHeartRate(168)
            session.onHeartRateStats(150, 168)
        }
        check("set_heavy", dec("102.5"), "× 10", "168")
        act { session.selectExercise(1) }
        check("set_last_exercise")
        click(R.string.complete_set)
        check("rest", ":", "168", "20×10")
        act { session.stopRest() }
        repeat(session.workout.value!!.exercises[1].sets.count { !it.completed }) {
            click(R.string.complete_set)
            if (session.workout.value!!.exercises[1].sets.any { !it.completed }) act { session.stopRest() }
        }
        check("rest_next_exercise", ":", dec("102.5×10"))
        act {
            session.stopRest()
            session.selectExercise(1)
        }
        check("exercise_done")
        assertFits()
    }

    /** Con historial salen «última vez», reps para el récord, etc.: la serie sigue entera y HECHA no tapa nada. */
    @Test
    fun workout_with_history() {
        start()
        val at = System.currentTimeMillis() - 7 * 24 * 3_600_000L
        val sets = List(3) { WorkoutSet(weightKg = 82.5, reps = 8, completed = true, completedAtEpochMs = at + it * 60_000L) }
        act {
            container.store.setPhoneHistory(
                listOf(Workout(name = "A", startedAtEpochMs = at, finishedAtEpochMs = at + 3_600_000L, exercises = listOf(WorkoutExercise(exercise = exercise("bench_press"), sets = sets)))),
            )
            session.startEmpty()
            session.addExercise(exercise("bench_press"))
            session.setCurrentWeight(80.0)
        }
        check("set_history", "80", "× 8")
        click(R.string.complete_set)
        check("rest_history", ":", "85×8")
        assertFits()
    }

    @Test
    fun cardio() {
        start()
        act { container.cardio.start(CardioType.RUNNING) }
        act {
            container.cardio.onDistance(12_340.0)
            container.cardio.onHeartRate(168, System.currentTimeMillis())
        }
        check("cardio", dec("12.34"), "168")
        assertFits()
    }

    /** Ejercicios de tiempo y de máquina de cardio, y el contador de repeticiones. */
    @Test
    fun other_exercises() {
        start()
        act {
            session.startEmpty()
            session.addExercise(exercise("plank"))
            session.addExercise(ExerciseLibrary.all.first { it.tracking == TrackingType.CARDIO })
            session.addExercise(exercise("pull_up"))
            session.addExercise(ExerciseLibrary.all.maxBy { ExerciseLibrary.displayName(it, "es").length })
            session.selectExercise(0)
        }
        check("set_time")
        act { session.selectExercise(1) }
        check("set_cardio")
        act { session.selectExercise(2) }
        check("set_bodyweight")
        act { session.selectExercise(3) }
        longName = true
        check("set_long_name", "× 10")
        longName = false
        show { CalibrationScreen(session) {} }
        check("calibration", compose.activity.getString(R.string.calibrate_ready))
        settle(rounds = 40)
        check("calibration_counting", "0", compose.activity.getString(R.string.calibrate_go, 5))
        act { compose.activity.setContent { BeStrongWearTheme { AmbientWorkoutScreen(session) } } }
        longName = true
        check("ambient", "× 10")
        assertFits()
    }

    /** Las listas se recortan por arriba y por abajo al desplazarse (es lo normal en Wear OS): solo capturas. */
    @Test
    fun lists() {
        start()
        val shot = { name: String -> compose.onRoot().captureRoboImage("build/outputs/roborazzi/wear_list_${name}_${lang}_${sizeDp}_${(font * 100).toInt()}.png") }
        act { container.store.setSettings(com.bestrong.core.sync.SharedSettings(rankId = "DIAMANTE")) }
        shot("home")
        act {
            session.startEmpty()
            session.addExercise(exercise("db_incline_press"))
            session.setCurrentWeight(20.0)
        }
        click(R.string.a11y_menu)
        shot("menu")
        show { ExerciseInfoScreen(session) }
        shot("info")
        show { ExercisePickerScreen(container) {} }
        shot("picker")
        show { RoutineCreateScreen(container) {} }
        shot("routine")
        val done = session.workout.value!!.let { w ->
            w.copy(finishedAtEpochMs = w.startedAtEpochMs + 3_130_000L, exercises = w.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(completed = true) }) })
        }
        show { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { SummaryRings(Summary(done, emptyList(), emptyList(), emptyList())) } }
        shot("rings")
        show { WatchSettingsScreen(container) }
        shot("settings")
    }

    private fun show(content: @Composable () -> Unit) = act {
        compose.activity.setContent { BeStrongWearTheme { AppScaffold { content() } } }
    }

    companion object {
        /** Altura de las mayúsculas y las cifras respecto a la que hay de la base a lo alto de la línea. */
        private const val CAP_HEIGHT = 0.75f

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} {1}dp letra {2}")
        fun devices(): List<Array<Any>> = listOf(
            arrayOf("en", 192, 1f),
            arrayOf("en", 192, 1.24f),
            arrayOf("de", 192, 1.3f),
            arrayOf("fr", 192, 1.24f),
            arrayOf("en", 213, 1.24f),
            arrayOf("en", 227, 1f),
            arrayOf("pt", 227, 1.24f),
            arrayOf("es", 240, 1f),
            arrayOf("es", 240, 1.24f),
        )
    }
}
