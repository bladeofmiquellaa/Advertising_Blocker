package ir.smsguard.detection.classification

import ir.smsguard.detection.model.DecisionReason
import ir.smsguard.detection.model.DetectionAction
import ir.smsguard.detection.model.DetectionConfig
import ir.smsguard.detection.model.DetectionInput
import ir.smsguard.detection.model.DetectionResult
import ir.smsguard.detection.model.MatchKind
import ir.smsguard.detection.model.MatchedRule
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.ProtectionMatch
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.model.SenderListStatus
import ir.smsguard.detection.normalization.NormalizedMessage
import ir.smsguard.detection.normalization.PersianNormalizer
import ir.smsguard.detection.protection.ProtectionEngine
import ir.smsguard.detection.reputation.ReputationCalculator
import ir.smsguard.detection.rules.BuiltInRules
import ir.smsguard.detection.rules.CustomRule
import ir.smsguard.detection.rules.CustomRuleCompiler
import ir.smsguard.detection.rules.RegexBudgetExceededException
import ir.smsguard.detection.rules.RuleDefinition
import ir.smsguard.detection.rules.RuleMatcher
import ir.smsguard.detection.scoring.RuleEvidence
import ir.smsguard.detection.scoring.ScoringEngine
import java.util.concurrent.ConcurrentHashMap

/**
 * Offline, deterministic SMS spam detection engine. Pure Kotlin: no Android dependencies.
 *
 * Decision order (first match wins):
 * 1. Missing or redacted content -> UNKNOWN, keep.
 * 2. Essential-message protection -> PROTECTED, keep. Never overridden by anything else.
 * 3. Allowlisted sender -> SAFE, keep.
 * 4. Blocklisted sender -> PROMOTIONAL, dismiss.
 * 5. Weighted score against the sensitivity threshold, with a minimum-evidence safeguard.
 *
 * Thread safe; a single instance should be shared.
 */
