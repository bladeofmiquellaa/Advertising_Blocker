package ir.smsguard.detection.rules

import ir.smsguard.detection.model.RuleGroup
import kotlinx.serialization.Serializable

@Serializable
enum class CustomRuleType { KEYWORD, PHRASE, REGEX }

/** A user defined rule. Weights may be negative to lower the score of known legitimate wording. */
@Serializable
data class CustomRule(
    val id: String,
    val name: String,
    val type: CustomRuleType,
    val pattern: String,
    val weight: Int,
    val group: RuleGroup = RuleGroup.CUSTOM,
    val enabled: Boolean = true,
) {
    companion object {
        const val MIN_WEIGHT = -100
        const val MAX_WEIGHT = 100
        const val MAX_NAME_LENGTH = 60
    }
}

/** Compiles custom rules into matchers. Invalid rules compile to null and are skipped. */
object CustomRuleCompiler {
    private val normalizer = ir.smsguard.detection.normalization.PersianNormalizer()

    sealed interface Result {
        data class Ok(val matcher: RuleMatcher) : Result
        data class Error(val reason: RegexSafety.InvalidReason) : Result
    }

    fun compile(rule: CustomRule): Result {
        return when (rule.type) {
            CustomRuleType.KEYWORD -> {
                val keyword = normalizer.normalizeForMatching(rule.pattern)
                if (keyword.isBlank()) return Result.Error(RegexSafety.InvalidReason.EMPTY)
                if (keyword.length > RegexSafety.MAX_PATTERN_LENGTH) return Result.Error(RegexSafety.InvalidReason.TOO_LONG)
                val regex = Regex(PatternBuilder.START + Regex.escape(keyword).replace(" ", "\\E\\s?\\Q") + PatternBuilder.END)
                Result.Ok(RegexMatcher(listOf(regex)))
            }
            CustomRuleType.PHRASE -> {
                if (normalizer.normalizeForMatching(rule.pattern).isBlank()) return Result.Error(RegexSafety.InvalidReason.EMPTY)
                if (rule.pattern.length > RegexSafety.MAX_PATTERN_LENGTH) return Result.Error(RegexSafety.InvalidReason.TOO_LONG)
                Result.Ok(RegexMatcher(listOf(Regex(PatternBuilder.phraseRegex(rule.pattern)))))
            }
            CustomRuleType.REGEX -> when (val v = RegexSafety.validate(rule.pattern)) {
                is RegexSafety.Validation.Invalid -> Result.Error(v.reason)
                RegexSafety.Validation.Valid -> Result.Ok(RegexMatcher(listOf(Regex(rule.pattern, RegexOption.IGNORE_CASE)), guard = true))
            }
        }
    }
}
