package com.rahim.weatherwidget

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.min
import kotlin.random.Random

/** Draws a translucent misted pane and animated beads. No screen capture or true background blur. */
internal class RainGlassRenderer(private val density: Float) {
    private data class Bead(var x: Float, var y: Float, var radius: Float, var born: Float, var drift: Float, var life: Float)
    private val random = Random(327)
    private val beads = mutableListOf<Bead>()
    private var nextSpawn = 0f
    private val fog = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1f,
            intArrayOf(Color.TRANSPARENT, Color.argb(12, 224, 239, 243), Color.argb(100, 218, 233, 237)),
            floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
    }
    private val haze = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1f,
            intArrayOf(Color.argb(50, 230, 242, 244), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val oval = android.graphics.RectF()

    fun impact(x: Float, y: Float, time: Float) {
        if (beads.size >= 75) return
        beads.add(Bead(x, y, (2.5f + random.nextFloat() * 3.5f) * density, time,
            (3f + random.nextFloat() * 10f) * density, 3f + random.nextFloat() * 4f))
    }

    fun draw(canvas: Canvas, width: Float, height: Float, time: Float, dt: Float, fade: Float) {
        val visibility = (time / 1.8f).coerceIn(0f, 1f) * fade
        // A veil, not actual blur: launcher icons remain visible and usable beneath the overlay.
        canvas.drawColor(Color.argb((13 * visibility).toInt(), 216, 231, 235))
        fog.alpha = (150 * visibility).toInt().coerceIn(0, 255)
        canvas.save(); canvas.translate(width * .5f, height * .5f); canvas.scale(width * .78f, height * .78f)
        canvas.drawCircle(0f, 0f, 1f, fog); canvas.restore()
        for (i in 0..2) {
            haze.alpha = (75 * visibility).toInt().coerceIn(0, 255)
            val x = width * (.15f + i * .37f) + kotlin.math.sin(time * .16f + i) * width * .04f
            val y = height * (.2f + i * .28f)
            canvas.save(); canvas.translate(x, y); canvas.scale(width * .45f, height * .18f)
            canvas.drawCircle(0f, 0f, 1f, haze); canvas.restore()
        }
        if (time >= nextSpawn) {
            nextSpawn = time + .10f + random.nextFloat() * .14f
            if (beads.size < 75) beads.add(Bead(random.nextFloat() * width, random.nextFloat() * height,
                (1.5f + random.nextFloat() * 4.2f) * density, time, (2f + random.nextFloat() * 12f) * density,
                3f + random.nextFloat() * 4f))
        }
        val iterator = beads.iterator()
        while (iterator.hasNext()) {
            val bead = iterator.next()
            val age = time - bead.born
            if (age >= bead.life || bead.y > height + bead.radius) { iterator.remove(); continue }
            val appear = min(1f, age * 3f).coerceAtLeast(0f)
            val disappear = min(1f, (bead.life - age) * 1.2f).coerceAtLeast(0f)
            val alpha = fade * appear * disappear
            // Some droplets cling; larger droplets slowly slide down the glass.
            if (bead.radius > 3.8f * density && age > .5f) bead.y += bead.drift * dt
            val r = bead.radius
            if (age < .35f) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = maxOf(1f, density * .55f)
                paint.color = Color.argb((115 * alpha * (1f - age / .35f)).toInt().coerceIn(0, 255), 226, 246, 255)
                canvas.drawCircle(bead.x, bead.y, r * (1f + age * 5f), paint)
                paint.style = Paint.Style.FILL
            }
            paint.color = Color.argb((80 * alpha).toInt().coerceIn(0, 255), 18, 43, 56)
            oval.set(bead.x-r, bead.y-r*.7f, bead.x+r, bead.y+r*1.25f); canvas.drawOval(oval, paint)
            paint.color = Color.argb((100 * alpha).toInt().coerceIn(0, 255), 189, 223, 234)
            oval.set(bead.x-r*.72f, bead.y-r*.64f, bead.x+r*.68f, bead.y+r*.90f); canvas.drawOval(oval, paint)
            paint.color = Color.argb((220 * alpha).toInt().coerceIn(0, 255), 244, 254, 255)
            canvas.drawCircle(bead.x-r*.30f, bead.y-r*.30f, maxOf(.7f, r*.19f), paint)
        }
    }
}
