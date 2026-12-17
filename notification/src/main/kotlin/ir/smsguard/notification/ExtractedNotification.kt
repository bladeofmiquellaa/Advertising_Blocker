package ir.smsguard.notification

/** A single message found inside an SMS app notification. */
data class ExtractedMessage(
    val sender: String?,
    val body: String?,
    /** Message timestamp (MessagingStyle) or the notification "when" time. */
    val timestamp: Long,
)

data class ExtractedNotification(
    val key: String,
    val packageName: String,
    val postTime: Long,
    val messages: List<ExtractedMessage>,
    /** Content hidden by the system (Android 15 sensitive notifications, lock screen redaction...). */
    val redacted: Boolean,
    val isGroupSummary: Boolean,
)
