package com.rahim.weatherwidget

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.sin

/** Shared renderer for the in-app preview and the non-touchable launcher overlay. */
internal class FogRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1f,
            intArrayOf(Color.argb(180, 237, 244, 246), Color.argb(90, 218, 231, 235), Color.TRANSPARENT),
            floatArrayOf(0f, .48f, 1f), Shader.TileMode.CLAMP)
    }
    fun draw(canvas: Canvas, width: Float, height: Float, time: Float, fade: Float) {
        val opacity = fade.coerceIn(0f, 1f)
        // A light veil and independently drifting, feathered layers leave the launcher visible.
        canvas.drawColor(Color.argb((48 * opacity).toInt(), 213, 226, 230))
        for (layer in 0 until 3) {
            for (i in 0 until 5) {
                val rx = width * (.42f + layer * .08f)
                val ry = height * (.12f + layer * .035f)
                val drift = time * width * (.012f + .005f * layer) * if (layer == 1) -1 else 1
                val x = ((i * width * .40f + drift + width * 2f) % (width * 2f)) - width * .5f
                val y = height * (.10f + i * .19f + layer * .04f) + sin(time * .35f + i + layer) * height * .015f
                paint.alpha = ((58 + layer * 15) * opacity).toInt().coerceIn(0, 255)
                canvas.save()
                canvas.translate(x, y)
                canvas.scale(rx, ry)
                canvas.drawCircle(0f, 0f, 1f, paint)
                canvas.restore()
            }
        }
    }
}
