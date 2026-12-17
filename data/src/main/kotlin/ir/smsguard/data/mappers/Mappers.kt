package ir.smsguard.data.mappers

import ir.smsguard.core.database.dao.HistoryRow
import ir.smsguard.core.database.entity.DailyStatisticsEntity
import ir.smsguard.core.database.entity.MatchedRuleEntity
import ir.smsguard.core.database.entity.SenderReputationEntity
import ir.smsguard.detection.model.DecisionReason
import ir.smsguard.detection.model.MatchKind
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.ProtectionCategory
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.model.SenderReputationStats
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.models.DailyStatistics
import ir.smsguard.domain.models.DetectionRecord
import ir.smsguard.domain.models.DismissalStatus
import ir.smsguard.domain.models.FeedbackType
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.models.SenderReputation
import ir.smsguard.domain.models.StoredMatchedRule

internal inline fun <reified T : Enum<T>> String?.toEnumOr(default: T): T =
    this?.let { v -> enumValues<T>().firstOrNull { it.name == v } } ?: default

internal inline fun <reified T : Enum<T>> String?.toEnumOrNull(): T? =
    this?.let { v -> enumValues<T>().firstOrNull { it.name == v } }

internal fun HistoryRow.toDomain(rules: List<StoredMatchedRule> = emptyList()) = DetectionRecord(
    id = id,
    sender = sender,
    senderKey = senderKey,
    packageName = packageName,
    body = body,
    bodyStored = bodyStored,
    receivedAt = receivedAt,
    classification = classification.toEnumOr(MessageClassification.UNKNOWN),
    rawScore = rawScore,
    finalScore = finalScore,
    contentScore = contentScore,
    threshold = threshold,
    sensitivity = sensitivity.toEnumOr(Sensitivity.DEFAULT),
    protectionCategory = ProtectionCategory.fromId(protectionCategory),
    reputationScore = reputationScore,
    reputationContribution = reputationContribution,
    decisionReason = decisionReason.toEnumOr(DecisionReason.SCORE_BELOW_THRESHOLD),
    dismissalStatus = dismissalStatus.toEnumOr(DismissalStatus.NOT_REQUIRED),
    protectionMode = protectionMode.toEnumOr(ProtectionMode.MONITOR),
    mainRuleId = mainRuleId,
    mainRuleLabel = mainRuleLabel,
    feedback = feedback.toEnumOrNull<FeedbackType>(),
    matchedRules = rules,
)

internal fun MatchedRuleEntity.toDomain() = StoredMatchedRule(
    ruleId = ruleId,
    label = label,
    group = ruleGroup.toEnumOrNull<RuleGroup>(),
    kind = kind.toEnumOr(MatchKind.RULE),
    weight = weight,
    appliedWeight = appliedWeight,
    matchedText = matchedText,
    suppressed = suppressed,
)

internal fun SenderReputationEntity.toStats() = SenderReputationStats(
    totalMessages = totalMessages,
    promotionalCount = promotionalCount,
    normalCount = normalCount,
    protectedCount = protectedCount,
    userConfirmedPromotional = userConfirmedPromotional,
    userConfirmedNormal = userConfirmedNormal,
)

internal fun SenderReputationEntity.toDomain(allowlisted: Boolean, blocklisted: Boolean) = SenderReputation(
    sender = senderKey,
    displayName = displayName,
    totalMessages = totalMessages,
    promotionalCount = promotionalCount,
    normalCount = normalCount,
    protectedCount = protectedCount,
    userConfirmedPromotional = userConfirmedPromotional,
    userConfirmedNormal = userConfirmedNormal,
    reputationScore = reputationScore,
    firstSeen = firstSeen,
    lastSeen = lastSeen,
    allowlisted = allowlisted,
    blocklisted = blocklisted,
    autoPromotional = autoPromotional,
)

internal fun DailyStatisticsEntity.toDomain() = DailyStatistics(
    epochDay = epochDay,
    analyzed = analyzed,
    promotional = promotional,
    dismissed = dismissed,
    protected = protectedCount,
    suspicious = suspicious,
    safe = safe,
    unknown = unknown,
    falsePositives = falsePositives,
    sensitivityUsage = mapOf(
        Sensitivity.CONSERVATIVE to conservativeCount,
        Sensitivity.BALANCED to balancedCount,
        Sensitivity.STRICT to strictCount,
        Sensitivity.AGGRESSIVE to aggressiveCount,
    ),
)
