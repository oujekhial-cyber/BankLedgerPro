package com.rahim.weatherwidget

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader

/** Warm lens bloom and faint optical ghosts; shared by preview and home screen. */
internal class SunRenderer {
    private fun gradient(vararg colors: Int) = RadialGradient(0f, 0f, 1f, colors, null, Shader.TileMode.CLAMP)
    private val bloom = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = gradient(Color.argb(235, 255, 252, 218), Color.argb(125, 255, 212, 137), Color.argb(35, 255, 190, 105), Color.TRANSPARENT)
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = gradient(Color.argb(140, 255, 232, 175), Color.argb(60, 255, 211, 142), Color.TRANSPARENT)
    }
    private val ghost = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = gradient(Color.argb(40, 219, 238, 229), Color.argb(70, 253, 221, 163), Color.TRANSPARENT)
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private fun oval(canvas: Canvas, x: Float, y: Float, rx: Float, ry: Float, paint: Paint, alpha: Int) {
        paint.alpha = alpha.coerceIn(0, 255)
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(rx, ry)
        canvas.drawCircle(0f, 0f, 1f, paint)
        canvas.restore()
    }
    fun draw(canvas: Canvas, width: Float, height: Float, time: Float, fade: Float) {
        val opacity = fade.coerceIn(0f, 1f)
        val progress = (time / EffectTiming.DURATION_SECONDS).coerceIn(0f, 1f)
        // The source is just beyond the upper-left edge and slowly travels right.
        val x = width * (-.06f + .24f * progress)
        val y = height * (.02f + .045f * progress + .005f * kotlin.math.sin(time * .28f))
        oval(canvas, x, y, width * .90f, height * .62f, glow, (150 * opacity).toInt())
        oval(canvas, x, y, width * .48f, height * .31f, bloom, (225 * opacity).toInt())
        // A broad soft streak runs across the scene without obscuring icons.
        canvas.save()
        canvas.rotate(-27f, x, y)
        oval(canvas, x + width * .28f, y + height * .15f, width * .75f, height * .065f, glow, (65 * opacity).toInt())
        canvas.restore()
        val cx = width * .5f; val cy = height * .5f
        for (i in 0 until 4) {
            val position = .5f + i * .43f
            val gx = x + (cx - x) * position
            val gy = y + (cy - y) * position
            val radius = width * (if (i == 2) .10f else .035f + i * .012f)
            oval(canvas, gx, gy, radius, radius, ghost, ((125 - i * 17) * opacity).toInt())
            ring.color = Color.argb(((35 - i * 5) * opacity).toInt().coerceIn(0, 255), 255, 232, 188)
            ring.strokeWidth = (width * .0018f).coerceAtLeast(1f)
            canvas.drawCircle(gx, gy, radius * .72f, ring)
        }
    }
}
