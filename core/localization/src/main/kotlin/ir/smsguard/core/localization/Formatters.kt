package ir.smsguard.core.localization

import android.content.Context
import android.content.res.Resources
import ir.smsguard.core.common.JalaliCalendar
import ir.smsguard.core.common.PersianDigits
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Persian presentation of numbers and dates (Jalali calendar, Persian digits). */
object Formatters {
    fun number(value: Int): String = PersianDigits.format(value)
    fun number(value: Long): String = PersianDigits.format(value)
    fun percent(value: Double): String = PersianDigits.formatPercent(value)

    /** e.g. ۲۶ آذر ۱۴۰۵ */
    fun date(resources: Resources, date: LocalDate): String {
        val j = JalaliCalendar.fromGregorian(date)
        val month = resources.getStringArray(R.array.jalali_months)[j.month - 1]
        return PersianDigits.toPersian("${j.day}") + " " + month + " " + PersianDigits.toPersian("${j.year}")
    }

    fun date(resources: Resources, millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        date(resources, Instant.ofEpochMilli(millis).atZone(zone).toLocalDate())

    /** e.g. ۲۶ آذر ۱۴۰۵، ۱۴:۰۵ */
    fun dateTime(resources: Resources, millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val t = Instant.ofEpochMilli(millis).atZone(zone)
        val time = "%02d:%02d".format(java.util.Locale.ROOT, t.hour, t.minute)
        return date(resources, t.toLocalDate()) + "، " + PersianDigits.toPersian(time)
    }

    /** Short label for charts, e.g. ۲۶/۹ */
    fun shortDate(date: LocalDate): String {
        val j = JalaliCalendar.fromGregorian(date)
        return PersianDigits.toPersian("${j.day}/${j.month}")
    }

    fun dateTime(context: Context, millis: Long) = dateTime(context.resources, millis)
}
