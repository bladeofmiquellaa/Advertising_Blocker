package ir.smsguard.detection.rules

import ir.smsguard.detection.normalization.NormalizedMessage

/** Which representation of the message a match refers to. Overlap suppression only compares equal targets. */
enum class MatchTarget { MATCHING, COMPACT, URLS, WHOLE_MESSAGE }

data class MatchSpan(val target: MatchTarget, val start: Int, val end: Int, val text: String) {
    fun contains(other: MatchSpan): Boolean =
        target == other.target && target != MatchTarget.WHOLE_MESSAGE && start <= other.start && end >= other.end

    fun overlaps(other: MatchSpan): Boolean =
        target == other.target && target != MatchTarget.WHOLE_MESSAGE && start < other.end && other.start < end
}

/** Finds evidence for one rule inside a normalized message. Implementations must be thread safe. */
fun interface RuleMatcher {
    fun find(message: NormalizedMessage): List<MatchSpan>
}

/** Matches precompiled regular expressions against the matching (or compact) representation. */
class RegexMatcher(
    private val patterns: List<Regex>,
    private val target: MatchTarget = MatchTarget.MATCHING,
    /** When > 0, only matches that start inside the last [tailChars] characters are accepted. */
    private val tailChars: Int = 0,
    private val guard: Boolean = false,
) : RuleMatcher {
    override fun find(message: NormalizedMessage): List<MatchSpan> {
        val text = if (target == MatchTarget.COMPACT) message.compact else message.matching
        if (text.isEmpty()) return emptyList()
        val minStart = if (tailChars > 0) maxOf(0, text.length - tailChars) else 0
        val input: CharSequence = if (guard) RegexSafety.guarded(text) else text
        val result = ArrayList<MatchSpan>(2)
        for (pattern in patterns) {
            for (m in pattern.findAll(input)) {
                if (m.range.first < minStart) continue
                if (m.value.isBlank()) continue
                result.add(MatchSpan(target, m.range.first, m.range.last + 1, m.value.trim()))
            }
        }
        return result
    }
}
