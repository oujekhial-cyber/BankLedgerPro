package com.rahim.weatherwidget

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DatesTest {
    @Test fun nowruzAndYearBoundaries() {
        assertEquals("۱ فروردین ۱۴۰۳", Dates.jalali(LocalDate.of(2024, 3, 20)))
        assertEquals("۳۰ اسفند ۱۴۰۳", Dates.jalali(LocalDate.of(2025, 3, 20)))
        assertEquals("۱ فروردین ۱۴۰۴", Dates.jalali(LocalDate.of(2025, 3, 21)))
        assertEquals("۲۱ آذر ۱۴۰۵", Dates.jalali(LocalDate.of(2026, 12, 12)))
    }
    @Test fun gregorianUsesStableEnglishFormat() {
        assertEquals("12 December 2026", Dates.gregorian(LocalDate.of(2026, 12, 12)))
    }
}
