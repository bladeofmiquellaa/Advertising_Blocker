package ir.smsguard.notification

import android.app.Notification
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat

/**
 * Extracts sender and text from SMS notifications of Samsung Messages, Google Messages and other apps
 * that use standard notification styles. Never modifies the notification.
 */
object SmsNotificationExtractor {

    /** Placeholders shown instead of hidden content (lowercase, compared after trimming). */
    private val redactionPlaceholders = setOf(
        "sensitive notification content hidden",
        "contents hidden",
        "content hidden",
        "new message",
        "پیام جدید",
        "محتوای اعلان حساس پنهان شد",
        "محتوا پنهان است",
    )

    fun extract(sbn: StatusBarNotification): ExtractedNotification {
        val notification = sbn.notification
        val isSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
        val messages = extractMessages(notification)
        // Android 15+ replaces sensitive content (e.g. OTPs) with a placeholder for listeners without the
        // RECEIVE_SENSITIVE_NOTIFICATIONS privilege; such messages are recorded as UNKNOWN and never dismissed.
        val redacted = messages.isNotEmpty() && messages.all { isPlaceholder(it.body) }
        return ExtractedNotification(
            key = sbn.key,
            packageName = sbn.packageName,
            postTime = sbn.postTime,
            messages = messages,
            redacted = redacted,
            isGroupSummary = isSummary,
        )
    }

    fun extractMessages(notification: Notification): List<ExtractedMessage> {
        val extras = notification.extras ?: return emptyList()
        val style = try {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        } catch (e: RuntimeException) {
            null
        }
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        if (style != null && style.messages.isNotEmpty()) {
            val conversationTitle = style.conversationTitle?.toString()?.trim()
            val isGroup = style.isGroupConversation
            return style.messages.map { m ->
                val person = m.person?.name?.toString()?.trim()
                val sender = when {
                    // In 1:1 SMS conversations the conversation title is the sender number/name.
                    !isGroup && !conversationTitle.isNullOrEmpty() -> conversationTitle
                    !person.isNullOrEmpty() -> person
                    else -> title
                }
                ExtractedMessage(sender = sender, body = m.text?.toString(), timestamp = m.timestamp)
            }
        }
        val big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val body = big?.takeIf { it.isNotBlank() } ?: text
        // InboxStyle summaries ("3 new messages") without a single message body are not processed.
        if (body.isNullOrBlank()) {
            return if (title != null && extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES) == null) {
                listOf(ExtractedMessage(title, null, notification.`when`))
            } else {
                emptyList()
            }
        }
        return listOf(ExtractedMessage(title, body, notification.`when`))
    }

    fun isPlaceholder(body: String?): Boolean {
        if (body == null) return false
        return body.trim().lowercase() in redactionPlaceholders
    }
}
