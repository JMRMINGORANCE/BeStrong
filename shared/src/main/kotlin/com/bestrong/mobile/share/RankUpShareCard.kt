package com.bestrong.mobile.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.stats.RankUp
import com.bestrong.core.stats.StrengthRankSummary
import com.bestrong.core.util.WeightUnit
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.color
import com.bestrong.mobile.ui.components.displayName
import com.bestrong.mobile.ui.components.drawRankBadge
import com.bestrong.mobile.ui.components.labelRes
import java.io.File
import java.io.FileOutputStream

/**
 * Imagen de la subida de rango (1080 × 1350, 4:5) en los colores de Aurora: el escudo grande con su brillo, «¡Has
 * subido a Oro!», lo que falta para el siguiente, los básicos con su 1RM y rango y el nombre de la app.
 */
object RankUpShareCard {
    /** «¡Has subido a Oro!» o «Press banca sube a Platino». */
    fun title(context: Context, up: RankUp): String {
        val rank = context.getString(up.to.labelRes)
        val lift = up.liftId
        return if (lift == null) {
            context.getString(R.string.rankup_overall_title, rank)
        } else {
            context.getString(R.string.rankup_lift_title, liftName(context, lift), rank)
        }
    }

    fun render(context: Context, up: RankUp, summary: StrengthRankSummary?, unit: WeightUnit): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rankColor = up.to.color.toArgb()
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, H.toFloat(), BG_TOP, BG, Shader.TileMode.CLAMP) })
        val contentWidth = W - 2 * PAD

        c.drawText("BeStrong", PAD, PAD + BRAND_SIZE, text(BRAND_SIZE, VIOLET, bold = true))
        val kicker = text(LABEL_SIZE, MUTED, bold = true).apply { letterSpacing = KICKER_SPACING }
        centered(c, context.getString(R.string.rankup_kicker).uppercase(locale(context)), KICKER_Y, kicker)

        // Escudo grande con un halo del color del rango detrás
        val cx = W / 2f
        val cy = BADGE_TOP + BADGE / 2f
        c.drawCircle(cx, cy, BADGE * GLOW_RADIUS, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(cx, cy, BADGE * GLOW_RADIUS, withAlpha(rankColor, GLOW_ALPHA), Color.TRANSPARENT, Shader.TileMode.CLAMP) })
        val badge = ImageBitmap(BADGE, BADGE)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(badge), Size(BADGE.toFloat(), BADGE.toFloat())) { drawRankBadge(up.to) }
        c.drawBitmap(badge.asAndroidBitmap(), cx - BADGE / 2f, BADGE_TOP, null)

        var y = BADGE_TOP + BADGE + TITLE_GAP
        val title = text(TITLE_SIZE, Color.WHITE, bold = true)
        centered(c, fit(title(context, up), title, contentWidth), y, title)
        y += LINE
        centered(c, context.getString(R.string.rankup_from, context.getString(up.from.labelRes)), y, text(BODY_SIZE, MUTED))

        // Barra hacia el siguiente rango (o «el más alto» en Élite)
        y += LINE * 1.4f
        val next = up.to.next
        if (next == null) {
            centered(c, context.getString(R.string.rankup_top), y, text(BODY_SIZE, rankColor, bold = true))
        } else {
            val bar = RectF(PAD * 2, y - BAR_HEIGHT, W - PAD * 2, y)
            c.drawRoundRect(bar, BAR_HEIGHT, BAR_HEIGHT, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TRACK })
            val filled = RectF(bar.left, bar.top, bar.left + bar.width() * up.progress.toFloat().coerceIn(MIN_BAR, 1f), bar.bottom)
            c.drawRoundRect(filled, BAR_HEIGHT, BAR_HEIGHT, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(filled.left, 0f, filled.right, 0f, rankColor, next.color.toArgb(), Shader.TileMode.CLAMP) })
            y += LINE
            val percent = java.text.NumberFormat.getPercentInstance(locale(context)).apply { roundingMode = java.math.RoundingMode.FLOOR }.format(up.progress)
            centered(c, context.getString(R.string.rankup_progress, percent, context.getString(next.labelRes)), y, text(LABEL_SIZE, MUTED))
        }

        // Los básicos: nombre, 1RM y rango (el que ha subido, resaltado)
        val lifts = summary?.lifts.orEmpty()
        if (lifts.isNotEmpty()) {
            y += LINE * 1.5f
            c.drawText(context.getString(R.string.rankup_card_lifts).uppercase(locale(context)), PAD, y, kicker)
            y += LINE * 1.2f
            val name = text(BODY_SIZE, Color.WHITE)
            val figure = text(BODY_SIZE, Color.WHITE, bold = true)
            lifts.take(MAX_LIFTS).forEach { lift ->
                val rank = text(LABEL_SIZE, lift.rank.color.toArgb(), bold = true)
                val rankText = context.getString(lift.rank.labelRes)
                val kg = unit.format(lift.oneRepMaxKg, withUnit = true)
                val rankW = rank.measureText(rankText)
                val kgW = figure.measureText(kg)
                c.drawText(rankText, W - PAD - rankW, y, rank)
                c.drawText(kg, W - PAD - rankW - RANK_GAP - kgW, y, figure.apply { color = if (lift.liftId == up.liftId) AMBER else Color.WHITE })
                c.drawText(fit(liftName(context, lift.liftId), name, contentWidth - rankW - kgW - RANK_GAP * 2), PAD, y, name)
                y += LINE
            }
        }

        centered(c, context.getString(R.string.rankup_card_footer), H - PAD, text(LABEL_SIZE, VIOLET, bold = true))
        return bmp
    }

    /** Genera la imagen en la caché y abre la hoja de compartir, por el FileProvider de siempre. */
    fun share(context: Context, up: RankUp, summary: StrengthRankSummary?, unit: WeightUnit) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "bestrong-rank.png")
        val bmp = render(context, up, summary, unit)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        bmp.recycle()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, context.getString(R.string.rankup_share_message, context.getString(up.to.labelRes)))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(send, context.getString(R.string.rankup_share_chooser)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun liftName(context: Context, id: String) = ExerciseLibrary.byId(id)?.displayName(context) ?: id

    private fun locale(context: Context) = context.resources.configuration.locales[0]

    private fun text(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun fit(s: String, p: TextPaint, width: Float) = TextUtils.ellipsize(s, p, width, TextUtils.TruncateAt.END).toString()

    private fun centered(c: Canvas, s: String, y: Float, p: Paint) = c.drawText(s, (W - p.measureText(s)) / 2, y, p)

    private fun withAlpha(color: Int, alpha: Int) = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    private const val W = 1080
    private const val H = 1350
    private const val PAD = 72f
    private const val LINE = 60f
    private const val BRAND_SIZE = 44f
    private const val TITLE_SIZE = 68f
    private const val BODY_SIZE = 40f
    private const val LABEL_SIZE = 32f
    private const val KICKER_SPACING = 0.12f
    private const val KICKER_Y = 230f
    private const val BADGE = 360
    private const val BADGE_TOP = 280f
    private const val GLOW_RADIUS = 0.85f
    private const val GLOW_ALPHA = 110
    private const val TITLE_GAP = 100f
    private const val BAR_HEIGHT = 18f
    private const val MIN_BAR = 0.03f
    private const val RANK_GAP = 28f
    private const val MAX_LIFTS = 5
    private const val PNG_QUALITY = 100
    private val BG = Color.rgb(0x0B, 0x0D, 0x17)
    private val BG_TOP = Color.rgb(0x1C, 0x16, 0x33)
    private val TRACK = Color.rgb(0x26, 0x28, 0x38)
    private val MUTED = Color.rgb(0x9A, 0x9C, 0xB0)
    private val AMBER = Color.rgb(0xF5, 0xB7, 0x4A)
    private val VIOLET = Color.rgb(0xB3, 0x9D, 0xFF)
}
