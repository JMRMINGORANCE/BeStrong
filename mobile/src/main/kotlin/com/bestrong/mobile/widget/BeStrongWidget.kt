package com.bestrong.mobile.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.bestrong.core.model.Routine
import com.bestrong.core.stats.WorkoutStats
import com.bestrong.mobile.MainActivity
import com.bestrong.mobile.data.BeStrongRepository
import com.bestrong.mobile.shared.R
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.distinctUntilChanged

/** Widget: racha, entrenos de la semana, "Entrenar" y dos rutinas: la planificada para hoy y la que más tiempo lleva sin hacerse. */
class BeStrongWidget : GlanceAppWidget() {

    /** Lo que enseña el widget. */
    private data class Snapshot(val week: Int, val streak: Int, val routines: List<Routine>, val cardio: String?)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entry = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val first = snapshot(context, entry)
        provideContent {
            // Mientras la sesión del widget sigue viva, una actualización no vuelve a llamar a provideGlance: se
            // recalcula al cambiar el historial, las rutinas o los ajustes (si no, se quedaría atrasado)
            val data by androidx.compose.runtime.produceState(first) {
                kotlinx.coroutines.flow.combine(
                    entry.repository().history,
                    entry.repository().routines,
                    entry.settings().settings,
                    dayTicks(),
                ) { _, _, _, _ -> }.collect { value = snapshot(context, entry) }
            }
            GlanceTheme { Content(context, data.week, data.streak, data.routines, data.cardio) }
        }
    }

    private suspend fun snapshot(context: Context, entry: WidgetEntryPoint): Snapshot {
        val repo = entry.repository()
        // El que ya está en memoria (releer y descodificar todo el historial en cada cambio es caro); de la base
        // de datos solo si aún no ha cargado (widget con la app cerrada)
        val history = repo.history.value.ifEmpty { repo.historyOnce() }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        // Las que más tiempo llevan sin hacerse
        val weekStart = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val routines = com.bestrong.core.training.QuickRoutines.pick(repo.routines.value.ifEmpty { repo.routinesOnce() }, history)
        val week = WorkoutStats.weeklySummary(history, 1, today, zone).first().workouts
        val streak = WorkoutStats.weeklyStreak(history, today, zone)
        // Cardio de la semana frente al objetivo (si se puso uno)
        val s = entry.settings().settings.value
        val (meters, seconds) = com.bestrong.core.stats.CardioTotals.since(history, weekStart.atStartOfDay(zone).toInstant().toEpochMilli())
        val cardioLine = when {
            s.weeklyCardioMin != null -> context.getString(R.string.cardio_week_goal_min, (seconds / 60).toInt(), s.weeklyCardioMin)
            s.weeklyCardioKm != null -> context.getString(R.string.cardio_week_goal, com.bestrong.core.util.formatKmLike(meters / 1000, s.weeklyCardioKm), com.bestrong.core.util.formatGoalKm(s.weeklyCardioKm ?: 0.0))
            else -> null
        }
        // Con racha de semanas cumpliéndolo, se añade («· 3 semanas seguidas»)
        val cardio = cardioLine?.let { line ->
            val goalKm = s.weeklyCardioKm
            val goalMin = s.weeklyCardioMin
            val starts = (0L until 52L).map { weekStart.minusWeeks(it).atStartOfDay(zone).toInstant().toEpochMilli() }
            val cardioStreak = com.bestrong.core.stats.CardioTotals.goalStreak(history, starts) { m, sec ->
                if (goalMin != null) sec / 60 >= goalMin else m / 1000 >= (goalKm ?: Double.MAX_VALUE)
            }
            if (cardioStreak >= 2) line + " · " + context.getString(R.string.cardio_streak_short, cardioStreak) else line
        }
        return Snapshot(week, streak, routines, cardio)
    }

    @Composable
    private fun Content(context: Context, week: Int, streak: Int, routines: List<Routine>, cardio: String? = null) {
        // Rediseño Bento: una tesela grafito con el lima de la app (fija: el widget se ve igual con cualquier fondo)
        val lime = ColorProvider(Color(0xFFC8F25A))
        val onLime = ColorProvider(Color(0xFF141A00))
        val text = ColorProvider(Color(0xFFF3F4F6))
        val muted = ColorProvider(Color(0xFFA1A6AF))
        val tile = ColorProvider(Color(0xFF212429))
        Column(
            modifier = GlanceModifier.fillMaxSize().background(Color(0xFF0C0D0F)).cornerRadius(28.dp).padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                Column(GlanceModifier.defaultWeight()) {
                    Text("BeStrong", style = TextStyle(color = lime, fontWeight = FontWeight.Bold, fontSize = 16.sp))
                    Text(context.resources.getQuantityString(R.plurals.widget_week, week, week), style = TextStyle(color = muted, fontSize = 12.sp), maxLines = 1)
                }
                Text(
                    context.getString(R.string.widget_streak, streak),
                    modifier = GlanceModifier.background(tile).cornerRadius(14.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                    style = TextStyle(color = text, fontWeight = FontWeight.Bold, fontSize = 14.sp),
                )
            }
            cardio?.let { Text(it, style = TextStyle(color = muted, fontSize = 12.sp), maxLines = 1) }
            Spacer(GlanceModifier.height(10.dp))
            WidgetButton(context.getString(R.string.nav_train), context.getString(R.string.widget_start, context.getString(R.string.nav_train)), lime, onLime, Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_START_EMPTY))
            routines.forEach { r ->
                Spacer(GlanceModifier.height(6.dp))
                WidgetButton(
                    r.name,
                    context.getString(R.string.widget_start, r.name),
                    tile,
                    text,
                    Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_START_ROUTINE).putExtra(MainActivity.EXTRA_ROUTINE_ID, r.id),
                )
            }
        }
    }

    @Composable
    private fun WidgetButton(text: String, description: String, bg: ColorProvider, fg: ColorProvider, intent: Intent) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().background(bg).cornerRadius(18.dp).padding(horizontal = 14.dp, vertical = 10.dp)
                .clickable(actionStartActivity(intent))
                .semantics { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("▶  $text", maxLines = 1, style = TextStyle(color = fg, fontWeight = FontWeight.Bold, fontSize = 14.sp))
        }
    }

    companion object {
        suspend fun refresh(context: Context) {
            runCatching { BeStrongWidget().updateAll(context) }
        }
    }
}

/** Los widgets no admiten @AndroidEntryPoint: se accede al grafo de Hilt por un EntryPoint. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun repository(): BeStrongRepository
    fun settings(): com.bestrong.mobile.data.SettingsStore
}

class BeStrongWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BeStrongWidget()
}

/** Emite la fecha de hoy y vuelve a emitir al cambiar de día (la semana, la racha y lo planificado dependen de ella). */
internal fun dayTicks() = kotlinx.coroutines.flow.flow {
    while (true) {
        emit(java.time.LocalDate.now())
        kotlinx.coroutines.delay(DAY_TICK_MS)
    }
}.distinctUntilChanged()

private const val DAY_TICK_MS = 60_000L
