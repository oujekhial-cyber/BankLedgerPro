package com.rahim.weatherwidget

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.RectF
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
        if (weather == Weather.RAINY && intent.getBooleanExtra("from_widget", false)) {
            if (RainAccessibilityService.instance != null) {
                finish()
                android.os.Handler(mainLooper).postDelayed({ RainAccessibilityService.instance?.playWhenHome() }, 350)
            } else {
                android.app.AlertDialog.Builder(this)
                    .setTitle("فعال‌سازی افکت روی صفحه اصلی")
                    .setMessage("برای تشخیص محدوده آیکون‌ها و ویجت‌ها، سرویس دسترس‌پذیری «افکت باران صفحه اصلی» را فعال کنید. برنامه فقط هنگام پخش افکت، محدوده‌های صفحه اصلی را می‌خواند و متن یا محتوای آنها را ذخیره یا ارسال نمی‌کند. بعد از فعال‌سازی به صفحه اصلی برگردید و دوباره ویجت را لمس کنید.")
                    .setPositiveButton("تنظیمات دسترس‌پذیری") { _, _ ->
                        startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)); finish()
                    }
                    .setNegativeButton("انصراف") { _, _ -> finish() }
                    .setOnCancelListener { finish() }.show()
            }
            return
        }
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        setContentView(WeatherScene(weather) { finish() })
    }
    private data class Particle(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float)
    private inner class WeatherScene(val weather: Weather, val done: () -> Unit) : View(this@WeatherAnimationActivity) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val start = SystemClock.uptimeMillis()
        private val rainBackground = if (weather == Weather.RAINY) BitmapFactory.decodeResource(resources, R.drawable.rain_scene) else null
        val random = Random(42)
        val particles = List(180) { Particle(random.nextFloat(), random.nextFloat(), .45f + random.nextFloat() * .85f, .5f + random.nextFloat(), random.nextFloat() * 6.28f) }
        init { setOnClickListener { done() } }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val t = (SystemClock.uptimeMillis() - start) / 1000f
            if (t >= 4.5f) { done(); return }
            val fade = min(1f, min(t / .5f, (4.5f - t) / .7f)).coerceAtLeast(0f)
            val w = width.toFloat(); val h = height.toFloat()
            if (weather != Weather.RAINY) canvas.drawColor(Color.argb((85 * fade).toInt(), 7, 17, 32))
            when (weather) {
                Weather.SUNNY -> sun(canvas, w, h, t, fade)
                Weather.CLOUDY -> clouds(canvas, w, h, t, fade)
                Weather.RAINY -> rain(canvas, w, h, t, fade)
                Weather.SNOWY -> {
                    clouds(canvas, w, h, t, fade)
                    particles.take(110).forEach { p ->
                        val x = p.x * w + sin(t * 1.3f + p.phase) * 24
                        val y = ((p.y + t * p.speed * .15f) % 1.2f) * h - h * .1f
                        paint.shader = null
                        paint.color = Color.argb((210 * fade).toInt(), 239, 249, 255)
                        canvas.drawCircle(x, y, 3.8f * p.size, paint)
                    }
                }
            }
            postInvalidateOnAnimation()
        }
        private fun rain(c: Canvas, w: Float, h: Float, t: Float, fade: Float) {
            val bitmap = rainBackground ?: return
            // Fill the screen without stretching; a subtle push-in gives the still scene depth.
            val scale = max(w / bitmap.width, h / bitmap.height) * (1.03f + t * .004f)
            val bw = bitmap.width * scale; val bh = bitmap.height * scale
            paint.shader = null
            paint.color = Color.WHITE
            paint.alpha = (255 * fade).toInt()
            paint.isFilterBitmap = true
            c.drawBitmap(bitmap, null, RectF((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2), paint)
            paint.alpha = 255

            // Three depths of fine rain with distinct speeds, opacity and streak lengths.
            paint.strokeCap = Paint.Cap.ROUND
            particles.forEachIndexed { index, p ->
                val depth = index % 3
                val speed = (.32f + depth * .17f) * p.speed
                val progress = (p.y + t * speed) % 1.15f
                val x = p.x * (w + 80f) - 40f - progress * (12f + depth * 7f)
                val y = progress * h - h * .1f
                val length = (8f + depth * 12f) * p.size * resources.displayMetrics.density
                paint.strokeWidth = (.35f + depth * .32f) * resources.displayMetrics.density
                paint.color = Color.argb(((55 + depth * 28) * fade).toInt(), 218, 237, 239)
                c.drawLine(x, y, x - length * .13f, y + length, paint)
            }
            paint.strokeCap = Paint.Cap.BUTT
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
