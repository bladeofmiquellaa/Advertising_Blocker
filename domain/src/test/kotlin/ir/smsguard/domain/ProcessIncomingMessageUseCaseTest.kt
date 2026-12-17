package ir.smsguard.domain

import ir.smsguard.detection.classification.SpamDetectionEngine
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.models.AppSettings
import ir.smsguard.domain.models.DismissalStatus
import ir.smsguard.domain.models.FeedbackType
import ir.smsguard.domain.models.IncomingMessage
import ir.smsguard.domain.models.KnownMessagingApps
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.models.SenderListType
import ir.smsguard.domain.usecases.AnalyzeLabMessageUseCase
import ir.smsguard.domain.usecases.ApplyRetentionPolicyUseCase
import ir.smsguard.domain.usecases.ManageSenderListsUseCase
import ir.smsguard.domain.usecases.ProcessIncomingMessageUseCase
import ir.smsguard.domain.usecases.ProcessingOutcome
import ir.smsguard.domain.usecases.SubmitFeedbackUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProcessIncomingMessageUseCaseTest {
    private val promo = "۲۰٪ تخفیف ویژه فقط امروز\nshop.ir/aB3dE\nلغو۱۱"
    private val otp = "رمز یکبار مصرف: ۱۲۳۴۵۶"

    private val settings = FakeSettings(AppSettings(protectionMode = ProtectionMode.ACTIVE))
    private val messages = FakeMessages()
    private val senders = FakeSenders()
    private val rules = FakeRules()
    private val time = FakeTime()
    private val engine = SpamDetectionEngine()
    private val useCase = ProcessIncomingMessageUseCase(engine, settings, messages, senders, rules, time)

    private fun msg(body: String?, sender: String? = "3000123", ts: Long = 1000L, pkg: String = KnownMessagingApps.GOOGLE_MESSAGES, redacted: Boolean = false) =
        IncomingMessage(pkg, sender, body, redacted, ts, time.now, "key")

    @Test
    fun `active mode dismisses promotional messages`() = runTest {
        val out = useCase(msg(promo))
        assertIs<ProcessingOutcome.Processed>(out)
        assertTrue(out.dismiss)
        assertEquals(DismissalStatus.PENDING, messages.statuses[out.recordId])
    }

    @Test
    fun `monitor mode stores but never dismisses`() = runTest {
        settings.setProtectionMode(ProtectionMode.MONITOR)
        val out = useCase(msg(promo)) as ProcessingOutcome.Processed
        assertFalse(out.dismiss)
        assertEquals(MessageClassification.PROMOTIONAL, out.result.classification)
        assertEquals(DismissalStatus.MONITOR_ONLY, messages.statuses[out.recordId])
    }

    @Test
    fun `disabled mode and unrelated apps are skipped`() = runTest {
        assertEquals(ProcessingOutcome.Skipped, useCase(msg(promo, pkg = "com.whatsapp")))
        settings.setProtectionMode(ProtectionMode.DISABLED)
        assertEquals(ProcessingOutcome.Skipped, useCase(msg(promo)))
        assertTrue(messages.stored.isEmpty())
    }

    @Test
    fun `duplicate notification updates are processed once`() = runTest {
        assertIs<ProcessingOutcome.Processed>(useCase(msg(promo)))
        assertIs<ProcessingOutcome.Duplicate>(useCase(msg(promo)))
        assertIs<ProcessingOutcome.Duplicate>(useCase(msg(promo, sender = "+983000123".replace("+98", "")).copy()))
        assertEquals(1, messages.stored.size)
        assertEquals(1, senders.recordCalls)
        // Same text at a different time is a new message
        assertIs<ProcessingOutcome.Processed>(useCase(msg(promo, ts = 2000L)))
    }

    @Test
    fun `concurrent duplicates are processed once`() = runTest {
        val results = (1..20).map { async { useCase(msg(promo)) } }.awaitAll()
        assertEquals(1, results.count { it is ProcessingOutcome.Processed })
        assertEquals(1, messages.stored.size)
    }

    @Test
    fun `sender variants share one identity`() = runTest {
        useCase(msg("سلام", sender = "+989121234567", ts = 1))
        useCase(msg("سلام دوباره", sender = "09121234567", ts = 2))
        assertEquals(2, senders.stats["09121234567"]?.totalMessages)
    }

    @Test
    fun `missing sender and redacted content are handled`() = runTest {
        val noSender = useCase(msg(promo, sender = null)) as ProcessingOutcome.Processed
        assertEquals(MessageClassification.PROMOTIONAL, noSender.result.classification)
        val redacted = useCase(msg(null, ts = 5, redacted = true)) as ProcessingOutcome.Processed
        assertEquals(MessageClassification.UNKNOWN, redacted.result.classification)
        assertFalse(redacted.dismiss)
        assertEquals(0, senders.recordCalls)
    }

    @Test
    fun `sensitive content is not stored by default`() = runTest {
        val out = useCase(msg(otp)) as ProcessingOutcome.Processed
        val stored = messages.stored.values.first { it.first == out.recordId }.second
        assertNull(stored.body)
        assertFalse(stored.bodyStored)
        settings.setStoreSensitiveContent(true)
        val out2 = useCase(msg(otp, ts = 99)) as ProcessingOutcome.Processed
        assertEquals(otp, messages.stored.values.first { it.first == out2.recordId }.second.body)
    }

    @Test
    fun `content storage can be disabled`() = runTest {
        settings.setStoreMessageContent(false)
        useCase(msg(promo))
        assertNull(messages.stored.values.first().second.body)
    }

    @Test
    fun `blocked sender dismisses and allowed sender keeps`() = runTest {
        val manage = ManageSenderListsUseCase(senders)
        manage.add(SenderListType.BLOCKED, "3000999")
        val blocked = useCase(msg("سلام", sender = "3000999")) as ProcessingOutcome.Processed
        assertTrue(blocked.dismiss)
        manage.add(SenderListType.ALLOWED, "3000999")
        assertFalse("3000999" in senders.blocked)
        val allowed = useCase(msg(promo, sender = "3000999", ts = 7)) as ProcessingOutcome.Processed
        assertFalse(allowed.dismiss)
    }

    @Test
    fun `lab analysis never writes data`() = runTest {
        val lab = AnalyzeLabMessageUseCase(engine, settings, rules, senders)
        val r = lab("3000123", promo, Sensitivity.CONSERVATIVE)
        assertEquals(Sensitivity.CONSERVATIVE, r.sensitivity)
        assertTrue(messages.stored.isEmpty())
        assertEquals(0, senders.recordCalls)
        assertEquals(Sensitivity.BALANCED, settings.current().sensitivity)
    }

    @Test
    fun `feedback updates record and reputation once`() = runTest {
        val out = useCase(msg(promo)) as ProcessingOutcome.Processed
        val feedback = SubmitFeedbackUseCase(messages, senders, settings, time)
        feedback(out.recordId, FeedbackType.NOT_PROMOTIONAL)
        feedback(out.recordId, FeedbackType.NOT_PROMOTIONAL)
        assertEquals(FeedbackType.NOT_PROMOTIONAL, messages.feedback[out.recordId])
        assertEquals(1, senders.stats["3000123"]?.userConfirmedNormal)
    }

    @Test
    fun `retention deletes old history once per day`() = runTest {
        useCase(msg(promo))
        time.now += 100L * 86_400_000L
        val retention = ApplyRetentionPolicyUseCase(settings, messages, time)
        assertEquals(1, retention())
        assertEquals(0, retention())
    }
}
