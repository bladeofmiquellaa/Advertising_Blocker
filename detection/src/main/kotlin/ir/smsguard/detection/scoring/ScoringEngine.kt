package ir.smsguard.detection.scoring

import ir.smsguard.detection.model.GroupContribution
import ir.smsguard.detection.model.MatchKind
import ir.smsguard.detection.model.MatchedRule
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.rules.CombinationRule
import ir.smsguard.detection.rules.MatchSpan

/** Evidence produced by one rule before scoring. */
data class RuleEvidence(
    val ruleId: String,
    val label: String,
    val group: RuleGroup,
    val kind: MatchKind,
    val weight: Int,
    val spans: List<MatchSpan>,
)

data class ScoreBreakdown(
    val contentScore: Int,
    val matchedRules: List<MatchedRule>,
    val groupContributions: List<GroupContribution>,
    /** Groups that contributed positive, non suppressed content evidence. */
    val evidenceGroups: Set<RuleGroup>,
)

/**
 * Weighted scoring with:
 * - overlap suppression: evidence fully contained in a stronger match of another rule adds nothing
 *   (e.g. «تخفیف» inside «تخفیف شگفت‌انگیز»),
 * - per group maximum contribution,
 * - combination bonuses only when both sides are backed by distinct, non overlapping evidence.
 */
class ScoringEngine(
    private val combinations: List<CombinationRule>,
    private val maxCombinationTotal: Int,
) {
    fun score(evidence: List<RuleEvidence>, groupMax: (RuleGroup) -> Int): ScoreBreakdown {
        val suppressed = evidence.map { candidate ->
            candidate.weight > 0 && candidate.spans.isNotEmpty() && candidate.spans.all { span ->
                evidence.any { other ->
                    other !== candidate && other.weight >= candidate.weight && other.weight > 0 &&
                        other.spans.any { it.contains(span) && (it.end - it.start) > (span.end - span.start) }
                }
            }
        }

        val matched = ArrayList<MatchedRule>()
        val groupContributions = ArrayList<GroupContribution>()
        var total = 0
        val evidenceGroups = HashSet<RuleGroup>()

        evidence.indices.groupBy { evidence[it].group }.forEach { (group, indices) ->
            val active = indices.filter { !suppressed[it] }
            val positive = active.sumOf { maxOf(0, evidence[it].weight) }
            val negative = active.sumOf { minOf(0, evidence[it].weight) }
            val cap = groupMax(group)
            val appliedPositive = minOf(positive, cap)
            val applied = appliedPositive + maxOf(negative, -cap)
            total += applied
            if (appliedPositive > 0 && group.countsAsContentEvidence) evidenceGroups.add(group)
            groupContributions.add(GroupContribution(group, positive + negative, cap, applied))
            // Distribute the capped positive amount over rules in order, for explanations.
            var remaining = appliedPositive
            for (i in indices) {
                val e = evidence[i]
                val appliedWeight = when {
                    suppressed[i] -> 0
                    e.weight < 0 -> e.weight
                    else -> minOf(e.weight, remaining).also { remaining -= it }
                }
                matched.add(
                    MatchedRule(
                        ruleId = e.ruleId,
                        label = e.label,
                        group = group,
                        kind = e.kind,
                        weight = e.weight,
                        appliedWeight = appliedWeight,
                        matchedText = e.spans.firstOrNull()?.text,
                        suppressed = suppressed[i],
                    ),
                )
            }
        }

        // Combination bonuses.
        val active = evidence.filterIndexed { i, e -> !suppressed[i] && e.weight > 0 }
        var comboTotal = 0
        for (combo in combinations) {
            val a = active.filter { combo.sideA.accepts(it.ruleId, it.group) }
            val b = active.filter { combo.sideB.accepts(it.ruleId, it.group) }
            val distinct = a.any { ea ->
                b.any { eb -> ea.ruleId != eb.ruleId && ea.spans.none { sa -> eb.spans.any { sb -> sa.overlaps(sb) } } }
            }
            if (!distinct) continue
            val bonus = minOf(combo.bonus, maxCombinationTotal - comboTotal)
            if (bonus <= 0) continue
            comboTotal += bonus
            matched.add(MatchedRule(combo.id, combo.description, null, MatchKind.COMBINATION, combo.bonus, bonus, null))
        }
        total += comboTotal

        return ScoreBreakdown(total, matched, groupContributions, evidenceGroups)
    }
}
