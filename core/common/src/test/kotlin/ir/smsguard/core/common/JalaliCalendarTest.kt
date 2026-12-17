package ir.smsguard.core.common

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class JalaliCalendarTest {
    @Test
    fun `known conversions`() {
        assertEquals(JalaliDate(1403, 1, 1), JalaliCalendar.fromGregorian(LocalDate.of(2024, 3, 20)))
        assertEquals(JalaliDate(1402, 12, 29), JalaliCalendar.fromGregorian(LocalDate.of(2024, 3, 19)))
        assertEquals(JalaliDate(1404, 10, 1), JalaliCalendar.fromGregorian(LocalDate.of(2025, 12, 22)))
        assertEquals(JalaliDate(1405, 9, 26), JalaliCalendar.fromGregorian(LocalDate.of(2026, 12, 17)))
        assertEquals(JalaliDate(1399, 12, 30), JalaliCalendar.fromGregorian(LocalDate.of(2021, 3, 20)))
    }

    @Test
    fun `round trip over several years`() {
        var date = LocalDate.of(2015, 1, 1)
        val end = LocalDate.of(2035, 1, 1)
        while (date < end) {
            assertEquals(date, JalaliCalendar.toGregorian(JalaliCalendar.fromGregorian(date)))
            date = date.plusDays(1)
        }
    }

    @Test
    fun `leap years`() {
        assertEquals(true, JalaliCalendar.isLeapYear(1399))
        assertEquals(false, JalaliCalendar.isLeapYear(1400))
        assertEquals(true, JalaliCalendar.isLeapYear(1403))
        assertEquals(30, JalaliCalendar.monthLength(1403, 12))
        assertEquals(29, JalaliCalendar.monthLength(1404, 12))
    }
}
