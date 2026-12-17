package ir.smsguard.domain.models

import ir.smsguard.detection.model.Sensitivity

enum class ProtectionMode {
    /** Nothing is processed. */
    DISABLED,

    /** Messages are analysed and stored, notifications are never dismissed. Default after installation. */
    MONITOR,

    /** Promotional notifications are dismissed. */
    ACTIVE,
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class TextScale(val factor: Float) { SMALL(0.9f), NORMAL(1.0f), LARGE(1.15f), EXTRA_LARGE(1.3f) }

/** Retention options for application history (days; 0 = keep until cleared manually). */
enum class RetentionPeriod(val days: Int) { WEEK(7), MONTH(30), QUARTER(90), YEAR(365), FOREVER(0) }

data class MessagingApp(val packageName: String, val builtIn: Boolean)

object KnownMessagingApps {
    const val SAMSUNG_MESSAGES = "com.samsung.android.messaging"
    const val GOOGLE_MESSAGES = "com.google.android.apps.messaging"
    val defaults: Set<String> = setOf(SAMSUNG_MESSAGES, GOOGLE_MESSAGES)
}

data class AppSettings(
    val onboardingCompleted: Boolean = false,
    val protectionMode: ProtectionMode = ProtectionMode.MONITOR,
    val sensitivity: Sensitivity = Sensitivity.DEFAULT,
    val essentialProtection: Boolean = true,
    val monitoredPackages: Set<String> = KnownMessagingApps.defaults,
    val optOutDetection: Boolean = true,
    val discountDetection: Boolean = true,
    val linkDetection: Boolean = true,
    val senderReputation: Boolean = true,
    val learnFromFeedback: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val textScale: TextScale = TextScale.NORMAL,
    val retention: RetentionPeriod = RetentionPeriod.QUARTER,
    val storeMessageContent: Boolean = true,
    /** Raw OTP / banking / payment / security texts are not stored unless the user opts in. */
    val storeSensitiveContent: Boolean = false,
    val lastRetentionRunEpochDay: Long = 0,
)
