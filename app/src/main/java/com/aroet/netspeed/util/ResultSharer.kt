package com.aroet.netspeed.util

import android.content.ClipData
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import com.aroet.netspeed.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.aroet.netspeed.data.SpeedTestResult
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ResultSharer {

    suspend fun shareResult(context: Context, res: SpeedTestResult) {
        try {
            val file = withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "share").also { it.mkdirs() }
                dir.listFiles()?.filter { it.name.startsWith("speed_test_") }?.forEach { it.delete() }
                File(dir, "speed_test_${System.currentTimeMillis()}.png").also { out ->
                    val bitmap = renderCard(context, res)
                    FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    bitmap.recycle()
                }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share speed test result"))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Toast.makeText(context, "Couldn't share the result", Toast.LENGTH_SHORT).show()
        }
    }

    private fun renderCard(context: Context, res: SpeedTestResult): Bitmap {
        val bitmap = Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFFFAF9F5.toInt())
        val serif = ResourcesCompat.getFont(context, R.font.source_serif_semibold)
        val sans = ResourcesCompat.getFont(context, R.font.inter_regular)

        fun text(value: String, x: Float, y: Float, size: Float, color: Long, face: Typeface?): Float {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color.toInt()
                typeface = face
            }
            while (x + paint.measureText(value) > 1000f && paint.textSize > 20f) paint.textSize -= 2f
            canvas.drawText(value, x, y, paint)
            return paint.measureText(value)
        }

        val ink = 0xFF1F1E1D
        val muted = 0xFF6B6961
        val clay = 0xFFB5573A
        val sage = 0xFF3F715D
        val date = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(res.timestamp))

        text("NetSpeed", 80f, 140f, 72f, ink, serif)
        text(if (res.ispName.isNotBlank()) "${res.ispName} · $date" else date, 80f, 205f, 36f, muted, sans)

        fun block(label: String, bytes: Long, y: Float, color: Long) {
            val (value, unit) = if (bytes > 0L) Fmt.testSpeed(bytes) else "—" to ""
            text(label, 80f, y, 40f, color, sans)
            val width = text(value, 80f, y + 170f, 180f, ink, serif)
            text(unit, 104f + width, y + 170f, 52f, color, sans)
        }
        block("Download", res.downloadBps, 320f, clay)
        block("Upload", res.uploadBps, 590f, sage)

        val latency = if (res.lossPercent >= 0 && res.pingMs > 0L) {
            "Latency ${res.pingMs} ms · Jitter ${res.jitterMs} ms · Loss ${res.lossPercent}%"
        } else {
            "Latency unavailable"
        }
        text(latency, 80f, 900f, 36f, ink, sans)
        text("Server: ${res.server}", 80f, 955f, 32f, muted, sans)
        if (res.dataCapped) text("Metered test with about 50 MiB data cap", 80f, 1010f, 30f, muted, sans)
        return bitmap
    }
}
