package ir.smsguard.core.localization

import androidx.annotation.StringRes
import ir.smsguard.detection.model.DecisionReason
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.ProtectionCategory
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.models.DismissalStatus
import ir.smsguard.domain.models.HistorySort
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.models.RetentionPeriod
import ir.smsguard.domain.models.TextScale
import ir.smsguard.domain.models.ThemeMode

/** Maps engine and domain values to Persian string resources. */
object Labels {
    private val ruleLabels: Map<String, Int> = mapOf(
        "optout_code" to R.string.rule_optout_code,
        "optout_send" to R.string.rule_optout_send,
        "optout_membership" to R.string.rule_optout_membership,
        "percent_discount" to R.string.rule_percent_discount,
        "amazing_discount" to R.string.rule_amazing_discount,
        "discount_code" to R.string.rule_discount_code,
        "discount_code_value" to R.string.rule_discount_code_value,
        "discount" to R.string.rule_discount,
        "special_sale" to R.string.rule_special_sale,
        "special_offer" to R.string.rule_special_offer,
        "exceptional_price" to R.string.rule_exceptional_price,
        "promo_price" to R.string.rule_promo_price,
        "free_shipping" to R.string.rule_free_shipping,
        "cash_purchase" to R.string.rule_cash_purchase,
        "clearance_sale" to R.string.rule_clearance_sale,
        "sales_festival" to R.string.rule_sales_festival,
        "installment_purchase" to R.string.rule_installment_purchase,
        "commercial_occasion" to R.string.rule_commercial_occasion,
        "online_store" to R.string.rule_online_store,
        "view_and_buy" to R.string.rule_view_and_buy,
        "purchase_invitation" to R.string.rule_purchase_invitation,
        "purchase_credit" to R.string.rule_purchase_credit,
        "lottery" to R.string.rule_lottery,
        "prize_rain" to R.string.rule_prize_rain,
        "prize" to R.string.rule_prize,
        "purchase_gift" to R.string.rule_purchase_gift,
        "gift" to R.string.rule_gift,
        "cashback" to R.string.rule_cashback,
        "only_today" to R.string.rule_only_today,
        "until_tonight" to R.string.rule_until_tonight,
        "limited_time" to R.string.rule_limited_time,
        "limited_chance" to R.string.rule_limited_chance,
        "shortened_link" to R.string.rule_shortened_link,
        "web_link" to R.string.rule_web_link,
        "excessive_emoji" to R.string.rule_excessive_emoji,
        "product_you_saw" to R.string.rule_product_you_saw,
        "personalized_offer" to R.string.rule_personalized_offer,
        "combo_discount_link" to R.string.rule_combo_discount_link,
        "combo_lottery_purchase" to R.string.rule_combo_lottery_purchase,
        "combo_gift_occasion" to R.string.rule_combo_gift_occasion,
        "combo_price_free_shipping" to R.string.rule_combo_price_free_shipping,
        "combo_percent_deadline" to R.string.rule_combo_percent_deadline,
        "combo_recommendation_link" to R.string.rule_combo_recommendation_link,
        "combo_credit_commercial" to R.string.rule_combo_credit_commercial,
        "combo_discount_code" to R.string.rule_combo_discount_code,
        "combo_offer_optout" to R.string.rule_combo_offer_optout,
        "sender_reputation" to R.string.rule_sender_reputation,
        "sender_allowed" to R.string.rule_sender_allowed,
        "sender_blocked" to R.string.rule_sender_blocked,
    )

    /** Resource for a built-in rule, combination or sender rule; null for custom rules. */
    @StringRes
    fun rule(ruleId: String): Int? = ruleLabels[ruleId]

    const val CUSTOM_RULE_PREFIX = "custom_"

    @StringRes
    fun classification(c: MessageClassification): Int = when (c) {
        MessageClassification.SAFE -> R.string.class_safe
        MessageClassification.SUSPICIOUS -> R.string.class_suspicious
        MessageClassification.PROMOTIONAL -> R.string.class_promotional
        MessageClassification.PROTECTED -> R.string.class_protected
        MessageClassification.UNKNOWN -> R.string.class_unknown
    }

    @StringRes
    fun mode(m: ProtectionMode): Int = when (m) {
        ProtectionMode.DISABLED -> R.string.mode_disabled
        ProtectionMode.MONITOR -> R.string.mode_monitor
        ProtectionMode.ACTIVE -> R.string.mode_active
    }

    @StringRes
    fun modeDescription(m: ProtectionMode): Int = when (m) {
        ProtectionMode.DISABLED -> R.string.mode_disabled_desc
        ProtectionMode.MONITOR -> R.string.mode_monitor_desc
        ProtectionMode.ACTIVE -> R.string.mode_active_desc
    }

    @StringRes
    fun sensitivity(s: Sensitivity): Int = when (s) {
        Sensitivity.CONSERVATIVE -> R.string.sens_conservative
        Sensitivity.BALANCED -> R.string.sens_balanced
        Sensitivity.STRICT -> R.string.sens_strict
        Sensitivity.AGGRESSIVE -> R.string.sens_aggressive
    }

