package com.aroet.netspeed.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.aroet.netspeed.data.SpeedTestResult
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ResultSharer {

    fun shareResult(context: Context, res: SpeedTestResult) {
        val bitmap = renderCard(res)
        val cacheDir = File(context.cacheDir, "share").also { it.mkdirs() }
        val file = File(cacheDir, "speed_test_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share Speed Test Result")
        context.startActivity(chooser)
    }

    private fun renderCard(res: SpeedTestResult): Bitmap {
        val width = 1080
        val height = 1080
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, height.toFloat(), 0xFF121824.toInt(), 0xFF0A0D14.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E2638.toInt()
            style = Paint.Style.FILL
        }
        val cardRect = RectF(60f, 60f, width - 60f, height - 60f)
        canvas.drawRoundRect(cardRect, 40f, 40f, cardPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 64f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        canvas.drawText("NetSpeed Result", 120f, 160f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF8A99AD.toInt()
            textSize = 36f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val dateStr = SimpleDateFormat("MMM dd, yyyy · HH:mm", Locale.getDefault()).format(Date(res.timestamp))
        val ispText = if (res.ispName.isNotBlank()) "${res.ispName} · $dateStr" else dateStr
        canvas.drawText(ispText, 120f, 220f, subPaint)
        if (res.dataCapped) canvas.drawText("Metered test · about 50 MiB data cap", 120f, 285f, subPaint)

        val (downVal, downUnit) = Fmt.testSpeed(res.downloadBps)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF00E676.toInt()
            textSize = 42f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        canvas.drawText("DOWNLOAD", 120f, 360f, labelPaint)

        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 140f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        canvas.drawText(downVal, 120f, 500f, valPaint)

        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF00E676.toInt()
            textSize = 50f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        canvas.drawText(downUnit, 120f + valPaint.measureText(downVal) + 20f, 500f, unitPaint)

        val (upVal, upUnit) = if (res.uploadBps > 0L) Fmt.testSpeed(res.uploadBps) else "—" to ""
        val upLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF29B6F6.toInt()
            textSize = 42f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        canvas.drawText("UPLOAD", 120f, 620f, upLabelPaint)

        canvas.drawText(upVal, 120f, 760f, valPaint)
        val upUnitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF29B6F6.toInt()
            textSize = 50f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        canvas.drawText(upUnit, 120f + valPaint.measureText(upVal) + 20f, 760f, upUnitPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 38f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val pingText = if (res.lossPercent >= 0 && res.pingMs > 0L) {
            "TCP latency: ${res.pingMs} ms   |   Jitter: ${res.jitterMs} ms   |   Loss: ${res.lossPercent}%   |   Server: ${res.server}"
        } else {
            "Latency unavailable   |   Server: ${res.server}"
        }
        canvas.drawText(pingText, 120f, 920f, footerPaint)

        return bitmap
    }
}
