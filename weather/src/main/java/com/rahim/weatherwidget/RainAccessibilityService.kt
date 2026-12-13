package com.rahim.weatherwidget

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Reads only geometry from the currently active home screen, and only on explicit playback. */
class RainAccessibilityService : AccessibilityService() {
    companion object { var instance: RainAccessibilityService? = null; private set }
    private val handler = Handler(Looper.getMainLooper())
    private var overlay: WeatherOverlay? = null
    private var lastWidgetBounds: Rect? = null
    private var lastWidgetClick = 0L
    private val windowManager by lazy { getSystemService(Context.WINDOW_SERVICE) as WindowManager }
    private fun homePackage(): String? = packageManager.resolveActivity(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
    )?.activityInfo?.packageName

    override fun onServiceConnected() { super.onServiceConnected(); instance = this; AppDiagnostics.event(this, "service_connected") }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED && pkg == homePackage()) {
            // Check only the clicked node; traversing every clicked launcher subtree may stall
            // an accessibility service on launchers with very large trees.
            val source = event.source ?: return
            if (source.contentDescription?.toString() == getString(R.string.widget_accessibility_label)) {
                val rect = Rect()
                source.getBoundsInScreen(rect)
                if (source.isVisibleToUser && rect.width() > 20 && rect.height() > 20) {
                    lastWidgetBounds = rect
                    lastWidgetClick = SystemClock.uptimeMillis()
                }
            }
            source.recycle()
        }
        if (overlay != null && event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            pkg != homePackage() && pkg != packageName) {
            // Some launchers emit transient system-window events while still active.
            // Close only after checking the actual active window, not the event alone.
            val active = rootInActiveWindow
            val activePackage = active?.packageName?.toString()
            active?.recycle()
            if (activePackage != homePackage() && activePackage != packageName) {
                AppDiagnostics.event(this, "overlay_closed_active_window_changed")
                removeOverlay()
            }
        }
    }
    override fun onInterrupt() { AppDiagnostics.event(this, "service_interrupted"); removeOverlay() }
    override fun onDestroy() { AppDiagnostics.event(this, "service_destroyed"); handler.removeCallbacksAndMessages(null); removeOverlay(); if (instance === this) instance = null; super.onDestroy() }

    fun playWhenHome(widgetBounds: Rect?, weather: Weather, attempt: Int = 0) {
        if (attempt == 0) AppDiagnostics.event(this, "play_requested_${weather.name}")
        val home = homePackage()
        val root = rootInActiveWindow
        if (root == null || home == null || root.packageName?.toString() != home) {
            root?.recycle()
            if (attempt < 12) handler.postDelayed({ playWhenHome(widgetBounds, weather, attempt + 1) }, 200)
            else {
                AppDiagnostics.event(this, if (home == null) "home_unavailable" else if (root == null) "active_window_unavailable" else "active_window_not_home")
                android.widget.Toast.makeText(this, "صفحه اصلی شناسایی نشد؛ دوباره ویجت را لمس کنید.", android.widget.Toast.LENGTH_SHORT).show()
            }
            return
        }
        val metrics = resources.displayMetrics
        val targets = mutableListOf<Rect>()
        fun valid(rect: Rect?) = rect != null && rect.width() > 20 && rect.height() > 20 &&
            rect.left >= 0 && rect.top >= 0 && rect.right <= metrics.widthPixels && rect.bottom <= metrics.heightPixels
        // The current tap's source is authoritative; a recent matched accessibility event
        // is a fallback only, so a stale event cannot override a newer widget tap.
        val recent = lastWidgetBounds?.takeIf { SystemClock.uptimeMillis() - lastWidgetClick < 3000 }
        val candidate = if (valid(widgetBounds)) widgetBounds else recent
        lastWidgetBounds = null
        if (valid(candidate)) {
            targets.add(Rect(candidate!!))
        } else {
            collectBounds(root, targets, metrics.widthPixels, metrics.heightPixels, 0, intArrayOf(120))
            // Do not guess which widget was tapped when multiple matches are exposed.
            if (targets.size != 1) targets.clear()
        }
        root.recycle()
        AppDiagnostics.event(this, if (targets.isEmpty()) "widget_bounds_unavailable" else "widget_bounds_found")
        removeOverlay()
        val scene = createWeatherOverlay(this, weather, targets) {
            AppDiagnostics.event(this, "overlay_animation_finished")
            removeOverlay()
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        try { windowManager.addView(scene, params); overlay = scene; AppDiagnostics.event(this, "overlay_added") } catch (error: RuntimeException) {
            AppDiagnostics.event(this, "overlay_add_failed_${error.javaClass.simpleName}")
            runCatching { AppDiagnostics.record(this, error) }
            overlay = null
            android.widget.Toast.makeText(this, "نمایش افکت ممکن نشد؛ تنظیمات دسترس‌پذیری را بررسی کنید.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    private fun collectBounds(node: AccessibilityNodeInfo, out: MutableList<Rect>, width: Int, height: Int, depth: Int, remaining: IntArray) {
        if (depth > 12 || remaining[0] <= 0 || out.size >= 2) return
        remaining[0]--
        val rect = Rect(); node.getBoundsInScreen(rect)
        if (node.isVisibleToUser && node.contentDescription?.toString() == getString(R.string.widget_accessibility_label) &&
            rect.width() > 20 && rect.height() > 20 && rect.width() <= width && rect.height() < height &&
            rect.bottom > 0 && rect.top < height && out.none { it == rect }) out.add(rect)
        for (i in 0 until min(node.childCount, 40)) {
            if (remaining[0] <= 0 || out.size >= 2) break
            val child = node.getChild(i) ?: continue
            try { collectBounds(child, out, width, height, depth + 1, remaining) }
            finally { child.recycle() }
        }
    }
    private fun removeOverlay() {
        val old = overlay ?: return
        overlay = null
        AppDiagnostics.event(this, "overlay_removed")
        old.stop()
        try { windowManager.removeView(old) } catch (_: IllegalArgumentException) { }
    }
}

internal fun createWeatherOverlay(context: Context, weather: Weather, bounds: List<Rect>, finish: () -> Unit): WeatherOverlay =
    when (weather) {
        Weather.SNOWY -> SnowOverlay(context, bounds, finish)
        Weather.CLOUDY -> StormOverlay(context, finish)
        Weather.FOGGY -> FogOverlay(context, finish)
        Weather.SUNNY -> SunOverlay(context, finish)
        Weather.RAINY -> RainOverlay(context, bounds, finish)
    }

internal abstract class WeatherOverlay(context: Context) : View(context) {
    protected var stopped = false
    private var completionQueued = false
    private var loggedFirstFrame = false
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        AppDiagnostics.event(context, "overlay_attached_${javaClass.simpleName}")
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!loggedFirstFrame) {
            loggedFirstFrame = true
            AppDiagnostics.event(context, "overlay_first_frame_${javaClass.simpleName}")
        }
    }
    fun stop() { stopped = true }
    // Removing the window during ViewRoot's draw traversal can break some launchers.
    // Defer completion until the current frame has finished, and schedule it only once.
    protected fun finishAfterFrame(action: () -> Unit) {
        if (completionQueued || stopped) return
        completionQueued = true
        post { if (!stopped) action() }
    }
}