    @StringRes
    fun sensitivityDescription(s: Sensitivity): Int = when (s) {
        Sensitivity.CONSERVATIVE -> R.string.sens_conservative_desc
        Sensitivity.BALANCED -> R.string.sens_balanced_desc
        Sensitivity.STRICT -> R.string.sens_strict_desc
        Sensitivity.AGGRESSIVE -> R.string.sens_aggressive_desc
    }

    @StringRes
    fun protection(c: ProtectionCategory): Int = when (c) {
        ProtectionCategory.ONE_TIME_PASSWORD -> R.string.protect_otp
        ProtectionCategory.BANKING_TRANSACTION -> R.string.protect_banking
        ProtectionCategory.PAYMENT_CONFIRMATION -> R.string.protect_payment
        ProtectionCategory.SECURITY_ALERT -> R.string.protect_security
        ProtectionCategory.EMERGENCY -> R.string.protect_emergency
        ProtectionCategory.DELIVERY_TRACKING -> R.string.protect_delivery
        ProtectionCategory.ORDER_STATUS -> R.string.protect_order
        ProtectionCategory.MEDICAL_APPOINTMENT -> R.string.protect_medical
        ProtectionCategory.GOVERNMENT_SERVICE -> R.string.protect_government
        ProtectionCategory.BILL_PAYMENT -> R.string.protect_bill
        ProtectionCategory.PERSONAL_MESSAGE -> R.string.protect_personal
    }

    @StringRes
    fun decision(r: DecisionReason): Int = when (r) {
        DecisionReason.CONTENT_UNAVAILABLE -> R.string.reason_content_unavailable
        DecisionReason.PROTECTED_ESSENTIAL -> R.string.reason_protected
        DecisionReason.ALLOWLISTED_SENDER -> R.string.reason_allowlisted
        DecisionReason.BLOCKLISTED_SENDER -> R.string.reason_blocklisted
        DecisionReason.SCORE_ABOVE_THRESHOLD -> R.string.reason_above_threshold
        DecisionReason.INSUFFICIENT_EVIDENCE -> R.string.reason_insufficient
        DecisionReason.SCORE_SUSPICIOUS -> R.string.reason_suspicious
        DecisionReason.SCORE_BELOW_THRESHOLD -> R.string.reason_below_threshold
    }

    @StringRes
    fun dismissal(s: DismissalStatus): Int = when (s) {
        DismissalStatus.NOT_REQUIRED -> R.string.dismiss_not_required
        DismissalStatus.MONITOR_ONLY -> R.string.dismiss_monitor_only
        DismissalStatus.PENDING -> R.string.dismiss_pending
        DismissalStatus.DISMISSED -> R.string.dismiss_dismissed
        DismissalStatus.FAILED -> R.string.dismiss_failed
        DismissalStatus.SKIPPED_MIXED_CONTENT -> R.string.dismiss_mixed
        DismissalStatus.SKIPPED_NOTIFICATION_CHANGED -> R.string.dismiss_changed
    }

    @StringRes
    fun group(g: RuleGroup): Int = when (g) {
        RuleGroup.OPT_OUT -> R.string.group_opt_out
        RuleGroup.DISCOUNT -> R.string.group_discount
        RuleGroup.COMMERCIAL_OFFER -> R.string.group_commercial_offer
        RuleGroup.PURCHASE_INVITATION -> R.string.group_purchase_invitation
        RuleGroup.FINANCIAL_INCENTIVE -> R.string.group_financial_incentive
        RuleGroup.PROMOTIONAL_DEADLINE -> R.string.group_promotional_deadline
        RuleGroup.URL -> R.string.group_url
        RuleGroup.PROMOTIONAL_FORMATTING -> R.string.group_promotional_formatting
        RuleGroup.PERSONALIZED_RECOMMENDATION -> R.string.group_personalized_recommendation
        RuleGroup.SENDER_REPUTATION -> R.string.group_sender_reputation
        RuleGroup.CUSTOM -> R.string.group_custom
    }

    @StringRes
    fun theme(t: ThemeMode): Int = when (t) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

    @StringRes
    fun textScale(t: TextScale): Int = when (t) {
        TextScale.SMALL -> R.string.text_small
        TextScale.NORMAL -> R.string.text_normal
        TextScale.LARGE -> R.string.text_large
        TextScale.EXTRA_LARGE -> R.string.text_extra_large
    }

    @StringRes
    fun retention(r: RetentionPeriod): Int = when (r) {
        RetentionPeriod.WEEK -> R.string.retention_week
        RetentionPeriod.MONTH -> R.string.retention_month
        RetentionPeriod.QUARTER -> R.string.retention_quarter
        RetentionPeriod.YEAR -> R.string.retention_year
        RetentionPeriod.FOREVER -> R.string.retention_forever
    }

    @StringRes
    fun sort(s: HistorySort): Int = when (s) {
        HistorySort.NEWEST -> R.string.sort_newest
        HistorySort.OLDEST -> R.string.sort_oldest
        HistorySort.SCORE_HIGH -> R.string.sort_score_high
        HistorySort.SCORE_LOW -> R.string.sort_score_low
    }
}
