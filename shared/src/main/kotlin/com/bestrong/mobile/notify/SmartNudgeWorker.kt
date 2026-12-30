package com.bestrong.mobile.notify

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.bestrong.core.model.Routine
import com.bestrong.core.training.Nudge
import com.bestrong.core.training.Nudges
import com.bestrong.core.training.Periodization
import com.bestrong.core.training.QuickRoutines
import com.bestrong.core.util.WeightUnit
import com.bestrong.mobile.data.BeStrongRepository
import com.bestrong.mobile.data.UserSettings
import com.bestrong.mobile.di.WorkerEntryPoint
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.appLanguage
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.labelRes
import com.bestrong.mobile.ui.components.programTexts
import dagger.hilt.android.EntryPointAccessors
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Cada mañana: el aviso inteligente más útil de hoy ([Nudges]), como mucho uno al día y solo con «Avisos inteligentes»
 * activado. Se reprograma al acabar (como los demás avisos, ver [ExactWork]).
 */
class SmartNudgeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, WorkerEntryPoint::class.java)
        try {
            val s = deps.settings().settings.value
            if (s.smartNudges && !ExactWork.isStale(inputData, LATE_MS, sameDay = true)) notifyTop(deps.repository(), s)
        } finally {
            runCatching { schedule(applicationContext, force = true) }.onFailure { Log.w("SmartNudge", "No se pudo reprogramar", it) }
        }
        return Result.success()
    }

    private suspend fun notifyTop(repo: BeStrongRepository, s: UserSettings) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Uno al día como mucho (un reinicio o un cambio de hora puede volver a lanzar el trabajo)
        if (prefs.getLong(KEY_LAST_DAY, -1) == today.toEpochDay() || repo.activeOnce() != null) return
        val history = repo.historyOnce()
        val active = repo.activeProgramOnce()
        val routine = todayRoutine(applicationContext, repo, history, today)
        val nudge = Nudges.compute(history, routine, active?.weeklyGoal ?: s.weeklyGoal, today, zone).firstOrNull() ?: return
        prefs.edit().putLong(KEY_LAST_DAY, today.toEpochDay()).apply()
        Notifier.smartNudge(applicationContext, nudgeTitle(applicationContext, nudge, s.unit), nudgeBody(applicationContext, nudge))
    }

    companion object {
        private const val NAME = "smart-nudge"
        private const val PREFS = "notify_state"
        private const val KEY_LAST_DAY = "smart_nudge_day"
        private const val LATE_MS = 4 * 60 * 60 * 1000L
        private const val HOUR = 10

        /** Mañana (o hoy, si aún no son) a las 10:00. */
        fun schedule(context: Context, force: Boolean = false) {
            val now = ZonedDateTime.now()
            var next = now.toLocalDate().atTime(LocalTime.of(HOUR, 0)).atZone(now.zone)
            if (!next.isAfter(now)) next = next.plusDays(1)
            ExactWork.enqueue(context, NAME, "$HOUR:00", next, SmartNudgeWorker::class.java, force)
        }

        /** La rutina que toca hoy: la sesión del programa activo o, si no, la del día (como Hoy y el recordatorio). */
        suspend fun todayRoutine(context: Context, repo: BeStrongRepository, history: List<com.bestrong.core.model.Workout>, today: LocalDate): Routine? {
            val active = repo.activeProgramOnce()
            return active?.let { Periodization.sessionWithDeload(it, history, context.appLanguage(), context.programTexts(), context.getString(R.string.deload_label))?.routine }
                ?: QuickRoutines.forDay(repo.routinesOnce(), history, today.dayOfWeek.value)
        }

        /** Título del aviso («Llevas 6 días sin entrenar pecho»). */
        fun nudgeTitle(context: Context, nudge: Nudge, unit: WeightUnit): String = when (nudge) {
            is Nudge.NearRecord -> context.getString(R.string.nudge_record, unit.format(nudge.gapKg, withUnit = true), nudge.exercise.displayName(context))
            is Nudge.OneSessionLeft -> context.getString(R.string.nudge_goal)
            is Nudge.MuscleGap -> {
                val label = context.getString(nudge.muscle.labelRes())
                // En alemán los nombres van con mayúscula (y la frase empieza por el músculo)
                val muscle = if (context.appLanguage() == "de") label else label.lowercase(context.resources.configuration.locales[0])
                context.resources.getQuantityString(R.plurals.nudge_muscle, nudge.days, nudge.days, muscle)
            }
        }

        fun nudgeBody(context: Context, nudge: Nudge): String = when (nudge) {
            is Nudge.NearRecord -> context.getString(R.string.nudge_record_body)
            is Nudge.OneSessionLeft -> context.getString(R.string.nudge_goal_body, nudge.done, nudge.goal)
            is Nudge.MuscleGap -> context.getString(R.string.nudge_muscle_body)
        }
    }
}
