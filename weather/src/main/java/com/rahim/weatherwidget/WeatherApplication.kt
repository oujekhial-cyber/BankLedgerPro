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
    fun clear(context: Context) { file(context).delete() }
}
