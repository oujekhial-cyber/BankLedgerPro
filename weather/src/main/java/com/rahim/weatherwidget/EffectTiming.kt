package com.rahim.weatherwidget

internal object EffectTiming {
    const val DURATION_MS = 12_000L
    const val DURATION_SECONDS = DURATION_MS / 1000f
    // Smoothstep prevents harsh changes in opacity at the beginning and end.
    fun fade(elapsed: Long): Float {
        val entrance = (elapsed / 900f).coerceIn(0f, 1f)
        val exit = ((DURATION_MS - elapsed) / 1400f).coerceIn(0f, 1f)
        val value = minOf(entrance, exit)
        return value * value * (3f - 2f * value)
    }
}
