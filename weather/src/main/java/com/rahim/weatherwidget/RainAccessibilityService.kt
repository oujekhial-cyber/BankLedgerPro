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
    private var overlay: RainOverlay? = null
    private val windowManager by lazy { getSystemService(Context.WINDOW_SERVICE) as WindowManager }
    private fun homePackage(): String? = packageManager.resolveActivity(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
    )?.activityInfo?.packageName

    override fun onServiceConnected() { super.onServiceConnected(); instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (overlay == null || event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg != homePackage() && pkg != packageName) removeOverlay()
    }
    override fun onInterrupt() { removeOverlay() }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); removeOverlay(); if (instance === this) instance = null; super.onDestroy() }

    fun playWhenHome(attempt: Int = 0) {
        val home = homePackage()
        val root = rootInActiveWindow
        if (root == null || home == null || root.packageName?.toString() != home) {
            root?.recycle()
            if (attempt < 6) handler.postDelayed({ playWhenHome(attempt + 1) }, 150)
            return
        }
        val metrics = resources.displayMetrics
        val targets = mutableListOf<Rect>()
        collectBounds(root, targets, metrics.widthPixels, metrics.heightPixels, 0)
        root.recycle()
        removeOverlay()
        val scene = RainOverlay(this, targets) { removeOverlay() }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        try { windowManager.addView(scene, params); overlay = scene } catch (_: RuntimeException) { overlay = null }
    }
    private fun collectBounds(node: AccessibilityNodeInfo, out: MutableList<Rect>, width: Int, height: Int, depth: Int) {
        if (depth > 30 || out.size >= 150) return
        val rect = Rect(); node.getBoundsInScreen(rect)
        if (node.isVisibleToUser && (node.isClickable || node.isLongClickable) &&
            rect.width() > 20 && rect.height() > 20 && rect.width() < width * .9f && rect.height() < height * .7f &&
            rect.bottom > 0 && rect.top < height && out.none { it == rect }) out.add(rect)
        for (i in 0 until min(node.childCount, 100)) {
            val child = node.getChild(i) ?: continue
            collectBounds(child, out, width, height, depth + 1)
            child.recycle()
        }
    }
    private fun removeOverlay() {
        val old = overlay ?: return
        overlay = null
        old.stop()
        try { windowManager.removeView(old) } catch (_: IllegalArgumentException) { }
    }
}

private class RainOverlay(context: Context, private val bounds: List<Rect>, private val finish: () -> Unit) : View(context) {
    private data class Drop(var x: Float, var y: Float, var speed: Float, var length: Float, var alpha: Int)
    private data class Splash(val x: Float, val y: Float, val started: Long, val size: Float)
    private val random = Random(SystemClock.uptimeMillis())
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val drops = mutableListOf<Drop>()
    private val splashes = mutableListOf<Splash>()
    private val location = IntArray(2)
    private var started = 0L
    private var previous = 0L
    private var stopped = false
    private var fallback: List<Rect> = emptyList()
    private val density = resources.displayMetrics.density
    fun stop() { stopped = true }
    private fun reset(d: Drop, initial: Boolean = false) {
        d.x = random.nextFloat() * width
        d.y = if (initial) random.nextFloat() * height else -random.nextFloat() * height * .25f - 20f
        d.speed = (400f + random.nextFloat() * 650f) * density
        d.length = (8f + random.nextFloat() * 14f) * density
        d.alpha = 70 + random.nextInt(100)
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (stopped || width == 0 || height == 0) return
        val now = SystemClock.uptimeMillis()
        if (started == 0L) { started = now; previous = now; repeat(75) { drops.add(Drop(0f, 0f, 0f, 0f, 0).also { reset(it, true) }) } }
        val elapsed = now - started
        if (elapsed >= 4500) { finish(); return }
        val dt = min((now - previous) / 1000f, .05f); previous = now
        val fade = min(1f, min(elapsed / 400f, (4500 - elapsed) / 600f)).coerceAtLeast(0f)
        getLocationOnScreen(location)
        if (bounds.isEmpty() && fallback.isEmpty()) fallback = fallbackBounds()
        val targets = if (bounds.isEmpty()) fallback else bounds
        paint.strokeCap = Paint.Cap.ROUND
        for (drop in drops) {
            val oldY = drop.y
            val nextY = oldY + drop.speed * dt
            // Only the first surface crossed in this frame receives the impact.
            var hitY = Float.POSITIVE_INFINITY
            for (r in targets) {
                val left = r.left - location[0]; val right = r.right - location[0]
                val top = (r.top - location[1]).toFloat()
                if (drop.x >= left && drop.x <= right && oldY <= top && nextY >= top && top < hitY) hitY = top
            }
            if (hitY.isFinite()) {
                if (splashes.size < 100) splashes.add(Splash(drop.x, hitY, now, (2f + random.nextFloat() * 3f) * density))
                reset(drop)
            } else if (nextY > height + drop.length) reset(drop) else drop.y = nextY
            paint.color = Color.argb((drop.alpha * fade).toInt(), 220, 241, 255)
            paint.strokeWidth = max(1f, density * .65f)
            canvas.drawLine(drop.x, drop.y - drop.length, drop.x - drop.length * .08f, drop.y, paint)
        }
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
    private fun fallbackBounds(): List<Rect> {
        // Launcher did not expose its children: approximate a conventional 4-column grid.
        val cellW = width / 4; val cellH = height / 6
        return (1..5).flatMap { row -> (0..3).map { col -> Rect(col * cellW + cellW / 5, row * cellH, (col + 1) * cellW - cellW / 5, row * cellH + 1) } }
    }
}
