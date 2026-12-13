package com.rahim.weatherwidget

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import kotlin.math.sin

/** Individually drifting cloud banks share one bitmap to limit memory use. */
internal class CloudRenderer(context: Context) {
    private val cloud = BitmapFactory.decodeResource(context.resources, R.drawable.storm_cloud)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val flash = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = PorterDuffColorFilter(Color.rgb(211, 225, 255), PorterDuff.Mode.SRC_ATOP)
    }
    private val destination = RectF()
    private val ratios = floatArrayOf(1.20f, 1.07f, 1.12f)
    private val offsets = floatArrayOf(-.40f, .25f, -.08f)
    private val yOffsets = floatArrayOf(-.14f, -.08f, .04f)
    private val speeds = floatArrayOf(.012f, -.016f, .008f)
    private val alphas = intArrayOf(160, 165, 200)
    fun draw(canvas: Canvas, width: Float, height: Float, time: Float, fade: Float, illumination: Float) {
        val image = cloud ?: return
        for (layer in 0..2) {
            val targetWidth = width * ratios[layer]
            val targetHeight = targetWidth * image.height / image.width
            val drift = sin(time * .18f + layer * 1.7f) * width * .035f + time * width * speeds[layer]
            val x = width * offsets[layer] + drift
            val y = targetHeight * yOffsets[layer] + sin(time * .14f + layer) * height * .007f
            destination.set(x, y, x + targetWidth, y + targetHeight)
            paint.alpha = (alphas[layer] * fade).toInt().coerceIn(0, 255)
            canvas.save()
            if (layer == 1) canvas.scale(-1f, 1f, destination.centerX(), destination.centerY())
            canvas.drawBitmap(image, null, destination, paint)
            if (illumination > 0f) {
                flash.alpha = (80 * illumination * fade).toInt().coerceIn(0, 255)
                canvas.drawBitmap(image, null, destination, flash)
            }
            canvas.restore()
        }
    }
}
