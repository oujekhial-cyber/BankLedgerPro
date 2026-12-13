package com.rahim.weatherwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate

class WeatherWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        update(context, manager, id)
    }
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action in setOf(Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED)) refreshAll(context)
    }
    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, WeatherWidget::class.java)).forEach { update(context, manager, it) }
        }
        private fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val weather = Settings.weather(context)
            val options = manager.getAppWidgetOptions(id)
            val compact = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110) < 100 || options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180) < 150
            val views = RemoteViews(context.packageName, R.layout.weather_widget)
            views.setInt(R.id.widget_root, "setBackgroundResource", Settings.backgrounds[Settings.theme(context)])
            views.setTextViewText(R.id.weather_icon, weather.icon)
            views.setTextViewText(R.id.weather_label, weather.label)
            views.setTextViewText(R.id.temperature, "${weather.temperature}°")
            views.setTextViewText(R.id.date_jalali, Dates.jalali(LocalDate.now()))
            views.setTextViewText(R.id.date_gregorian, Dates.gregorian(LocalDate.now()))
            views.setTextViewTextSize(R.id.clock, android.util.TypedValue.COMPLEX_UNIT_SP, if (compact) 26f else 38f)
            views.setViewVisibility(R.id.hint, if (compact) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.weather_label, if (compact) View.GONE else View.VISIBLE)
            // Set both formats so the user's preference is independent of the system clock setting.
            val format = if (Settings.clock24(context)) "HH:mm" else "h:mm a"
            views.setCharSequence(R.id.clock, "setFormat12Hour", format)
            views.setCharSequence(R.id.clock, "setFormat24Hour", format)
            // Send the widget tap directly to our private receiver. Opening a transient
            // Activity can make the launcher's active window disappear on some devices.
            val intent = Intent(context, WidgetTapReceiver::class.java).setAction(WidgetTapReceiver.ACTION_PLAY)
            // RemoteViews adds the tapped view's screen bounds as fill-in data. An immutable
            // PendingIntent discards that data, preventing reliable widget-edge collisions.
            val mutability = if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val pending = PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutability)
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(id, views)
        }
    }
}
