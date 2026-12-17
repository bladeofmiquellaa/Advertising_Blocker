package ir.smsguard.core.common

import java.time.LocalDate
import java.time.ZoneId

/** Abstraction over the system clock so that time dependent logic stays testable. */
interface TimeProvider {
    fun nowMillis(): Long
    fun zone(): ZoneId

    fun today(): LocalDate = java.time.Instant.ofEpochMilli(nowMillis()).atZone(zone()).toLocalDate()
    fun epochDay(millis: Long): Long = java.time.Instant.ofEpochMilli(millis).atZone(zone()).toLocalDate().toEpochDay()
}

class SystemTimeProvider : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}
