package com.aroet.netspeed.service

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

/** Draws high-contrast, ultra-readable speed number + unit bitmap for status-bar icon. */
object StatusIcon {
    private const val SIZE = 192

    private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
        isDither = true
    }
    private val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
        isDither = true
    }

    fun render(value: String, unit: String): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)

        var size = 124f
        numberPaint.textSize = size
        while (numberPaint.measureText(value) > SIZE - 4 && size > 40f) {
            size -= 4f
            numberPaint.textSize = size
        }
        canvas.drawText(value, SIZE / 2f, 106f, numberPaint)

        var unitSize = 52f
        unitPaint.textSize = unitSize
        while (unitPaint.measureText(unit) > SIZE - 4 && unitSize > 24f) {
            unitSize -= 2f
            unitPaint.textSize = unitSize
        }
        canvas.drawText(unit, SIZE / 2f, 170f, unitPaint)
        return bmp
    }
}
