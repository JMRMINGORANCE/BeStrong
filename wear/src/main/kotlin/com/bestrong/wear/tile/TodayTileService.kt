package com.bestrong.wear.tile

import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.bestrong.core.model.Routine
import com.bestrong.wear.MainActivity
import com.bestrong.wear.R
import com.bestrong.wear.WearContainer
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Tile «Hoy toca»: la sesión del programa activo (llega del móvil como primera rutina) o la
 * rutina que lleva más tiempo sin hacerse, con un botón para empezarla en el reloj.
 */
@AndroidEntryPoint
class TodayTileService : TileService() {
    @Inject lateinit var container: WearContainer

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        Futures.immediateFuture(
            TileBuilders.Tile.Builder()
                .setResourcesVersion(RESOURCES_VERSION)
                .setFreshnessIntervalMillis(30 * 60 * 1000L)
                .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout(requestParams.deviceConfiguration)))
                .build(),
        )

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        Futures.immediateFuture(ResourceBuilders.Resources.Builder().setVersion(RESOURCES_VERSION).build())

    /** Rutina que toca: la del programa si la hay; si no, la que lleva más tiempo sin hacerse. */
    private fun todayRoutine(): Routine? = container.store.todayRoutine()

    private fun layout(device: DeviceParameters): LayoutElementBuilders.LayoutElement {
        val routine = todayRoutine()
        val activity = ActionBuilders.AndroidActivity.Builder()
            .setPackageName(packageName)
            .setClassName(MainActivity::class.java.name)
        if (routine != null) activity.addKeyToExtraMapping(MainActivity.EXTRA_ROUTINE, ActionBuilders.stringExtra(routine.id))
        val launch = ModifiersBuilders.Clickable.Builder()
            .setId("today")
            .setOnClick(ActionBuilders.LaunchAction.Builder().setAndroidActivity(activity.build()).build())
            .build()

        val content = LayoutElementBuilders.Column.Builder()
            .addContent(
                Text.Builder(this, routine?.name ?: getString(R.string.tile_today_none))
                    .setTypography(Typography.TYPOGRAPHY_TITLE3)
                    .setColor(argb(AuroraTile.TEXT))
                    // Dos líneas como máximo: con letra grande, tres empujaban el resto fuera del tile
                    .setMaxLines(2)
                    .build(),
            )
        routine?.let {
            content.addContent(
                Text.Builder(this, resources.getQuantityString(R.plurals.n_exercises, it.exercises.size, it.exercises.size))
                    .setTypography(Typography.TYPOGRAPHY_CAPTION2)
                    .setColor(argb(AuroraTile.MUTED))
                    .build(),
            )
            firstTarget(it)?.let { target -> content.addContent(caption(target, AuroraTile.KICKER)) }
        }
        cardioLine()?.let { content.addContent(caption(it, AuroraTile.MUTED)) }

        return AuroraTile.background(
            PrimaryLayout.Builder(device)
                .setResponsiveContentInsetEnabled(true)
                .setPrimaryLabelTextContent(
                    Text.Builder(this, getString(R.string.tile_today)).setTypography(Typography.TYPOGRAPHY_CAPTION1).setColor(argb(AuroraTile.KICKER)).build(),
                )
                .setContent(content.build())
                .setPrimaryChipContent(CompactChip.Builder(this, getString(R.string.tile_start), launch, device).setChipColors(AuroraTile.chipColors).build())
                .build(),
        )
    }

    private fun caption(text: String, color: Int) =
        Text.Builder(this, text).setTypography(Typography.TYPOGRAPHY_CAPTION2).setColor(argb(color)).setMaxLines(1).build()

    /** El primer objetivo de la sesión («Press banca · 82,5 × 8»), con las cargas que mandó el móvil. */
    private fun firstTarget(routine: Routine): String? {
        val first = routine.exercises.firstOrNull()
        val set = first?.sets?.firstOrNull { it.type != com.bestrong.core.model.SetType.WARMUP && it.weightKg > 0 }
        // Con «suma de las dos mancuernas», el total del par (como en el entreno)
        val s = container.store.settings.value
        return set?.let { "${exerciseName(first.exercise)} · ${s.unit.format(it.weightKg * s.weightFactor(first.exercise))} × ${it.reps}" }
    }

    /** Nombre en el idioma del reloj (como en la app: español para es/ca/gl/eu, si no inglés). */
    private fun exerciseName(exercise: com.bestrong.core.model.Exercise): String {
        val lang = resources.configuration.locales[0].language.let { if (it in setOf("es", "ca", "gl", "eu")) "es" else "en" }
        return com.bestrong.core.library.ExerciseLibrary.displayName(exercise, lang)
    }

    /** Cardio de la semana frente al objetivo («Cardio 12,0/20 km»), solo si se puso uno en el móvil. */
    private fun cardioLine(): String? {
        val s = container.store.settings.value
        if (s.weeklyCardioKm == null && s.weeklyCardioMin == null) return null
        val zone = java.time.ZoneId.systemDefault()
        val monday = java.time.LocalDate.now(zone).with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val (meters, seconds) = com.bestrong.core.stats.CardioTotals.since(container.store.history.value, monday.atStartOfDay(zone).toInstant().toEpochMilli())
        val goalMin = s.weeklyCardioMin
        val progress = if (goalMin != null) "${seconds / 60}/$goalMin min" else "%s/%s km".format(com.bestrong.core.util.formatKmLike(meters / 1000, s.weeklyCardioKm), com.bestrong.core.util.formatGoalKm(s.weeklyCardioKm ?: 0.0))
        return getString(R.string.tile_cardio, progress)
    }

    private companion object {
        const val RESOURCES_VERSION = "1"
    }
}
