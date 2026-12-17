package ir.smsguard.detection

import ir.smsguard.detection.classification.SpamDetectionEngine
import ir.smsguard.detection.model.DecisionReason
import ir.smsguard.detection.model.DetectionAction
import ir.smsguard.detection.model.DetectionConfig
import ir.smsguard.detection.model.DetectionInput
import ir.smsguard.detection.model.MatchKind
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.ProtectionCategory
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.model.RuleOverride
import ir.smsguard.detection.model.SenderListStatus
import ir.smsguard.detection.model.SenderReputationStats
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.detection.rules.CustomRule
import ir.smsguard.detection.rules.CustomRuleType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DetectionEngineTest {
    private val engine = SpamDetectionEngine()
    private val balanced = DetectionConfig(sensitivity = Sensitivity.BALANCED)

    private fun analyze(body: String?, sender: String? = "3000123456", config: DetectionConfig = balanced) =
        engine.analyze(DetectionInput(sender, body), config)

    @Test
    fun `all real promotional samples are promotional under balanced sensitivity`() {
        TestSamples.promotional.forEachIndexed { i, sample ->
            val r = analyze(sample)
            assertEquals(MessageClassification.PROMOTIONAL, r.classification, "sample ${i + 1}: $r")
            assertEquals(DetectionAction.DISMISS, r.recommendedAction, "sample ${i + 1}")
            assertTrue(r.finalScore in 70..100, "sample ${i + 1} score ${r.finalScore}")
        }
    }

    @Test
    fun `sample 4 is detected without an opt-out instruction`() {
        val r = analyze(TestSamples.promotional[3])
        assertTrue(r.matchedRules.none { it.group == RuleGroup.OPT_OUT })
        assertEquals(MessageClassification.PROMOTIONAL, r.classification)
        assertTrue(r.matchedRules.any { it.ruleId == "lottery" })
        assertTrue(r.matchedRules.any { it.ruleId == "shortened_link" })
    }

    @Test
    fun `legitimate messages are never dismissed at any sensitivity`() {
        for (sensitivity in Sensitivity.entries) {
            TestSamples.legitimate.forEach { msg ->
                val r = analyze(msg, config = DetectionConfig(sensitivity = sensitivity))
                assertEquals(DetectionAction.KEEP, r.recommendedAction, "$sensitivity: $msg -> $r")
                assertNotEquals(MessageClassification.PROMOTIONAL, r.classification, "$sensitivity: $msg")
            }
        }
    }

    @Test
    fun `essential messages are classified as protected with the right category`() {
        val expectations = mapOf(
            "کد ورود شما به دیجی‌کالا ۱۲۳۴۵۶ است." to ProtectionCategory.ONE_TIME_PASSWORD,
            "رمز یکبار مصرف خرید اینترنتی: ۱۲۳۴۵۶" to ProtectionCategory.ONE_TIME_PASSWORD,
            "مبلغ ۵۰۰,۰۰۰ تومان به حساب شما واریز شد." to ProtectionCategory.BANKING_TRANSACTION,
            "سفارش شما با موفقیت ثبت شد." to ProtectionCategory.ORDER_STATUS,
            "سفارش شما لغو شد." to ProtectionCategory.ORDER_STATUS,
            "بسته شما تحویل داده شد. شماره پیگیری: ۱۲۳۴۵" to ProtectionCategory.DELIVERY_TRACKING,
            "وقت معاینه شما فردا ساعت ۱۰ صبح است." to ProtectionCategory.MEDICAL_APPOINTMENT,
            "برای مشاهده وضعیت سفارش به پیوند زیر مراجعه کنید." to ProtectionCategory.ORDER_STATUS,
            "برداشت: ۲,۵۰۰,۰۰۰\nمانده: ۱۲,۰۰۰,۰۰۰\nبانک ملت" to ProtectionCategory.BANKING_TRANSACTION,
            "پرداخت شما با موفقیت انجام شد." to ProtectionCategory.PAYMENT_CONFIRMATION,
            "ورود جدید به حساب کاربری شما ثبت شد." to ProtectionCategory.SECURITY_ALERT,
            "Your verification code is 482913" to ProtectionCategory.ONE_TIME_PASSWORD,
        )
        expectations.forEach { (msg, category) ->
            val r = analyze(msg)
            assertEquals(MessageClassification.PROTECTED, r.classification, msg)
            assertEquals(category, r.protection?.category, msg)
            assertEquals(category.id, r.protectedReason)
        }
    }

    @Test
    fun `generic words alone do not protect a message`() {
        listOf("بانک", "کد", "خرید", "پرداخت", "اعتبار", "سفارش").forEach { word ->
            val r = analyze("$word ویژه برای شما")
            assertNotEquals(MessageClassification.PROTECTED, r.classification, word)
        }
    }

    @Test
    fun `login code is protected but a discount code is promotional evidence`() {
        assertEquals(MessageClassification.PROTECTED, analyze("کد ورود شما به دیجی‌کالا ۱۲۳۴۵۶ است.").classification)
        val discount = analyze("کد تخفیف خرید از دیجی‌کالا: YT4C")
        assertNotEquals(MessageClassification.PROTECTED, discount.classification)
        assertEquals(MessageClassification.SUSPICIOUS, discount.classification, "score ${discount.finalScore}")
        assertEquals(DetectionAction.KEEP, discount.recommendedAction)
        val withMore = analyze("کد تخفیف خرید از دیجی‌کالا: YT4C\nتا امشب ۲۰٪ تخفیف\ndgka.me/AbC12")
        assertEquals(MessageClassification.PROMOTIONAL, withMore.classification)
    }

    @Test
    fun `protection wins over promotional evidence`() {
        val r = analyze("کد تایید شما ۴۵۶۷۸۹\n۲۰٪ تخفیف ویژه فقط امروز\nلغو۱۱")
        assertEquals(MessageClassification.PROTECTED, r.classification)
        assertEquals(DetectionAction.KEEP, r.recommendedAction)
        assertTrue(r.finalScore > 70, "score is still computed for transparency")
    }

    @Test
    fun `custom rules cannot bypass protection`() {
        val config = balanced.copy(customRules = listOf(CustomRule("1", "همه", CustomRuleType.KEYWORD, "کد", 100)))
        val r = analyze("کد ورود شما ۱۲۳۴۵۶", config = config)
        assertEquals(MessageClassification.PROTECTED, r.classification)
    }

    @Test
    fun `blocked sender cannot bypass high confidence protection`() {
        val r = analyze("رمز یکبار مصرف: ۹۸۷۶۵۴", config = balanced.copy(senderListStatus = SenderListStatus.BLOCKED))
        assertEquals(MessageClassification.PROTECTED, r.classification)
    }

    @Test
    fun `the word cancel alone is not an opt-out instruction`() {
        listOf("سفارش شما لغو شد.", "پرواز امروز لغو شد", "جلسه فردا لغو است", "درخواست لغو عضویت شما انجام شد").forEach {
            val r = analyze(it)
            assertTrue(r.matchedRules.none { m -> m.group == RuleGroup.OPT_OUT }, it)
        }
    }

    @Test
    fun `opt-out phrases are recognised as instructions`() {
        listOf(
            "تخفیف ویژه\nلغو۱۱",
            "تخفیف ویژه\nجهت لغو عضویت ۱۱ را ارسال کنید",
            "تخفیف ویژه\nارسال 11 جهت لغو",
            "تخفیف ویژه\nلغو ارسال: 5",
            "تخفیف ویژه ل غ و ۱۱",
            "تخفیف ویژه لـغـو11",
        ).forEach {
            val r = analyze(it)
            assertTrue(r.matchedRules.any { m -> m.group == RuleGroup.OPT_OUT && !m.suppressed }, it)
        }
    }

    @Test
    fun `messages without opt-out but with multiple indicators are promotional`() {
        val r = analyze("جشنواره فروش پاییزه! تا ۵۰٪ تخفیف شگفت‌انگیز فقط امروز\nمشاهده و خرید: shop.ir/aB3dE")
        assertEquals(MessageClassification.PROMOTIONAL, r.classification)
    }

    @Test
    fun `single weak signal is safe`() {
        val r = analyze("تخفیف")
        assertEquals(MessageClassification.SAFE, r.classification)
        assertEquals(25, r.finalScore)
    }

    @Test
    fun `aggressive sensitivity needs at least two distinct evidence groups`() {
        val aggressive = DetectionConfig(sensitivity = Sensitivity.AGGRESSIVE)
        val oneGroup = analyze("تخفیف شگفت انگیز", config = aggressive)
        assertEquals(35, oneGroup.finalScore)
        assertEquals(MessageClassification.SUSPICIOUS, oneGroup.classification)
        assertEquals(DecisionReason.INSUFFICIENT_EVIDENCE, oneGroup.decisionReason)
        val twoGroups = analyze("تخفیف ویژه فقط امروز", config = aggressive)
        assertEquals(MessageClassification.PROMOTIONAL, twoGroups.classification)
    }

    @Test
    fun `sensitivity thresholds change the outcome monotonically`() {
        val msg = "حراج زمستانه با ۳۰٪ تخفیف\nshop.ir/aB3dE"
        val results = Sensitivity.entries.associateWith { analyze(msg, config = DetectionConfig(sensitivity = it)) }
        val score = results.getValue(Sensitivity.BALANCED).finalScore
        results.forEach { (s, r) ->
            assertEquals(score, r.finalScore)
            assertEquals(r.finalScore >= s.threshold, r.classification == MessageClassification.PROMOTIONAL, "$s $score")
        }
    }

    @Test
    fun `scores are clamped to 0-100 while raw score may exceed`() {
        val r = analyze(TestSamples.promotional[5])
        assertEquals(100, r.finalScore)
        assertTrue(r.rawScore >= 100)
        val negative = analyze("سلام", config = balanced.copy(customRules = listOf(CustomRule("n", "neg", CustomRuleType.KEYWORD, "سلام", -50))))
        assertEquals(0, negative.finalScore)
    }

    @Test
    fun `group limits prevent overlapping rules from inflating the score`() {
        val r = analyze("تخفیف تخفیف ۲۰٪ تخفیف تخفیف شگفت انگیز کد تخفیف")
        val discount = r.groupContributions.first { it.group == RuleGroup.DISCOUNT }
        assertEquals(50, discount.applied)
        assertTrue(discount.limited)
    }

    @Test
    fun `contained evidence is suppressed and combination needs distinct evidence`() {
        val r = analyze("کد تخفیف")
        assertTrue(r.matchedRules.first { it.ruleId == "discount" }.suppressed)
        assertTrue(r.matchedRules.none { it.ruleId == "combo_discount_code" })
        val r2 = analyze("۲۰٪ تخفیف با کد: AB12")
        assertTrue(r2.matchedRules.any { it.ruleId == "combo_discount_code" })
    }

    @Test
    fun `empty or redacted content is unknown and kept`() {
        listOf<String?>(null, "", "   ").forEach {
            val r = analyze(it)
            assertEquals(MessageClassification.UNKNOWN, r.classification)
            assertEquals(DetectionAction.KEEP, r.recommendedAction)
        }
        val redacted = engine.analyze(DetectionInput("3000", TestSamples.promotional[0], isRedacted = true))
        assertEquals(MessageClassification.UNKNOWN, redacted.classification)
        assertEquals(DecisionReason.CONTENT_UNAVAILABLE, redacted.decisionReason)
    }

    @Test
    fun `missing sender information still works`() {
        val r = analyze(TestSamples.promotional[0], sender = null)
        assertEquals(MessageClassification.PROMOTIONAL, r.classification)
    }

    @Test
    fun `personal mobile messages without promotional signals are protected`() {
        val r = analyze("سلام، امروز برای خرید میریم؟", sender = "+989121234567")
        assertEquals(MessageClassification.PROTECTED, r.classification)
        assertEquals(ProtectionCategory.PERSONAL_MESSAGE, r.protection?.category)
        val spam = analyze(TestSamples.promotional[0], sender = "09121234567")
        assertEquals(MessageClassification.PROMOTIONAL, spam.classification)
    }

    @Test
    fun `allowlist and blocklist`() {
        val allowed = analyze(TestSamples.promotional[0], config = balanced.copy(senderListStatus = SenderListStatus.ALLOWED))
        assertEquals(MessageClassification.SAFE, allowed.classification)
        assertEquals(DecisionReason.ALLOWLISTED_SENDER, allowed.decisionReason)
        val blocked = analyze("سلام وقت بخیر", config = balanced.copy(senderListStatus = SenderListStatus.BLOCKED))
        assertEquals(MessageClassification.PROMOTIONAL, blocked.classification)
        assertTrue(blocked.matchedRules.any { it.kind == MatchKind.SENDER_LIST })
    }

    @Test
    fun `custom keyword phrase and regex rules`() {
        val config = balanced.copy(
            customRules = listOf(
                CustomRule("k", "keyword", CustomRuleType.KEYWORD, "بیمه عمر", 40),
                CustomRule("p", "phrase", CustomRuleType.PHRASE, "مشاوره رایگان", 40),
                CustomRule("r", "regex", CustomRuleType.REGEX, "وام\\s?\\d+\\s?میلیون", 40, enabled = true),
            ),
        )
        val r = analyze("بیمه‌عمر با مشاوره‌رایگان و وام ۵۰ میلیونی", config = config)
        assertEquals(3, r.matchedRules.count { it.kind == MatchKind.CUSTOM_RULE })
        assertEquals(MessageClassification.PROMOTIONAL, r.classification)
        val disabled = analyze("بیمه عمر", config = config.copy(customRules = config.customRules.map { it.copy(enabled = false) }))
        assertEquals(0, disabled.finalScore)
    }

    @Test
    fun `invalid custom regex is ignored safely`() {
        val config = balanced.copy(customRules = listOf(CustomRule("bad", "bad", CustomRuleType.REGEX, "(a+)+$", 100)))
        val r = analyze("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa!", config = config)
        assertEquals(MessageClassification.SAFE, r.classification)
    }

    @Test
    fun `built-in rule overrides and category toggles`() {
        val sample = TestSamples.promotional[6]
        val noOptOut = analyze(sample, config = balanced.copy(optOutDetectionEnabled = false))
        assertTrue(noOptOut.matchedRules.none { it.group == RuleGroup.OPT_OUT })
        val disabledRule = analyze(sample, config = balanced.copy(ruleOverrides = mapOf("optout_code" to RuleOverride("optout_code", false, 80))))
        assertTrue(disabledRule.matchedRules.none { it.ruleId == "optout_code" })
        val reweighted = analyze("تخفیف", config = balanced.copy(ruleOverrides = mapOf("discount" to RuleOverride("discount", true, 40))))
        assertEquals(40, reweighted.finalScore)
        val noLinks = analyze(sample, config = balanced.copy(linkDetectionEnabled = false))
        assertTrue(noLinks.matchedRules.none { it.group == RuleGroup.URL })
    }

    @Test
    fun `sender reputation is bounded and requires content evidence`() {
        val spammy = SenderReputationStats(totalMessages = 20, promotionalCount = 20)
        val config = balanced.copy(senderReputation = spammy)
        val neutral = analyze("سلام، جلسه فردا ساعت ۹ برگزار می‌شود.", config = config)
        assertEquals(0, neutral.senderReputationContribution)
        assertEquals(MessageClassification.SAFE, neutral.classification)
        val weak = analyze("تخفیف ویژه", config = config)
        assertEquals(20, weak.senderReputationContribution)
        val good = SenderReputationStats(totalMessages = 20, normalCount = 20)
        val lowered = analyze(TestSamples.promotional[3], config = balanced.copy(senderReputation = good))
        assertEquals(-20, lowered.senderReputationContribution)
    }

    @Test
    fun `mixed purpose senders keep essential messages protected`() {
        val mixed = SenderReputationStats(totalMessages = 50, promotionalCount = 45, protectedCount = 5)
        val config = balanced.copy(senderReputation = mixed)
        assertEquals(MessageClassification.PROTECTED, analyze("کد ورود شما به دیجی‌کالا ۱۲۳۴۵۶ است.", config = config).classification)
        assertEquals(MessageClassification.PROMOTIONAL, analyze(TestSamples.promotional[6], config = config).classification)
        assertTrue(analyze("تخفیف ویژه", config = config).senderReputationContribution <= 10)
    }

    @Test
    fun `reputation disabled has no effect`() {
        val r = analyze("تخفیف ویژه", config = balanced.copy(senderReputationEnabled = false, senderReputation = SenderReputationStats(20, 20)))
        assertEquals(0, r.senderReputationContribution)
        assertEquals(50, r.senderReputationScore)
    }

    @Test
    fun `essential protection toggle keeps high confidence categories`() {
        val config = balanced.copy(essentialProtectionEnabled = false)
        assertEquals(MessageClassification.PROTECTED, analyze("رمز یکبار مصرف: ۱۲۳۴۵۶", config = config).classification)
        assertNull(analyze("سفارش شما با موفقیت ثبت شد.", config = config).protection)
    }

    @Test
    fun `explanations contain matched rules and decision reason`() {
        val r = analyze(TestSamples.promotional[0])
        assertEquals(DecisionReason.SCORE_ABOVE_THRESHOLD, r.decisionReason)
        assertTrue(r.matchedRules.any { it.ruleId == "optout_code" && it.appliedWeight == 80 })
        assertTrue(r.matchedRules.any { it.kind == MatchKind.COMBINATION })
        assertFalse(r.groupContributions.isEmpty())
        assertTrue(r.contentAlonePromotional)
    }

    @Test
    fun `engine is deterministic and thread safe`() {
        val expected = TestSamples.promotional.map { analyze(it).finalScore }
        val threads = (1..8).map {
            Thread {
                repeat(50) { TestSamples.promotional.forEachIndexed { i, s -> check(analyze(s).finalScore == expected[i]) } }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }
    }
}
