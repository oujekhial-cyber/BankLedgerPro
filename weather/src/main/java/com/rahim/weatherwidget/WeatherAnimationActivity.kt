package com.rahim.weatherwidget

import android.app.Activity
import android.os.Bundle
import android.view.View

class WeatherAnimationActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val weather = runCatching { Weather.valueOf(intent.getStringExtra("weather") ?: "") }.getOrDefault(Settings.weather(this))
        if (intent.getBooleanExtra("from_widget", false)) {
            AppDiagnostics.event(this, "widget_tapped_${weather.name}")
            if (RainAccessibilityService.instance != null) {
                val widgetBounds = intent.sourceBounds?.let { android.graphics.Rect(it) }
                finish()
                android.os.Handler(mainLooper).postDelayed({
                    val service = RainAccessibilityService.instance
                    if (service == null) AppDiagnostics.event(applicationContext, "service_disconnected_before_play")
                    else service.playWhenHome(widgetBounds, weather)
                }, 350)
            } else {
                AppDiagnostics.event(this, "service_not_connected")
                val enabled = AppDiagnostics.serviceEnabled(this)
                val title = if (enabled) "اتصال سرویس قطع شده" else "فعال‌سازی افکت روی صفحه اصلی"
                val message = if (enabled)
                    "دسترسی فعال است، اما اندروید سرویس را متصل نکرده است. در تنظیمات دسترس‌پذیری سرویس «افکت هوا روی صفحه اصلی» را خاموش و دوباره روشن کنید. در گوشی‌های شیائومی محدودیت باتری برنامه را نیز بررسی کنید. اگر مشکل تکرار شد گزارش عیب‌یابی را ارسال کنید."
                else "برای نمایش افکت روی صفحه اصلی، سرویس دسترس‌پذیری «افکت هوا روی صفحه اصلی» را فعال کنید. برنامه اطلاعات صفحه را ذخیره یا ارسال نمی‌کند. سپس به صفحه اصلی برگردید و دوباره ویجت را لمس کنید."
                android.app.AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMessage(message)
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
