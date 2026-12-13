package com.rahim.weatherwidget

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate

class MainActivity : Activity() {
    private val ink = Color.rgb(237, 246, 255)
    private val muted = Color.rgb(164, 186, 205)
    private var serviceStatus: TextView? = null
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun shape(color: Int, radius: Int = 20) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); AppDiagnostics.event(this, "settings_opened"); render() }
    override fun onResume() { super.onResume(); updateServiceStatus() }
    override fun onPause() { AppDiagnostics.event(this, "settings_paused"); super.onPause() }
    private fun text(value: String, size: Float, color: Int = ink, bold: Boolean = false) = TextView(this).apply {
        this.text = value; textSize = size; setTextColor(color); gravity = Gravity.RIGHT
        if (bold) setTypeface(null, Typeface.BOLD)
    }
    private fun render() {
        val weather = Settings.weather(this)
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(12, 20, 34)); isFillViewport = true }
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(32), dp(22), dp(32)); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        scroll.addView(page); setContentView(scroll)
        page.addView(text("هوا و زمان", 29f, ink, true))
        page.addView(text("یک نگاه زیبا به لحظه‌های روز", 14f, muted).apply { setPadding(0, dp(5), 0, dp(24)) })
        val preview = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(22), dp(24), dp(22)); setBackgroundResource(Settings.backgrounds[Settings.theme(this@MainActivity)])
        }
        preview.addView(text("پیش‌نمایش  ·  داده نمایشی", 12f, Color.rgb(183, 214, 231)))
        preview.addView(text("${weather.icon}   ${weather.temperature}°", 36f, ink, true).apply { setPadding(0, dp(10), 0, 0) })
        preview.addView(text(weather.label, 16f))
        preview.addView(text(Dates.jalali(LocalDate.now()), 16f).apply { setPadding(0, dp(20), 0, 0) })
        preview.addView(text(Dates.gregorian(LocalDate.now()), 13f, muted))
        page.addView(preview)
        serviceStatus = text("", 13f, muted).apply { setPadding(0, dp(18), 0, dp(8)) }
        page.addView(serviceStatus)
        updateServiceStatus()
        page.addView(Button(this).apply {
            text = "تنظیمات دسترس‌پذیری"; isAllCaps = false
            setOnClickListener {
                try { startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                catch (_: android.content.ActivityNotFoundException) {
                    android.widget.Toast.makeText(this@MainActivity, "تنظیمات دسترس‌پذیری پیدا نشد.", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }, LinearLayout.LayoutParams(-1, dp(48)))
        page.addView(text("وضعیت آب‌وهوا", 18f, ink, true).apply { setPadding(0, dp(26), 0, dp(5)) })
        page.addView(text("برای آزمایش انیمیشن، یک حالت انتخاب کنید", 13f, muted).apply { setPadding(0, 0, 0, dp(10)) })
        Weather.entries.chunked(3).forEach { items ->
            val weatherRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            items.forEach { item ->
                weatherRow.addView(choice("${item.icon}\n${item.label}", item == weather) {
                    Settings.prefs(this).edit().putString("weather", item.name).apply()
                    AppDiagnostics.event(this, "weather_selected_${item.name}")
                    changed()
                }, LinearLayout.LayoutParams(0, dp(70), 1f).apply { marginEnd = dp(5) })
            }
            // Keep the same button width on the final, shorter row.
            repeat(3 - items.size) { weatherRow.addView(View(this), LinearLayout.LayoutParams(0, dp(70), 1f)) }
            page.addView(weatherRow, LinearLayout.LayoutParams(-1, dp(70)).apply { bottomMargin = dp(6) })
        }
        page.addView(text("رنگ ویجت", 18f, ink, true).apply { setPadding(0, dp(24), 0, dp(10)) })
        val themes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("تیره", "آبی", "بنفش").forEachIndexed { index, label ->
            themes.addView(choice(label, Settings.theme(this) == index) {
                Settings.prefs(this).edit().putInt("theme", index).apply(); changed()
            }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(6) })
        }
        page.addView(themes)
        page.addView(text("فرمت ساعت", 18f, ink, true).apply { setPadding(0, dp(24), 0, dp(10)) })
        val clocks = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(true to "۲۴ ساعته", false to "۱۲ ساعته").forEach { (is24, label) ->
            clocks.addView(choice(label, Settings.clock24(this) == is24) {
                Settings.prefs(this).edit().putBoolean("clock24", is24).apply(); changed()
            }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(6) })
        }
        page.addView(clocks)
        page.addView(Button(this).apply {
            text = "تماشای انیمیشن"; isAllCaps = false; setTextColor(Color.rgb(11, 35, 51)); background = shape(Color.rgb(150, 219, 244), 16)
            setOnClickListener { startActivity(android.content.Intent(this@MainActivity, WeatherAnimationActivity::class.java).putExtra("weather", weather.name)) }
        }, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(26) })
        page.addView(Button(this).apply {
            text = "گزارش عیب‌یابی و ذخیره فایل"; isAllCaps = false
            setOnClickListener { showDiagnostic() }
        }, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(14) })
        val appVersion = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?"
        page.addView(text("نسخه برنامه: $appVersion", 12f, muted).apply { setPadding(0, dp(14), 0, 0) })
        page.addView(text("برای افزودن ویجت، روی فضای خالی صفحه اصلی نگه دارید و از بخش ویجت‌ها «هوا و زمان» را انتخاب کنید. اندازه را با نگه‌داشتن و کشیدن لبه‌ها تغییر دهید. تنظیمات برای همه ویجت‌ها مشترک است.", 13f, muted).apply { setPadding(0, dp(22), 0, 0); setLineSpacing(dp(4).toFloat(), 1f) })
    }
    private fun updateServiceStatus() {
        serviceStatus?.text = when {
            RainAccessibilityService.instance != null -> "سرویس افکت: متصل"
            AppDiagnostics.serviceEnabled(this) -> "سرویس افکت: فعال اما قطع‌شده؛ در تنظیمات یک‌بار خاموش و روشن کنید"
            else -> "سرویس افکت: غیرفعال؛ از تنظیمات دسترس‌پذیری آن را فعال کنید"
        }
    }
    private fun choice(label: String, selected: Boolean, onClick: () -> Unit) = TextView(this).apply {
        text = label; textSize = 13f; gravity = Gravity.CENTER; setTextColor(if (selected) Color.rgb(12, 36, 51) else ink)
        background = shape(if (selected) Color.rgb(150, 219, 244) else Color.rgb(35, 50, 69), 14)
        isClickable = true; isFocusable = true; setOnClickListener { onClick() }
    }
    private fun showDiagnostic() {
        val report = AppDiagnostics.report(this)
        val body = TextView(this).apply {
            text = "گزارش فقط روی گوشی است و خودکار ارسال نمی‌شود. شامل مدل گوشی، نسخه اندروید، وضعیت سرویس، مراحل اجرای افکت و توضیح فنی اندروید درباره توقف برنامه است. توضیح اندروید ممکن است اطلاعات بیشتری داشته باشد؛ پیش از ارسال آن را بررسی کنید.\n\n" + report
            setTextIsSelectable(true); setPadding(dp(20), dp(12), dp(20), dp(12))
        }
        android.app.AlertDialog.Builder(this).setTitle("گزارش عیب‌یابی")
            .setView(ScrollView(this).apply { addView(body) })
            .setPositiveButton("ذخیره فایل") { _, _ ->
                val intent = android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(android.content.Intent.CATEGORY_OPENABLE)
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TITLE, "weather-diagnostics.txt")
                }
                try { startActivityForResult(intent, 832) }
                catch (_: android.content.ActivityNotFoundException) {
                    android.widget.Toast.makeText(this, "برنامه ذخیره فایل پیدا نشد؛ از گزینه کپی استفاده کنید.", android.widget.Toast.LENGTH_LONG).show()
                }
            }
            .setNeutralButton("کپی گزارش") { _, _ ->
                val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("گزارش عیب‌یابی", report))
            }
            .setNegativeButton("بستن", null).show()
    }
    @Deprecated("Uses the system document picker for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 832 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val success = runCatching {
            val stream = contentResolver.openOutputStream(uri) ?: error("Cannot open document")
            stream.bufferedWriter(Charsets.UTF_8).use { it.write(AppDiagnostics.report(this)) }
        }.isSuccess
        android.widget.Toast.makeText(this, if (success) "گزارش ذخیره شد" else "ذخیره گزارش ناموفق بود؛ از گزینه کپی استفاده کنید.", android.widget.Toast.LENGTH_LONG).show()
    }
    private fun changed() { WeatherWidget.refreshAll(this); render() }
}
