package com.bestrong.mobile.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.bestrong.core.io.ProfileLink
import com.bestrong.core.io.SharedProfile
import com.bestrong.core.library.ExerciseLibrary
import com.bestrong.core.util.WeightUnit
import com.bestrong.mobile.shared.R
import com.bestrong.mobile.ui.components.displayName
import java.io.File
import java.io.FileOutputStream

/** Perfil compartido sin servidor: enlace (texto) o imagen con la tarjeta y el QR. */
object ProfileShare {
    fun link(profile: SharedProfile): String = ProfileLink.encode(profile)

    fun shareLink(context: Context, profile: SharedProfile) {
        val text = context.getString(R.string.social_share_message, profile.name) + "\n" + link(profile)
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, context.getString(R.string.social_share_chooser)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** PNG con el nombre, los totales, los mejores 1RM y el QR grande, por el FileProvider de siempre. */
    fun shareImage(context: Context, profile: SharedProfile, unit: WeightUnit) {
        val bitmap = image(context, profile, unit)
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "bestrong-profile.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        bitmap.recycle()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, context.getString(R.string.social_share_message, profile.name) + "\n" + link(profile))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(send, context.getString(R.string.social_share_chooser)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** La tarjeta en los colores de Aurora: fondo negro azulado, violeta para el nombre y ámbar para los récords. */
    fun image(context: Context, profile: SharedProfile, unit: WeightUnit): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(BG)
        val title = paint(TITLE_SIZE, Color.WHITE, bold = true)
        val label = paint(LABEL_SIZE, MUTED)
        val figure = paint(FIGURE_SIZE, Color.WHITE, bold = true)
        var y = PAD + TITLE_SIZE
        c.drawText(profile.name, PAD, y, title)
        y += LINE
        c.drawText(context.getString(R.string.social_share_profile_sub), PAD, y, label)
        y += LINE * 2
        // Totales en tres columnas
        val col = (W - PAD * 2) / 3
        val totals = listOf(
            "${profile.totals.workouts}" to context.getString(R.string.aur_profile_workouts),
            unit.format(profile.totals.volumeKg, withUnit = true) to context.getString(R.string.social_volume),
            "${profile.totals.streakWeeks} " + context.getString(R.string.aur_profile_weeks_unit) to context.getString(R.string.aur_profile_streak),
        )
        totals.forEachIndexed { i, (v, l) ->
            c.drawText(v, PAD + col * i, y, figure)
            c.drawText(l, PAD + col * i, y + LINE, label)
        }
        y += LINE * 3
        val record = paint(BODY_SIZE, AMBER, bold = true)
        val body = paint(BODY_SIZE, Color.WHITE)
        profile.records.entries.take(MAX_RECORDS).forEach { (id, kg) ->
            val name = ExerciseLibrary.byId(id)?.displayName(context) ?: id
            c.drawText(name, PAD, y, body)
            val v = unit.format(kg, withUnit = true)
            c.drawText(v, W - PAD - record.measureText(v), y, record)
            y += LINE
        }
        // QR grande sobre una tarjeta blanca, centrado abajo
        val qrSize = H - y.toInt() - PAD.toInt() * 3
        val qr = RoutineShare.qr(link(profile), qrSize)
        val left = (W - qrSize) / 2f
        val top = y + PAD / 2
        c.drawRoundRect(RectF(left - QR_FRAME, top - QR_FRAME, left + qrSize + QR_FRAME, top + qrSize + QR_FRAME), CORNER, CORNER, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        c.drawBitmap(qr, left, top, null)
        qr.recycle()
        val footer = context.getString(R.string.social_image_footer)
        c.drawText(footer, (W - label.measureText(footer)) / 2, H - PAD, label.apply { color = VIOLET })
        return bmp
    }

    private fun paint(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private const val W = 1080
    private const val H = 1600
    private const val PAD = 64f
    private const val LINE = 52f
    private const val TITLE_SIZE = 72f
    private const val FIGURE_SIZE = 56f
    private const val BODY_SIZE = 40f
    private const val LABEL_SIZE = 32f
    private const val QR_FRAME = 16f
    private const val CORNER = 28f
    private const val MAX_RECORDS = 3
    private const val PNG_QUALITY = 100
    private val BG = Color.rgb(0x0B, 0x0D, 0x17)
    private val MUTED = Color.rgb(0x9A, 0x9C, 0xB0)
    private val AMBER = Color.rgb(0xF5, 0xB7, 0x4A)
    private val VIOLET = Color.rgb(0xB3, 0x9D, 0xFF)
}
