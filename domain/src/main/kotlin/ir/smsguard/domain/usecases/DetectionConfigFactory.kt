package ir.smsguard.domain.usecases

import ir.smsguard.detection.model.DetectionConfig
import ir.smsguard.detection.model.RuleOverride
import ir.smsguard.detection.model.SenderListStatus
import ir.smsguard.detection.model.SenderReputationStats
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.models.AppSettings
import ir.smsguard.domain.models.RuleConfiguration

/** Builds the engine configuration from user settings and rule configuration. */
object DetectionConfigFactory {
    fun create(
        settings: AppSettings,
        rules: RuleConfiguration?,
        senderListStatus: SenderListStatus = SenderListStatus.NONE,
        reputation: SenderReputationStats? = null,
        sensitivity: Sensitivity = settings.sensitivity,
    ): DetectionConfig = DetectionConfig(
        sensitivity = sensitivity,
        essentialProtectionEnabled = settings.essentialProtection,
        optOutDetectionEnabled = settings.optOutDetection,
        discountDetectionEnabled = settings.discountDetection,
        linkDetectionEnabled = settings.linkDetection,
        senderReputationEnabled = settings.senderReputation,
        learnFromFeedback = settings.learnFromFeedback,
        ruleOverrides = rules?.builtIn.orEmpty()
            .filter { it.modified }
            .associate { it.id to RuleOverride(it.id, it.enabled, it.weight) },
        groupMaxOverrides = rules?.groups.orEmpty()
            .filter { it.maxContribution != it.group.defaultMaxContribution }
            .associate { it.group to it.maxContribution },
        customRules = rules?.custom.orEmpty().filter { it.enabled },
        senderListStatus = senderListStatus,
        senderReputation = reputation,
    )
}
