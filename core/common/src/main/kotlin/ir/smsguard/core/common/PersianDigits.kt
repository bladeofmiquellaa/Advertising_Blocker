package ir.smsguard.core.common

/**
 * Helpers for presenting numbers with Persian digits in the UI.
 *
 * Original SMS content is never passed through these helpers: they are for
 * application generated text only (counters, scores, dates).
 */
object PersianDigits {
    private const val PERSIAN_ZERO = '\u06F0'
    private const val ARABIC_ZERO = '\u0660'
    const val THOUSANDS_SEPARATOR = '\u066C'
    const val PERCENT_SIGN = '\u066A'

    /** Replaces ASCII and Arabic-Indic digits with Persian digits. */
    fun toPersian(text: String): String {
        val sb = StringBuilder(text.length)
        for (c in text) {
            sb.append(
                when (c) {
                    in '0'..'9' -> PERSIAN_ZERO + (c - '0')
                    in ARABIC_ZERO..(ARABIC_ZERO + 9) -> PERSIAN_ZERO + (c - ARABIC_ZERO)
                    else -> c
                },
            )
        }
        return sb.toString()
    }

    /** Replaces Persian and Arabic-Indic digits with ASCII digits. */
    fun toAscii(text: String): String {
        val sb = StringBuilder(text.length)
        for (c in text) {
            sb.append(
                when (c) {
                    in PERSIAN_ZERO..(PERSIAN_ZERO + 9) -> '0' + (c - PERSIAN_ZERO)
                    in ARABIC_ZERO..(ARABIC_ZERO + 9) -> '0' + (c - ARABIC_ZERO)
                    else -> c
                },
            )
        }
        return sb.toString()
    }

    /** Formats a number with Persian digits and the Persian thousands separator, e.g. ۱۲٬۳۴۵. */
    fun format(value: Long): String {
        val negative = value < 0
        val digits = kotlin.math.abs(value).toString()
        val sb = StringBuilder()
        digits.forEachIndexed { index, c ->
            if (index > 0 && (digits.length - index) % 3 == 0) sb.append(THOUSANDS_SEPARATOR)
            sb.append(c)
        }
        return (if (negative) "-" else "") + toPersian(sb.toString())
    }

    fun format(value: Int): String = format(value.toLong())

    /** Formats a percentage (0-100) with one optional decimal digit using Persian digits. */
    fun formatPercent(value: Double): String {
        val rounded = Math.round(value * 10) / 10.0
        val text = if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString().replace('.', '\u066B')
        return toPersian(text) + PERCENT_SIGN
    }
}
