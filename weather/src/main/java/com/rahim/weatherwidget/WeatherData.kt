package com.rahim.weatherwidget

import android.content.Context
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class Weather(val label: String, val icon: String, val temperature: Int) {
    SUNNY("آفتابی", "☀️", 26), CLOUDY("ابری", "☁️", 19), RAINY("بارانی", "🌧️", 14), SNOWY("برفی", "❄️", -2), FOGGY("مه‌آلود", "🌫️", 11)
}
object Settings {
    fun prefs(context: Context) = context.getSharedPreferences("weather_settings", Context.MODE_PRIVATE)
    fun weather(context: Context): Weather = runCatching { Weather.valueOf(prefs(context).getString("weather", "SUNNY")!!) }.getOrDefault(Weather.SUNNY)
    fun theme(context: Context) = prefs(context).getInt("theme", 0).coerceIn(0, 2)
    fun clock24(context: Context) = prefs(context).getBoolean("clock24", true)
    val backgrounds = intArrayOf(R.drawable.widget_dark, R.drawable.widget_blue, R.drawable.widget_purple)
}

object Dates {
    private val months = arrayOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
    fun jalali(date: LocalDate): String {
        // Gregorian-to-Jalali day-count conversion.
        val gy = date.year; val gm = date.monthValue; val gd = date.dayOfMonth
        val offsets = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 + gd + offsets[gm - 1]
        var jy = -1595 + 33 * (days / 12053); days %= 12053
        jy += 4 * (days / 1461); days %= 1461
        if (days > 365) { jy += (days - 1) / 365; days = (days - 1) % 365 }
        val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
        val jd = 1 + if (days < 186) days % 31 else (days - 186) % 30
        return "$jd ${months[jm - 1]} $jy".map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")
    }
    fun gregorian(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH))
}
