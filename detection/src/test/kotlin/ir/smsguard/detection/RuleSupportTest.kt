package ir.smsguard.detection

import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.model.SenderReputationStats
import ir.smsguard.detection.reputation.ReputationCalculator
import ir.smsguard.detection.reputation.SenderIdentity
import ir.smsguard.detection.reputation.SenderType
import ir.smsguard.detection.rules.BuiltInOverrideDto
import ir.smsguard.detection.rules.BuiltInRules
import ir.smsguard.detection.rules.CustomRule
import ir.smsguard.detection.rules.CustomRuleType
import ir.smsguard.detection.rules.RegexSafety
import ir.smsguard.detection.rules.RuleExport
import ir.smsguard.detection.rules.RuleTransfer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RuleSupportTest {
    @Test
    fun `regex validation rejects dangerous patterns`() {
        assertIs<RegexSafety.Validation.Invalid>(RegexSafety.validate("(a+)+"))
        assertIs<RegexSafety.Validation.Invalid>(RegexSafety.validate("(\\w*)*x"))
        assertIs<RegexSafety.Validation.Invalid>(RegexSafety.validate("(a)\\1"))
        assertIs<RegexSafety.Validation.Invalid>(RegexSafety.validate("[unclosed"))
        assertIs<RegexSafety.Validation.Invalid>(RegexSafety.validate("a".repeat(300)))
        assertIs<RegexSafety.Validation.Invalid>(RegexSafety.validate(".*"))
        assertIs<RegexSafety.Validation.Invalid>(RegexSafety.validate(""))
        assertEquals(RegexSafety.Validation.Valid, RegexSafety.validate("وام\\s?\\d+"))
    }

    @Test
    fun `rules export and import round trip with validation`() {
        val export = RuleExport(
            builtInOverrides = listOf(BuiltInOverrideDto("discount", false, 10), BuiltInOverrideDto("unknown_rule", true, 10)),
            customRules = listOf(
                CustomRule("1", "ok", CustomRuleType.PHRASE, "بیمه عمر", 30),
                CustomRule("2", "bad regex", CustomRuleType.REGEX, "(a+)+", 30),
                CustomRule("3", "bad weight", CustomRuleType.KEYWORD, "x", 500),
                CustomRule("4", "bad group", CustomRuleType.KEYWORD, "x", 5, group = RuleGroup.SENDER_REPUTATION),
            ),
        )
        val json = RuleTransfer.export(export)
        val result = RuleTransfer.import(json)
        assertIs<RuleTransfer.ImportResult.Success>(result)
        assertEquals(1, result.data.customRules.size)
        assertEquals(1, result.data.builtInOverrides.size)
        assertEquals(4, result.rejectedRules)
    }

    @Test
    fun `malformed import files are rejected`() {
        assertIs<RuleTransfer.ImportResult.Failure>(RuleTransfer.import("not json"))
        assertIs<RuleTransfer.ImportResult.Failure>(RuleTransfer.import("{\"format\":\"other\"}"))
        assertIs<RuleTransfer.ImportResult.Failure>(RuleTransfer.import("x".repeat(RuleTransfer.MAX_FILE_CHARS + 1)))
    }

    @Test
    fun `sender identity normalisation`() {
        assertEquals("09121234567", SenderIdentity.normalize("+98 912 123 4567"))
        assertEquals("09121234567", SenderIdentity.normalize("۰۹۱۲۱۲۳۴۵۶۷"))
        assertEquals("09121234567", SenderIdentity.normalize("00989121234567"))
        assertEquals("3000123", SenderIdentity.normalize("3000123"))
        assertEquals("digikala", SenderIdentity.normalize(" DigiKala "))
        assertEquals(SenderType.PERSONAL_MOBILE, SenderIdentity.classify("+989121234567"))
        assertEquals(SenderType.SERVICE_NUMBER, SenderIdentity.classify("50001234"))
        assertEquals(SenderType.ALPHANUMERIC, SenderIdentity.classify("Bank"))
        assertEquals(SenderType.UNKNOWN, SenderIdentity.classify(null))
    }

    @Test
    fun `reputation requires minimum samples and respects feedback`() {
        assertEquals(0, ReputationCalculator.contribution(SenderReputationStats(totalMessages = 4, promotionalCount = 4)))
        assertEquals(20, ReputationCalculator.contribution(SenderReputationStats(totalMessages = 10, promotionalCount = 10)))
        val corrected = SenderReputationStats(totalMessages = 10, promotionalCount = 10, userConfirmedNormal = 1)
        assertTrue(ReputationCalculator.contribution(corrected) <= ReputationCalculator.CORRECTED_SENDER_CAP)
        assertFalse(ReputationCalculator.isAutoPromotional(corrected))
        assertTrue(ReputationCalculator.isAutoPromotional(SenderReputationStats(totalMessages = 10, promotionalCount = 9, normalCount = 1)))
        assertFalse(ReputationCalculator.isAutoPromotional(SenderReputationStats(totalMessages = 10, promotionalCount = 5, normalCount = 5)))
        // Feedback counts immediately even before minimum samples
        assertTrue(ReputationCalculator.contribution(SenderReputationStats(totalMessages = 1, userConfirmedPromotional = 1)) > 0)
        // Without learning, feedback is ignored
        assertEquals(0, ReputationCalculator.contribution(SenderReputationStats(totalMessages = 1, userConfirmedPromotional = 1), learnFromFeedback = false))
    }

    @Test
    fun `short link heuristic is generic`() {
        assertTrue(BuiltInRules.isShortened("bit.ly/abc"))
        assertTrue(BuiltInRules.isShortened("xy.me/Ab3dE"))
        assertFalse(BuiltInRules.isShortened("ZILAN.ir"))
        assertFalse(BuiltInRules.isShortened("www.bankmellat.ir/services"))
        assertFalse(BuiltInRules.isShortened("my.gov.ir"))
    }

    @Test
    fun `built-in rule ids are unique and valid resource names`() {
        val ids = BuiltInRules.all.map { it.id } + BuiltInRules.combinations.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        ids.forEach { assertTrue(it.matches(Regex("[a-z][a-z0-9_]*")), it) }
    }
}
