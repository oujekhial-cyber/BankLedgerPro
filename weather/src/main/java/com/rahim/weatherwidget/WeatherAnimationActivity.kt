package com.rahim.weatherwidget

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.*
import kotlin.random.Random

class WeatherAnimationActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val weather = runCatching { Weather.valueOf(intent.getStringExtra("weather") ?: "") }.getOrDefault(Settings.weather(this))
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        setContentView(WeatherScene(weather) { finish() })
    }
    private data class Particle(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float)
    private inner class WeatherScene(val weather: Weather, val done: () -> Unit) : View(this@WeatherAnimationActivity) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val start = SystemClock.uptimeMillis()
        val random = Random(42)
        val particles = List(110) { Particle(random.nextFloat(), random.nextFloat(), .45f + random.nextFloat() * .85f, .5f + random.nextFloat(), random.nextFloat() * 6.28f) }
        init { setOnClickListener { done() } }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val t = (SystemClock.uptimeMillis() - start) / 1000f
            if (t >= 4.5f) { done(); return }
            val fade = min(1f, min(t / .5f, (4.5f - t) / .7f)).coerceAtLeast(0f)
            val w = width.toFloat(); val h = height.toFloat()
            canvas.drawColor(Color.argb((85 * fade).toInt(), 7, 17, 32))
            when (weather) {
                Weather.SUNNY -> sun(canvas, w, h, t, fade)
                Weather.CLOUDY -> clouds(canvas, w, h, t, fade)
                Weather.RAINY, Weather.SNOWY -> {
                    clouds(canvas, w, h, t, fade)
                    particles.forEach { p ->
                        val x = (p.x * w + sin(t * 1.3f + p.phase) * if (weather == Weather.SNOWY) 24 else 4)
                        val y = ((p.y + t * p.speed * if (weather == Weather.RAINY) .48f else .15f) % 1.2f) * h - h * .1f
                        paint.shader = null
                        if (weather == Weather.RAINY) {
                            paint.color = Color.argb((150 * fade).toInt(), 184, 225, 255); paint.strokeWidth = 2.2f * p.size
                            canvas.drawLine(x, y, x - 12 * p.size, y + 34 * p.size, paint)
                        } else {
                            paint.color = Color.argb((210 * fade).toInt(), 239, 249, 255)
                            canvas.drawCircle(x, y, 3.8f * p.size, paint)
                        }
                    }
                }
            }
            postInvalidateOnAnimation()
        }
        private fun clouds(c: Canvas, w: Float, h: Float, t: Float, fade: Float) {
            for (i in 0..4) {
                val x = ((i * .32f * w + t * (8 + i * 2)) % (w * 1.6f)) - w * .3f
                val y = h * (.14f + (i % 3) * .095f)
                val s = w * (.13f + (i % 2) * .04f)
                paint.shader = null; paint.color = Color.argb((125 * fade).toInt(), 201, 218, 232)
                c.drawOval(x - s, y, x + s, y + s * .7f, paint)
                c.drawCircle(x - s * .4f, y, s * .48f, paint); c.drawCircle(x + s * .12f, y - s * .17f, s * .65f, paint); c.drawCircle(x + s * .58f, y + s * .03f, s * .4f, paint)
            }
        }
        private fun sun(c: Canvas, w: Float, h: Float, t: Float, fade: Float) {
            val x = w * .5f; val y = h * .32f; val r = w * .16f
            paint.shader = RadialGradient(x, y, r * 3.4f, intArrayOf(Color.argb((115 * fade).toInt(), 255, 215, 119), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r * 3.4f, paint); paint.shader = null
            paint.color = Color.argb((105 * fade).toInt(), 255, 226, 161); paint.strokeWidth = 3f
            for (i in 0 until 16) {
                val a = i * 2 * PI / 16 + t * .09
                c.drawLine(x + cos(a).toFloat() * r * 1.3f, y + sin(a).toFloat() * r * 1.3f, x + cos(a).toFloat() * r * 2.3f, y + sin(a).toFloat() * r * 2.3f, paint)
            }
            paint.shader = RadialGradient(x - r * .3f, y - r * .3f, r * 1.6f, intArrayOf(Color.argb((250 * fade).toInt(), 255, 250, 211), Color.argb((230 * fade).toInt(), 255, 188, 71)), null, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, paint); paint.shader = null
        }
    }
}
