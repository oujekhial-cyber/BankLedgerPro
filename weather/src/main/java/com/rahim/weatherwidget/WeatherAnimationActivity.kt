package com.rahim.weatherwidget

import android.app.Activity
import android.os.Bundle
import android.view.View

class WeatherAnimationActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val weather = runCatching { Weather.valueOf(intent.getStringExtra("weather") ?: "") }.getOrDefault(Settings.weather(this))
        if (intent.getBooleanExtra("from_widget", false)) {
            if (RainAccessibilityService.instance != null) {
                val widgetBounds = intent.sourceBounds?.let { android.graphics.Rect(it) }
                finish()
                android.os.Handler(mainLooper).postDelayed({ RainAccessibilityService.instance?.playWhenHome(widgetBounds, weather) }, 350)
            } else {
                android.app.AlertDialog.Builder(this)
                    .setTitle("فعال‌سازی افکت روی صفحه اصلی")
                    .setMessage("برای نمایش افکت روی صفحه اصلی و تشخیص محدوده ویجت، سرویس دسترس‌پذیری «افکت هوا روی صفحه اصلی» را فعال کنید. برنامه فقط هنگام پخش افکت، محدوده ویجت را می‌خواند و متن یا محتوای آنها را ذخیره یا ارسال نمی‌کند. بعد از فعال‌سازی به صفحه اصلی برگردید و دوباره ویجت را لمس کنید.")
                    .setPositiveButton("تنظیمات دسترس‌پذیری") { _, _ ->
                        startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)); finish()
                    }
                    .setNegativeButton("انصراف") { _, _ -> finish() }
                    .setOnCancelListener { finish() }.show()
            }
            return
        }
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        // Use the same renderer as the launcher, avoiding misleading in-app previews.
        val preview = createWeatherOverlay(this, weather, emptyList()) { finish() }
        preview.setOnClickListener { finish() }
        setContentView(preview)
    }
}
