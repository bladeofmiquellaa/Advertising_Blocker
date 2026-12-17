package ir.smsguard.detection.rules

import ir.smsguard.detection.model.RuleGroup

/**
 * A built-in detection rule. User facing labels are resolved from Android string resources by [id]
 * (resource name `rule_<id>`); [description] is a developer facing English description.
 */
class RuleDefinition(
    val id: String,
    val group: RuleGroup,
    val defaultWeight: Int,
    val description: String,
    val matcher: RuleMatcher,
)

/** Contextual combination of independent evidence. */
class CombinationRule(
    val id: String,
    val bonus: Int,
    val description: String,
    /** Evidence A: matched rule ids or whole groups. */
    val sideA: Evidence,
    val sideB: Evidence,
) {
    class Evidence(val ruleIds: Set<String> = emptySet(), val groups: Set<RuleGroup> = emptySet()) {
        fun accepts(ruleId: String, group: RuleGroup?): Boolean = ruleId in ruleIds || (group != null && group in groups)
    }
}