class SpamDetectionEngine(
    private val normalizer: PersianNormalizer = PersianNormalizer(),
    private val builtInRules: List<RuleDefinition> = BuiltInRules.all,
    private val protectionEngine: ProtectionEngine = ProtectionEngine(),
    private val scoringEngine: ScoringEngine = ScoringEngine(BuiltInRules.combinations, BuiltInRules.MAX_COMBINATION_TOTAL),
) {
    private class CompiledCustomRule(val matcher: RuleMatcher?)

    private val customCache = ConcurrentHashMap<CustomRule, CompiledCustomRule>()

    fun normalize(text: String): NormalizedMessage = normalizer.normalize(text)

    fun analyze(input: DetectionInput, config: DetectionConfig = DetectionConfig()): DetectionResult {
        val threshold = config.sensitivity.threshold
        val reputationScore = if (config.senderReputationEnabled) {
            ReputationCalculator.score(config.senderReputation, config.learnFromFeedback)
        } else {
            50
        }
        val base = DetectionResult(
            classification = MessageClassification.UNKNOWN,
            rawScore = 0,
            finalScore = 0,
            matchedRules = emptyList(),
            protectedReason = null,
            senderReputationScore = reputationScore,
            recommendedAction = DetectionAction.KEEP,
            threshold = threshold,
            sensitivity = config.sensitivity,
        )

        val body = input.body
        if (input.isRedacted || body.isNullOrBlank()) {
            return base.copy(decisionReason = DecisionReason.CONTENT_UNAVAILABLE)
        }
        val message = normalizer.normalize(body)
        if (message.isBlank) return base.copy(decisionReason = DecisionReason.CONTENT_UNAVAILABLE)

        // ---- Content scoring ------------------------------------------------------------------------
        val evidence = collectEvidence(message, config)
        val breakdown = scoringEngine.score(evidence) { group -> config.groupMaxOverrides[group] ?: group.defaultMaxContribution }
        val contentScore = breakdown.contentScore
        val hasOptOut = RuleGroup.OPT_OUT in breakdown.evidenceGroups
        val hasCustomPositive = breakdown.matchedRules.any { it.kind == MatchKind.CUSTOM_RULE && it.appliedWeight > 0 }

        // ---- Essential message protection (highest priority) ----------------------------------------
        val strongPromo = hasOptOut || message.urls.isNotEmpty() || contentScore >= 50
        val protection: ProtectionMatch? = protectionEngine.evaluate(message, input.sender, config.essentialProtectionEnabled, strongPromo)

        // ---- Sender reputation ---------------------------------------------------------------------
        var reputationContribution = 0
        if (config.senderReputationEnabled && config.senderListStatus == SenderListStatus.NONE) {
            val c = ReputationCalculator.contribution(config.senderReputation, config.learnFromFeedback)
            // A good history may always lower the score; a bad history only reinforces real content evidence.
            reputationContribution = if (c > 0 && contentScore < MIN_CONTENT_FOR_REPUTATION) 0 else c
        }
        val matched = breakdown.matchedRules.toMutableList()
        if (reputationContribution != 0) {
            matched += MatchedRule(
                ruleId = "sender_reputation",
                label = "Sender reputation",
                group = RuleGroup.SENDER_REPUTATION,
                kind = MatchKind.SENDER_REPUTATION,
                weight = reputationContribution,
                appliedWeight = reputationContribution,
                matchedText = null,
            )
        }

        val rawScore = contentScore + reputationContribution
        val finalScore = rawScore.coerceIn(0, 100)
        val enoughEvidence = hasOptOut || hasCustomPositive || breakdown.evidenceGroups.size >= 2
        val contentAlonePromotional = contentScore >= threshold && enoughEvidence

        val scored = base.copy(
            rawScore = rawScore,
            finalScore = finalScore,
            matchedRules = matched,
            contentScore = contentScore,
            senderReputationContribution = reputationContribution,
            groupContributions = breakdown.groupContributions,
            contentAlonePromotional = contentAlonePromotional,
        )

        if (protection != null) {
            return scored.copy(
                classification = MessageClassification.PROTECTED,
                protectedReason = protection.category.id,
                protection = protection,
                recommendedAction = DetectionAction.KEEP,
                decisionReason = DecisionReason.PROTECTED_ESSENTIAL,
            )
        }

        when (config.senderListStatus) {
            SenderListStatus.ALLOWED -> return scored.copy(
                classification = MessageClassification.SAFE,
                recommendedAction = DetectionAction.KEEP,
                decisionReason = DecisionReason.ALLOWLISTED_SENDER,
                matchedRules = matched + MatchedRule("sender_allowed", "Allowed sender", null, MatchKind.SENDER_LIST, 0, 0, null),
            )
            SenderListStatus.BLOCKED -> return scored.copy(
                classification = MessageClassification.PROMOTIONAL,
                recommendedAction = DetectionAction.DISMISS,
                decisionReason = DecisionReason.BLOCKLISTED_SENDER,
                finalScore = 100,
                matchedRules = matched + MatchedRule("sender_blocked", "Blocked sender", null, MatchKind.SENDER_LIST, 100, 100, null),
            )
            SenderListStatus.NONE -> Unit
        }

        return when {
            finalScore >= threshold && enoughEvidence -> scored.copy(
                classification = MessageClassification.PROMOTIONAL,
                recommendedAction = DetectionAction.DISMISS,
                decisionReason = DecisionReason.SCORE_ABOVE_THRESHOLD,
            )
            finalScore >= threshold -> scored.copy(
                classification = MessageClassification.SUSPICIOUS,
                decisionReason = DecisionReason.INSUFFICIENT_EVIDENCE,
            )
            finalScore >= config.sensitivity.suspiciousThreshold -> scored.copy(
                classification = MessageClassification.SUSPICIOUS,
                decisionReason = DecisionReason.SCORE_SUSPICIOUS,
            )
            else -> scored.copy(
                classification = MessageClassification.SAFE,
                decisionReason = DecisionReason.SCORE_BELOW_THRESHOLD,
            )
        }
    }

    private fun collectEvidence(message: NormalizedMessage, config: DetectionConfig): List<RuleEvidence> {
        val evidence = ArrayList<RuleEvidence>()
        for (rule in builtInRules) {
            if (!isGroupEnabled(rule.group, config)) continue
            val override = config.ruleOverrides[rule.id]
            if (override != null && !override.enabled) continue
            val weight = (override?.weight ?: rule.defaultWeight).coerceIn(0, 100)
            if (weight == 0) continue
            val spans = rule.matcher.find(message)
            if (spans.isEmpty()) continue
            evidence += RuleEvidence(rule.id, rule.description, rule.group, MatchKind.RULE, weight, spans)
        }
        for (custom in config.customRules) {
            if (!custom.enabled || custom.weight == 0) continue
            val matcher = customCache.getOrPut(custom) {
                CompiledCustomRule((CustomRuleCompiler.compile(custom) as? CustomRuleCompiler.Result.Ok)?.matcher)
            }.matcher ?: continue
            val spans = try {
                matcher.find(message)
            } catch (e: RegexBudgetExceededException) {
                emptyList()
            }
            if (spans.isEmpty()) continue
            val group = if (custom.group == RuleGroup.SENDER_REPUTATION) RuleGroup.CUSTOM else custom.group
            evidence += RuleEvidence(
                ruleId = "custom_${custom.id}",
                label = custom.name,
                group = group,
                kind = MatchKind.CUSTOM_RULE,
                weight = custom.weight.coerceIn(CustomRule.MIN_WEIGHT, CustomRule.MAX_WEIGHT),
                spans = spans,
            )
        }
        if (customCache.size > 1_000) customCache.clear()
        return evidence
    }

    private fun isGroupEnabled(group: RuleGroup, config: DetectionConfig): Boolean = when (group) {
        RuleGroup.OPT_OUT -> config.optOutDetectionEnabled
        RuleGroup.DISCOUNT -> config.discountDetectionEnabled
        RuleGroup.URL -> config.linkDetectionEnabled
        else -> true
    }

    companion object {
        /** Positive sender reputation is ignored unless the content alone scores at least this much. */
        const val MIN_CONTENT_FOR_REPUTATION = 15
    }
}
