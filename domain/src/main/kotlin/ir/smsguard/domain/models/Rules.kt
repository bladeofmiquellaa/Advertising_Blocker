package ir.smsguard.domain.models

import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.rules.CustomRule

/** A built-in rule with the user's current configuration. */
data class BuiltInRuleState(
    val id: String,
    val group: RuleGroup,
    val defaultWeight: Int,
    val weight: Int,
    val enabled: Boolean,
) {
    val modified: Boolean get() = weight != defaultWeight || !enabled
}

data class RuleGroupState(val group: RuleGroup, val maxContribution: Int)

data class RuleConfiguration(
    val builtIn: List<BuiltInRuleState>,
    val custom: List<CustomRule>,
    val groups: List<RuleGroupState>,
)
