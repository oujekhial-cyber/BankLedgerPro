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

/** Photorealistic cloud cutout with slow drift and a brief lightning illumination. */
internal class CloudRenderer(context: Context) {
    private val cloud = BitmapFactory.decodeResource(context.resources, R.drawable.storm_cloud)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val flash = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = PorterDuffColorFilter(Color.rgb(215, 226, 255), PorterDuff.Mode.SRC_ATOP)
    }
    private val destination = RectF()
    fun draw(canvas: Canvas, width: Float, height: Float, time: Float, fade: Float, illumination: Float) {
        val image = cloud ?: return
        val targetWidth = width * 1.35f
        val targetHeight = targetWidth * image.height / image.width
        val x = -width * .19f + sin(time * .22f) * width * .035f
        val y = -targetHeight * .10f
        destination.set(x, y, x + targetWidth, y + targetHeight)
        paint.alpha = (235 * fade).toInt().coerceIn(0, 255)
        canvas.drawBitmap(image, null, destination, paint)
        if (illumination > 0f) {
            flash.alpha = (100 * illumination).toInt().coerceIn(0, 255)
            canvas.drawBitmap(image, null, destination, flash)
        }
    }
}
