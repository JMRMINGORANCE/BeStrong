package com.bestrong.mobile.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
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

/** Widget: racha, días entrenados de la semana, «Hoy toca» (la rutina de hoy), otra rutina y «Entrenar». */
class BeStrongWidget : GlanceAppWidget() {

    /** Lo que enseña el widget. */
    private data class Snapshot(val week: Int, val streak: Int, val routines: List<Routine>, val cardio: String?, val doneDays: Set<Int>, val todayIso: Int)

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
            GlanceTheme { Content(context, data) }
        }
    }

    private suspend fun snapshot(context: Context, entry: WidgetEntryPoint): Snapshot {
        val repo = entry.repository()
        // El que ya está en memoria (releer y descodificar todo el historial en cada cambio es caro); de la base
        // de datos solo si aún no ha cargado (widget con la app cerrada)
        val history = repo.history.value.ifEmpty { repo.historyOnce() }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val weekStart = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        // La que toca hoy (asignada a este día de la semana, como en Hoy) y la que más tiempo lleva sin hacerse
        val routines = com.bestrong.core.training.QuickRoutines.pickForDay(repo.routines.value.ifEmpty { repo.routinesOnce() }, history, today.dayOfWeek.value)
        // Días de esta semana con algún entreno (en verde)
        val doneDays = history.asSequence().map { java.time.Instant.ofEpochMilli(it.startedAtEpochMs).atZone(zone).toLocalDate() }
            .filter { !it.isBefore(weekStart) && !it.isAfter(today) }.map { it.dayOfWeek.value }.toSet()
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
        return Snapshot(week, streak, routines, cardio, doneDays, today.dayOfWeek.value)
    }

    @Composable
    private fun Content(context: Context, data: Snapshot) {
        // Aurora: fondo 0B0B12 con tarjetas 15151F, «Hoy toca» en violeta, días hechos en verde y racha en ámbar
        // (claro: fondo F4F3FA y violeta 6243E8, según el modo del sistema)
        Column(
            modifier = GlanceModifier.fillMaxSize().background(WidgetAurora.background).cornerRadius(WidgetAurora.radius).padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                Column(GlanceModifier.defaultWeight()) {
                    Text("BeStrong", style = TextStyle(color = WidgetAurora.primary, fontWeight = FontWeight.Bold, fontSize = 15.sp))
                    Text(context.resources.getQuantityString(R.plurals.widget_week, data.week, data.week), style = TextStyle(color = WidgetAurora.muted, fontSize = 12.sp), maxLines = 1)
                }
                AuroraCard(radius = 14.dp) {
                    Text(
                        context.getString(R.string.widget_streak, data.streak),
                        modifier = GlanceModifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = TextStyle(color = WidgetAurora.record, fontWeight = FontWeight.Bold, fontSize = 18.sp),
                    )
                }
            }
            Spacer(GlanceModifier.height(8.dp))
            WeekDots(data.doneDays, data.todayIso, context.resources.configuration.locales[0])
            data.cardio?.let {
                Spacer(GlanceModifier.height(4.dp))
                Text(it, style = TextStyle(color = WidgetAurora.muted, fontSize = 12.sp), maxLines = 1)
            }
            Spacer(GlanceModifier.height(10.dp))
            val today = data.routines.firstOrNull()
            val empty = Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_START_EMPTY)
            if (today != null) {
                // La que toca hoy, destacada en violeta
                PrimaryButton(context.getString(R.string.today_title), today.name, context.getString(R.string.widget_start, today.name), routineIntent(context, today))
            } else {
                PrimaryButton(null, context.getString(R.string.nav_train), context.getString(R.string.widget_start, context.getString(R.string.nav_train)), empty)
            }
            data.routines.drop(1).forEach { r ->
                Spacer(GlanceModifier.height(6.dp))
                CardButton(r.name, context.getString(R.string.widget_start, r.name), routineIntent(context, r))
            }
            if (today != null) {
                Spacer(GlanceModifier.height(6.dp))
                CardButton(context.getString(R.string.nav_train), context.getString(R.string.widget_start, context.getString(R.string.nav_train)), empty)
            }
        }
    }

    private fun routineIntent(context: Context, r: Routine) =
        Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_START_ROUTINE).putExtra(MainActivity.EXTRA_ROUTINE_ID, r.id)

    /** Lunes a domingo: en verde los días con entreno; hoy, en violeta si aún no se ha entrenado. */
    @Composable
    private fun WeekDots(doneDays: Set<Int>, todayIso: Int, locale: java.util.Locale) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            for (day in 1..7) {
                val done = day in doneDays
                val label = java.time.DayOfWeek.of(day).getDisplayName(java.time.format.TextStyle.NARROW, locale)
                Box(modifier = GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = GlanceModifier.size(DOT_SIZE).background(if (done) WidgetAurora.done else WidgetAurora.card).cornerRadius(DOT_SIZE / 2),
                        contentAlignment = Alignment.Center,
                    ) {
                        val color = when {
                            done -> WidgetAurora.onDone
                            day == todayIso -> WidgetAurora.primary
                            else -> WidgetAurora.muted
                        }
                        Text(label, style = TextStyle(color = color, fontWeight = FontWeight.Bold, fontSize = 11.sp))
                    }
                }
            }
        }
    }

    @Composable
    private fun PrimaryButton(label: String?, text: String, description: String, intent: Intent) {
        Column(
            modifier = GlanceModifier.fillMaxWidth().background(WidgetAurora.primary).cornerRadius(18.dp).padding(horizontal = 14.dp, vertical = 9.dp)
                .clickable(actionStartActivity(intent))
                .semantics { contentDescription = description },
        ) {
            label?.let { Text(it.uppercase(), maxLines = 1, style = TextStyle(color = WidgetAurora.onPrimaryMuted, fontWeight = FontWeight.Medium, fontSize = 10.sp)) }
            Text("▶  $text", maxLines = 1, style = TextStyle(color = WidgetAurora.onPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp))
        }
    }

    @Composable
    private fun CardButton(text: String, description: String, intent: Intent) {
        AuroraCard(
            modifier = GlanceModifier.fillMaxWidth().clickable(actionStartActivity(intent)).semantics { contentDescription = description },
            inner = GlanceModifier.fillMaxWidth(),
        ) {
            Text(
                "▶  $text",
                maxLines = 1,
                modifier = GlanceModifier.padding(horizontal = 14.dp, vertical = 9.dp),
                style = TextStyle(color = WidgetAurora.text, fontWeight = FontWeight.Bold, fontSize = 14.sp),
            )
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
private val DOT_SIZE = 22.dp
