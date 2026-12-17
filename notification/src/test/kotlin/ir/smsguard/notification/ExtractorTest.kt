package ir.smsguard.notification

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExtractorTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun builder() = NotificationCompat.Builder(context, "sms").setSmallIcon(android.R.drawable.sym_action_chat)

    @Test
    fun `messaging style conversation yields every message with timestamps`() {
        val me = Person.Builder().setName("Me").build()
        val sender = Person.Builder().setName("3000123").build()
        val style = NotificationCompat.MessagingStyle(me)
            .setConversationTitle("3000123")
            .addMessage("پیام اول", 1000L, sender)
            .addMessage("۲۰٪ تخفیف لغو۱۱", 2000L, sender)
        val n = builder().setStyle(style).build()
        val messages = SmsNotificationExtractor.extractMessages(n)
        assertEquals(2, messages.size)
        assertEquals("3000123", messages[1].sender)
        assertEquals("۲۰٪ تخفیف لغو۱۱", messages[1].body)
        assertEquals(2000L, messages[1].timestamp)
    }

    @Test
    fun `plain and big text notifications`() {
        val plain = builder().setContentTitle("+989121234567").setContentText("سلام").setWhen(5L).build()
        assertEquals(listOf(ExtractedMessage("+989121234567", "سلام", 5L)), SmsNotificationExtractor.extractMessages(plain))
        val big = builder().setContentTitle("Bank").setContentText("short…")
            .setStyle(NotificationCompat.BigTextStyle().bigText("full text")).setWhen(6L).build()
        assertEquals("full text", SmsNotificationExtractor.extractMessages(big).single().body)
    }

    @Test
    fun `missing content and inbox summaries`() {
        val empty = builder().setContentTitle("3000").build()
        assertEquals(null, SmsNotificationExtractor.extractMessages(empty).single().body)
        val inbox = builder().setContentTitle("2 messages").setStyle(NotificationCompat.InboxStyle().addLine("a").addLine("b")).build()
        assertTrue(SmsNotificationExtractor.extractMessages(inbox).isEmpty())
    }

    @Test
    fun `redaction placeholders are detected`() {
        assertTrue(SmsNotificationExtractor.isPlaceholder("Sensitive notification content hidden"))
        assertTrue(!SmsNotificationExtractor.isPlaceholder("کد ورود ۱۲۳۴"))
    }

    @Test
    fun `group summary flag is reported`() {
        val n = builder().setContentTitle("x").setContentText("y").setGroup("g").setGroupSummary(true).build()
        assertTrue(n.flags and Notification.FLAG_GROUP_SUMMARY != 0)
    }
}
