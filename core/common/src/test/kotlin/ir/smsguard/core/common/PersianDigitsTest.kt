package ir.smsguard.core.common

import kotlin.test.Test
import kotlin.test.assertEquals

class PersianDigitsTest {
    @Test
    fun `converts digits both ways`() {
        assertEquals("۱۲۳", PersianDigits.toPersian("123"))
        assertEquals("۱۲۳", PersianDigits.toPersian("١٢٣"))
        assertEquals("123", PersianDigits.toAscii("۱۲۳"))
        assertEquals("123", PersianDigits.toAscii("١٢٣"))
    }

    @Test
    fun `formats with thousands separator`() {
        assertEquals("۱٬۲۳۴٬۵۶۷", PersianDigits.format(1234567))
        assertEquals("۰", PersianDigits.format(0))
        assertEquals("۹۹۹", PersianDigits.format(999))
    }

    @Test
    fun `formats percent`() {
        assertEquals("۵۰٪", PersianDigits.formatPercent(50.0))
        assertEquals("۱۲٫۵٪", PersianDigits.formatPercent(12.5))
    }
}