private class RainOverlay(context: Context, private val bounds: List<Rect>, private val finish: () -> Unit) : WeatherOverlay(context) {
    private data class Drop(var x: Float, var y: Float, var speed: Float, var length: Float, var alpha: Int, var glassY: Float)
    private data class Splash(val x: Float, val y: Float, val started: Long, val size: Float)
    private val random = Random(SystemClock.uptimeMillis())
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val drops = mutableListOf<Drop>()
    private val splashes = mutableListOf<Splash>()
    private val glass = RainGlassRenderer(resources.displayMetrics.density)
    private val location = IntArray(2)
    private var started = 0L
    private var previous = 0L
    private val density = resources.displayMetrics.density
    private fun reset(d: Drop, initial: Boolean = false) {
        d.x = random.nextFloat() * (width + height * .18f) - height * .18f
        d.y = if (initial) random.nextFloat() * height else -random.nextFloat() * height * .25f - 20f
        d.speed = (400f + random.nextFloat() * 650f) * density
        d.length = (15f + random.nextFloat() * 18f) * density
        d.alpha = 155 + random.nextInt(91)
        d.glassY = if (random.nextFloat() < .12f) height * (.1f + random.nextFloat() * .8f) else Float.POSITIVE_INFINITY
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (stopped || width == 0 || height == 0) return
        val now = SystemClock.uptimeMillis()
        if (started == 0L) { started = now; previous = now; repeat(145) { drops.add(Drop(0f, 0f, 0f, 0f, 0, 0f).also { reset(it, true) }) } }
        val elapsed = now - started
        if (elapsed >= EffectTiming.DURATION_MS) { finishAfterFrame(finish); return }
        val dt = min((now - previous) / 1000f, .05f); previous = now
        val fade = EffectTiming.fade(elapsed)
        getLocationOnScreen(location)
        paint.strokeCap = Paint.Cap.ROUND
        for (drop in drops) {
            val oldX = drop.x
            val oldY = drop.y
            val nextY = oldY + drop.speed * dt
            val nextX = oldX + (nextY - oldY) * .16f
            var hitY = height.toFloat() - 2f * density // The bottom edge acts as the ground.
            for (r in bounds) {
                val top = (r.top - location[1]).toFloat()
                if (oldY <= top && nextY >= top) {
                    val fraction = (top - oldY) / (nextY - oldY)
                    val crossingX = oldX + (nextX - oldX) * fraction
                    if (crossingX >= r.left - location[0] && crossingX <= r.right - location[0] && top < hitY) hitY = top
                }
            }
            val hitsGlass = oldY <= drop.glassY && nextY >= drop.glassY && drop.glassY < hitY
            if (hitsGlass) {
                val fraction = (drop.glassY - oldY) / (nextY - oldY)
                val hitX = oldX + (nextX - oldX) * fraction
                if (hitX in 0f..width.toFloat()) glass.impact(hitX, drop.glassY, elapsed / 1000f)
                reset(drop)
            } else if (oldY <= hitY && nextY >= hitY) {
                val fraction = (hitY - oldY) / (nextY - oldY)
                val hitX = oldX + (nextX - oldX) * fraction
                if (hitX in 0f..width.toFloat() && splashes.size < 180) splashes.add(Splash(hitX, hitY, now, (3f + random.nextFloat() * 4f) * density))
                reset(drop)
            } else if (nextY > height || nextX > width + drop.length) reset(drop) else { drop.x = nextX; drop.y = nextY }
            // A soft dark edge makes bright rain visible on pale wallpapers too.
            paint.strokeWidth = max(3f, density * 3f)
            paint.color = Color.argb((100 * fade).toInt(), 19, 40, 53)
            canvas.drawLine(drop.x - drop.length * .16f, drop.y - drop.length, drop.x, drop.y, paint)
            paint.color = Color.argb((drop.alpha * fade).toInt(), 226, 247, 255)
            paint.strokeWidth = max(2f, density * 1.9f)
            canvas.drawLine(drop.x - drop.length * .16f, drop.y - drop.length, drop.x, drop.y, paint)
        }
        glass.draw(canvas, width.toFloat(), height.toFloat(), elapsed / 1000f, dt, fade)
        val iterator = splashes.iterator()
        while (iterator.hasNext()) {
            val splash = iterator.next(); val age = (now - splash.started) / 420f
            if (age >= 1f) { iterator.remove(); continue }
            paint.color = Color.argb((200 * (1f - age) * fade).toInt().coerceIn(0, 255), 225, 247, 255)
            for (i in -2..2) {
                val x = splash.x + i * splash.size * age * 1.8f
                val y = splash.y - splash.size * (1f - age) * age * (3f - kotlin.math.abs(i) * .4f)
                canvas.drawCircle(x, y, max(.6f, density * (1f - age)), paint)
            }
        }
        postInvalidateOnAnimation()
    }
}

