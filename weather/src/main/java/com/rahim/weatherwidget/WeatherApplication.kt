package com.rahim.weatherwidget

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Process
import kotlin.system.exitProcess

/** Local-only, opt-in-to-copy crash details; never reads UI content or exception messages. */
class WeatherApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try { AppDiagnostics.record(this, error) } catch (_: Throwable) { }
            if (previous != null) previous.uncaughtException(thread, error)
            else { Process.killProcess(Process.myPid()); exitProcess(10) }
        }
    }
}

internal object AppDiagnostics {
    private fun file(context: Context) = java.io.File(context.noBackupFilesDir, "last-crash.txt")
    private fun eventsFile(context: Context) = java.io.File(context.noBackupFilesDir, "diagnostic-events.txt")
    // Only fixed event codes written by this app; never log UI text or launcher contents.
    @Synchronized fun event(context: Context, code: String) {
        runCatching {
            val file = eventsFile(context)
            val previous = if (file.isFile) file.readLines().takeLast(39) else emptyList()
            file.writeText((previous + "${System.currentTimeMillis()} $code").joinToString("\n", postfix = "\n"))
        }
    }
    fun serviceEnabled(context: Context): Boolean = runCatching {
        val component = android.content.ComponentName(context, RainAccessibilityService::class.java)
        android.provider.Settings.Secure.getString(context.contentResolver,
            android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)?.split(":")?.any {
                android.content.ComponentName.unflattenFromString(it) == component
            } == true
    }.getOrDefault(false)
    fun report(context: Context): String {
        val component = android.content.ComponentName(context, RainAccessibilityService::class.java).flattenToString()
        val enabled = serviceEnabled(context)
        val exits = if (Build.VERSION.SDK_INT >= 30) runCatching {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            manager.getHistoricalProcessExitReasons(context.packageName, 0, 5).joinToString("\n") {
                val description = (it.description ?: "unavailable").replace('\n', ' ').replace('\r', ' ').take(500)
                "time=${it.timestamp} reason=${it.reason} status=${it.status} importance=${it.importance} pssKB=${it.pss} rssKB=${it.rss}\n  systemDescription=$description"
            }.ifEmpty { "None available" }
        }.getOrDefault("Unavailable") else "Requires Android 11+"
        val packageInfo = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        val version = packageInfo?.versionName
        @Suppress("DEPRECATION")
        val versionCode = packageInfo?.let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong() }
        val events = runCatching { eventsFile(context).takeIf { it.isFile }?.readText() }.getOrNull() ?: "No recorded events"
        val crash = read(context) ?: "No Java/Kotlin crash recorded"
        return """Weather Widget diagnostics
Device: ${Build.MANUFACTURER} ${Build.MODEL}
Android SDK: ${Build.VERSION.SDK_INT}
App version: $version
App version code: $versionCode
Weather: ${Settings.weather(context).name}
Service component: $component
Service enabled in settings: $enabled
Service connected in app process: ${RainAccessibilityService.instance != null}

Recent app events (time in milliseconds since epoch):
$events
Last uncaught Java/Kotlin exception:
$crash
Recent process exits (reason codes and system-provided descriptions):
$exits
""".take(24000)
    }
    fun record(context: Context, error: Throwable) {
        val report = buildString {
            appendLine("SDK: ${Build.VERSION.SDK_INT}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("App version: ${context.packageManager.getPackageInfo(context.packageName, 0).versionName}")
            appendLine("Weather: ${Settings.weather(context).name}")
            var cause: Throwable? = error
            var level = 0
            while (cause != null && level < 4) {
                appendLine("Exception: ${cause.javaClass.name}")
                cause.stackTrace.take(35).forEach { frame ->
                    appendLine("  ${frame.className}.${frame.methodName}(${frame.fileName ?: "?"}:${frame.lineNumber})")
                }
                cause = cause.cause
                level++
            }
        }
        file(context).writeText(report)
    }
    fun read(context: Context): String? = runCatching {
        file(context).takeIf { it.isFile }?.readText()?.take(12000)
    }.getOrNull()
    fun clear(context: Context) { file(context).delete(); eventsFile(context).delete() }
}
