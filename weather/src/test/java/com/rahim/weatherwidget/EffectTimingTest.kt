package com.rahim.weatherwidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectTimingTest {
    @Test fun fadeIsBoundedAndEndsCleanly() {
        assertEquals(0f, EffectTiming.fade(0), 0.0001f)
        assertEquals(0f, EffectTiming.fade(EffectTiming.DURATION_MS), 0.0001f)
        assertEquals(1f, EffectTiming.fade(6000), 0.0001f)
        assertTrue(EffectTiming.fade(450) in 0f..1f)
        assertTrue(EffectTiming.fade(11600) in 0f..1f)
        assertEquals(0f, EffectTiming.fade(EffectTiming.DURATION_MS + 100), 0.0001f)
    }
}