/** Snow rests only on the selected widget and on the bottom of the screen. */
private class SnowOverlay(context: Context, private val bounds: List<Rect>, private val finish: () -> Unit) : WeatherOverlay(context) {
    private data class Flake(var x: Float, var y: Float, var speed: Float, var radius: Float, var phase: Float, var alpha: Int)
    private data class Settled(val x: Float, val y: Float, val radius: Float)
    private val random = Random(SystemClock.uptimeMillis())
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flakes = mutableListOf<Flake>()
    private val settled = mutableListOf<Settled>()
    private val snowCap = android.graphics.Path()
    private val location = IntArray(2)
    private val density = resources.displayMetrics.density
    private var started = 0L
    private var previous = 0L

    private fun reset(flake: Flake, initial: Boolean = false) {
        flake.x = random.nextFloat() * (width + 40f * density) - 20f * density
        flake.y = if (initial) random.nextFloat() * height else -random.nextFloat() * height * .25f - 5f * density
        flake.speed = (55f + random.nextFloat() * 115f) * density
        flake.radius = (1.3f + random.nextFloat() * 2.5f) * density
        flake.phase = random.nextFloat() * 6.28f
        flake.alpha = 175 + random.nextInt(76)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (stopped || width == 0 || height == 0) return
        val now = SystemClock.uptimeMillis()
        if (started == 0L) {
            started = now; previous = now
            repeat(150) { flakes.add(Flake(0f, 0f, 0f, 0f, 0f, 0).also { reset(it, true) }) }
        }
        val elapsed = now - started
        if (elapsed >= EffectTiming.DURATION_MS) { finishAfterFrame(finish); return }
        val dt = min((now - previous) / 1000f, .05f)
        previous = now
        val fade = EffectTiming.fade(elapsed)
        val time = elapsed / 1000f
        getLocationOnScreen(location)
        for (flake in flakes) {
            val oldX = flake.x; val oldY = flake.y
            val nextY = oldY + flake.speed * dt
            val nextX = oldX + (flake.speed * .12f + kotlin.math.sin(time * 2f + flake.phase) * 18f * density) * dt
            var hitY = height.toFloat() - 2f * density
            for (r in bounds) {
                val top = (r.top - location[1]).toFloat()
                if (oldY <= top && nextY >= top) {
                    val fraction = (top - oldY) / (nextY - oldY)
                    val crossingX = oldX + (nextX - oldX) * fraction
                    if (crossingX >= r.left - location[0] && crossingX <= r.right - location[0] && top < hitY) hitY = top
                }
            }
            if (oldY <= hitY && nextY >= hitY) {
                val fraction = (hitY - oldY) / (nextY - oldY)
                val hitX = oldX + (nextX - oldX) * fraction
                if (hitX in 0f..width.toFloat() && settled.size < 350) settled.add(Settled(hitX, hitY, flake.radius))
                reset(flake)
            } else if (nextY > height || nextX > width + 30f * density) reset(flake)
            else { flake.x = nextX; flake.y = nextY }
            // Dark halo keeps the flakes visible against pale wallpapers.
            paint.color = Color.argb((65 * fade).toInt(), 32, 51, 68)
            canvas.drawCircle(flake.x, flake.y, flake.radius + density * .8f, paint)
            paint.color = Color.argb((flake.alpha * fade).toInt(), 244, 251, 255)
            canvas.drawCircle(flake.x, flake.y, flake.radius, paint)
            if (flake.radius > 3f * density) {
                paint.color = Color.argb((110 * fade).toInt(), 255, 255, 255)
                canvas.drawCircle(flake.x - flake.radius * .25f, flake.y - flake.radius * .25f, flake.radius * .24f, paint)
            }
        }
        // Build up a continuous, slightly uneven snow cap over the actual widget edge.
        val accumulation = (elapsed / 3000f).coerceIn(0f, 1f)
        for (r in bounds) {
            val left = (r.left - location[0]).toFloat().coerceIn(0f, width.toFloat())
            val right = (r.right - location[0]).toFloat().coerceIn(0f, width.toFloat())
            val top = (r.top - location[1]).toFloat()
            if (right <= left || top !in 0f..height.toFloat()) continue
            val cap = snowCap
            cap.rewind()
            cap.moveTo(left, top)
            val step = 6f * density
            var x = left
            while (x < right) {
                val irregular = 1.2f + .55f * kotlin.math.sin(x / (15f * density)) + .25f * kotlin.math.sin(x / (5f * density))
                cap.lineTo(x, top - irregular * 4f * density * accumulation)
                x += step
            }
            cap.lineTo(right, top - 4f * density * accumulation)
            cap.lineTo(right, top + density)
            cap.close()
            paint.color = Color.argb((225 * fade * accumulation).toInt().coerceIn(0, 255), 238, 248, 255)
            canvas.drawPath(cap, paint)
        }
        // Deposited flakes remain visible until the one-shot animation fades away.
        for (flake in settled) {
            paint.color = Color.argb((105 * fade).toInt(), 47, 72, 92)
            canvas.drawOval(flake.x - flake.radius * 1.8f, flake.y - flake.radius * 1.4f, flake.x + flake.radius * 1.8f, flake.y + density, paint)
            paint.color = Color.argb((225 * fade).toInt(), 240, 249, 255)
            canvas.drawOval(flake.x - flake.radius * 1.6f, flake.y - flake.radius * 1.4f, flake.x + flake.radius * 1.6f, flake.y, paint)
        }
        postInvalidateOnAnimation()
    }
}

