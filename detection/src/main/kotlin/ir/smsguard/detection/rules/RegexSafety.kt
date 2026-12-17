package ir.smsguard.detection.rules

/**
 * Protects the engine against malformed or catastrophic user supplied regular expressions.
 *
 * 1. Static validation rejects long patterns, back references, look-behind and nested quantifiers.
 * 2. At runtime custom patterns run over a [BudgetCharSequence] that aborts the match after a fixed
 *    number of character reads, so even an unforeseen pathological pattern cannot hang the device.
 */
object RegexSafety {
    const val MAX_PATTERN_LENGTH = 200
    const val MAX_CHAR_READS = 200_000L

    sealed interface Validation {
        data object Valid : Validation
        data class Invalid(val reason: InvalidReason) : Validation
    }

    enum class InvalidReason { EMPTY, TOO_LONG, SYNTAX_ERROR, BACK_REFERENCE, NESTED_QUANTIFIER, TOO_SLOW, MATCHES_EMPTY }

    private val nestedQuantifier = Regex("""\((?:[^()\\]|\\.)*[+*}](?:[^()\\]|\\.)*\)\s*[+*{]""")
    private val backReference = Regex("""\\[1-9]|\\k<""")
    private val lookBehind = Regex("""\(\?<[=!]""")

    fun validate(pattern: String): Validation {
        if (pattern.isBlank()) return Validation.Invalid(InvalidReason.EMPTY)
        if (pattern.length > MAX_PATTERN_LENGTH) return Validation.Invalid(InvalidReason.TOO_LONG)
        if (backReference.containsMatchIn(pattern) || lookBehind.containsMatchIn(pattern)) {
            return Validation.Invalid(InvalidReason.BACK_REFERENCE)
        }
        if (nestedQuantifier.containsMatchIn(pattern)) return Validation.Invalid(InvalidReason.NESTED_QUANTIFIER)
        val regex = try {
            Regex(pattern)
        } catch (e: IllegalArgumentException) {
            return Validation.Invalid(InvalidReason.SYNTAX_ERROR)
        }
        if (regex.matches("")) return Validation.Invalid(InvalidReason.MATCHES_EMPTY)
        // Stress test against adversarial inputs.
        val probes = listOf("a".repeat(2_000) + "!", "۱".repeat(1_000) + "x", "تخفیف ".repeat(300))
        for (probe in probes) {
            try {
                regex.containsMatchIn(guarded(probe))
            } catch (e: RegexBudgetExceededException) {
                return Validation.Invalid(InvalidReason.TOO_SLOW)
            }
        }
        return Validation.Valid
    }

    fun guarded(text: CharSequence): CharSequence = BudgetCharSequence(text, Budget(MAX_CHAR_READS))

    private class Budget(var remaining: Long)

    private class BudgetCharSequence(private val inner: CharSequence, private val budget: Budget) : CharSequence {
        override val length: Int get() = inner.length
        override fun get(index: Int): Char {
            if (--budget.remaining < 0) throw RegexBudgetExceededException()
            return inner[index]
        }
        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
            BudgetCharSequence(inner.subSequence(startIndex, endIndex), budget)
        override fun toString(): String = inner.toString()
    }
}

class RegexBudgetExceededException : RuntimeException("Regular expression exceeded its evaluation budget")
