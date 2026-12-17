package ir.smsguard.detection.rules

import ir.smsguard.detection.normalization.PersianNormalizer

/**
 * Builds regular expressions over the matching representation from human readable Persian phrases.
 * Spaces in a phrase become optional so that concatenated forms ("اعتبارخرید") and spaced forms
 * ("اعتبار خرید") are both recognised.
 */
object PatternBuilder {
    const val START = "(?<![\\p{L}\\p{N}])"
    const val END = "(?![\\p{L}\\p{N}])"
    private val normalizer = PersianNormalizer()

    fun phraseRegex(phrase: String, boundaryStart: Boolean = false, boundaryEnd: Boolean = false): String {
        val normalized = normalizer.normalizeForMatching(phrase)
        val body = normalized.split(' ').filter { it.isNotEmpty() }.joinToString("\\s?") { Regex.escape(it).removeQuoting() }
        return (if (boundaryStart) START else "") + body + (if (boundaryEnd) END else "")
    }

    fun phrases(vararg phrases: String, boundaryStart: Boolean = false, boundaryEnd: Boolean = false): List<Regex> =
        phrases.map { Regex(phraseRegex(it, boundaryStart, boundaryEnd)) }

    fun regex(vararg patterns: String): List<Regex> = patterns.map { Regex(it) }

    /** Regex.escape wraps the text in \Q..\E which is fine but unreadable; plain letters need no escaping. */
    private fun String.removeQuoting(): String {
        if (!startsWith("\\Q") || !endsWith("\\E")) return this
        val inner = substring(2, length - 2)
        return if (inner.all { it.isLetterOrDigit() }) inner else this
    }
}