/** Short, irregular flashes illuminate branching lightning and low storm clouds. */
private class StormOverlay(context: Context, private val finish: () -> Unit) : WeatherOverlay(context) {
    private data class Point(val x: Float, val y: Float)
    private data class Bolt(val main: android.graphics.Path, val branches: List<android.graphics.Path>)
    private val density = resources.displayMetrics.density
    private val random = Random(SystemClock.uptimeMillis())
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bolts = mutableListOf<Bolt>()
    private val cloudRenderer = CloudRenderer(context)
    private var started = 0L

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        bolts.clear()
        bolts.add(makeBolt(w * .49f, h * .17f, w * .38f, h * .79f))
        bolts.add(makeBolt(w * .68f, h * .16f, w * .75f, h * .70f))
    }
    // Midpoint displacement produces a jagged, continuous channel rather than crossing straight lines.
    private fun fractal(a: Point, b: Point, roughness: Float, depth: Int, output: MutableList<Point>) {
        if (depth == 0) { output.add(b); return }
        val mid = Point((a.x + b.x) * .5f + (random.nextFloat() - .5f) * roughness,
            (a.y + b.y) * .5f + (random.nextFloat() - .5f) * roughness * .12f)
        fractal(a, mid, roughness * .53f, depth - 1, output)
        fractal(mid, b, roughness * .53f, depth - 1, output)
    }
    private fun path(points: List<Point>): android.graphics.Path = android.graphics.Path().apply {
        moveTo(points.first().x, points.first().y)
        for (p in points.drop(1)) lineTo(p.x, p.y)
    }
    private fun makeBolt(x1: Float, y1: Float, x2: Float, y2: Float): Bolt {
        val points = mutableListOf(Point(x1, y1))
        fractal(points.first(), Point(x2, y2), width * .24f, 6, points)
        val branches = mutableListOf<android.graphics.Path>()
        for (index in listOf(9, 17, 26, 35, 43, 51)) {
            val start = points[index]
            val direction = if (index % 2 == 0) 1 else -1
            val end = Point(start.x + direction * width * (.08f + random.nextFloat() * .13f),
                min(height * .90f, start.y + height * (.08f + random.nextFloat() * .18f)))
            val branch = mutableListOf(start)
            fractal(start, end, width * .09f, 4, branch)
            branches.add(path(branch))
        }
        return Bolt(path(points), branches)
    }
    private fun flash(t: Float, at: Float, duration: Float): Float {
        val u = (t - at) / duration
        return if (u in 0f..1f) kotlin.math.sin(u * kotlin.math.PI.toFloat()) else 0f
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (stopped || width == 0 || height == 0) return
        val now = SystemClock.uptimeMillis()
        if (started == 0L) started = now
        val elapsed = now - started
        if (elapsed >= EffectTiming.DURATION_MS) { finishAfterFrame(finish); return }
        val t = elapsed / 1000f
        val fade = EffectTiming.fade(elapsed)
        // Uneven double strokes, each only a fraction of a second, like real lightning return strokes.
        val phase = t % 5.3f
        val first = max(flash(phase, .85f, .11f), max(flash(phase, 1.02f, .075f) * .75f, flash(phase, 1.17f, .16f) * .45f))
        val second = max(flash(phase, 2.65f, .09f) * .75f, max(flash(phase, 2.79f, .13f), flash(phase, 3.03f, .09f) * .5f))
        val illumination = max(first, second) * fade
        canvas.drawColor(Color.argb((55 * fade).toInt(), 9, 17, 33))
        canvas.drawColor(Color.argb((110 * illumination).toInt(), 202, 225, 255))

        cloudRenderer.draw(canvas, width.toFloat(), height.toFloat(), t, fade, illumination)
        if (bolts.size >= 2) {
            if (first > 0f) drawBolt(canvas, bolts[0], first * fade)
            if (second > 0f) drawBolt(canvas, bolts[1], second * fade)
        }
        postInvalidateOnAnimation()
    }
    private fun drawBolt(canvas: Canvas, bolt: Bolt, brightness: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeCap = Paint.Cap.ROUND
        // Multiple translucent strokes create a wide bloom and a crisp, bright channel.
        for ((widthDp, alpha) in listOf(18f to 14, 9f to 35, 4f to 95, 1.3f to 245)) {
            paint.strokeWidth = widthDp * density
            paint.color = Color.argb((alpha * brightness).toInt().coerceIn(0, 255), 195, 220, 255)
            canvas.drawPath(bolt.main, paint)
            paint.strokeWidth *= .55f
            for (branch in bolt.branches) canvas.drawPath(branch, paint)
        }
        paint.style = Paint.Style.FILL
    }
}

private class FogOverlay(context: Context, private val finish: () -> Unit) : WeatherOverlay(context) {
    private val fog = FogRenderer()
    private var started = 0L
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (stopped || width == 0 || height == 0) return
        val now = SystemClock.uptimeMillis()
        if (started == 0L) started = now
        val elapsed = now - started
        if (elapsed >= EffectTiming.DURATION_MS) { finishAfterFrame(finish); return }
        val fade = EffectTiming.fade(elapsed)
        fog.draw(canvas, width.toFloat(), height.toFloat(), elapsed / 1000f, fade)
        postInvalidateOnAnimation()
    }
}

private class SunOverlay(context: Context, private val finish: () -> Unit) : WeatherOverlay(context) {
    private val sun = SunRenderer()
    private var started = 0L
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (stopped || width == 0 || height == 0) return
        val now = SystemClock.uptimeMillis()
        if (started == 0L) started = now
        val elapsed = now - started
        if (elapsed >= EffectTiming.DURATION_MS) { finishAfterFrame(finish); return }
        val fade = EffectTiming.fade(elapsed)
        sun.draw(canvas, width.toFloat(), height.toFloat(), elapsed / 1000f, fade)
        postInvalidateOnAnimation()
    }
}
