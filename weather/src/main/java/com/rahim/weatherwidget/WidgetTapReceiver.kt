package com.rahim.weatherwidget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.widget.Toast

/** User-initiated widget tap: do not open an Activity over the launcher. */
class WidgetTapReceiver : BroadcastReceiver() {
    companion object { const val ACTION_PLAY = "com.rahim.weatherwidget.PLAY_EFFECT" }
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_PLAY) return
        val weather = Settings.weather(context)
        AppDiagnostics.event(context, "widget_broadcast_${weather.name}")
        val service = RainAccessibilityService.instance
        if (service == null) {
            AppDiagnostics.event(context, "widget_service_not_connected")
            val message = if (AppDiagnostics.serviceEnabled(context))
                "سرویس قطع شده؛ برنامه را باز کنید و دسترسی را خاموش و روشن کنید."
            else "برای فعال‌سازی افکت، برنامه هوا و زمان را باز کنید."
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            return
        }
        // The home screen can provide its clicked view bounds in the fill-in intent.
        // If unavailable, the service falls back to accessibility bounds.
        val bounds = intent.sourceBounds?.let { Rect(it) }
        service.playWhenHome(bounds, weather)
    }
}
