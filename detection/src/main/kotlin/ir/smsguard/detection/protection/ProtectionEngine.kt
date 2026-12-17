package ir.smsguard.detection.protection

import ir.smsguard.detection.model.ProtectionCategory
import ir.smsguard.detection.model.ProtectionMatch
import ir.smsguard.detection.normalization.NormalizedMessage
import ir.smsguard.detection.reputation.SenderIdentity
import ir.smsguard.detection.reputation.SenderType
import ir.smsguard.detection.rules.PatternBuilder.END
import ir.smsguard.detection.rules.PatternBuilder.START

/**
 * Detects essential messages that must never be dismissed. This layer runs before promotional scoring
 * and its decision cannot be overridden by sensitivity, custom rules or sender reputation.
 *
 * Detection is contextual: generic words such as «بانک», «کد», «خرید», «پرداخت», «اعتبار» or «سفارش»
 * never protect a message on their own. Each pattern requires a transactional structure, for example a
 * verification keyword together with a numeric code, or an account operation together with a verb in the
 * past tense ("واریز شد").
 */
class ProtectionEngine {

    private class Pattern(val category: ProtectionCategory, val regexes: List<Regex>, val requires: Regex? = null)

    private val code = "(?<![\\d])\\d{4,8}(?![\\d])"

    private val patterns: List<Pattern> = listOf(
        Pattern(
            ProtectionCategory.ONE_TIME_PASSWORD,
            listOf(
                Regex("${START}(?:رمز|کد|پین)\\s?(?:یکبار|یک\\sبار)\\s?(?:مصرف|استفاده)"),
                Regex("${START}(?:رمز|کد)\\s(?:پویا|دوم|عبور\\sیکبار|امنیتی|احراز\\sهویت|اعتبارسنجی)"),
                Regex("${START}کد\\s(?:ورود|تایید|تائید|فعال\\s?سازی|فعالسازی|شناسایی|تصدیق|بازیابی)"),
                Regex("${START}رمز\\s(?:ورود|عبور\\sموقت)"),
                Regex("${START}(?:otp|one\\stime\\s(?:password|code)|verification\\scode|login\\scode|security\\scode|your\\scode\\sis|passcode)$END"),
            ),
            requires = Regex(code),
        ),
        Pattern(
            ProtectionCategory.BANKING_TRANSACTION,
            listOf(
                Regex("${START}مبلغ\\s\\d[\\d.]*\\s?(?:هزار\\s|میلیون\\s)?(?:ریال|تومان|تومن)?\\s?(?:\\S+\\s){0,8}?(?:واریز|برداشت|کسر|انتقال|منتقل)\\s?(?:شد|گردید|یافت)"),
                Regex("${START}(?:واریز|برداشت|انتقال)\\s?(?:مبلغ\\s)?[+-]?\\s?\\d[\\d.]*"),
                Regex("${START}(?:مانده|موجودی)(?:\\sحساب)?\\s?[+-]?\\d"),
                Regex("${START}(?:حساب|کارت)\\s?(?:شما\\s)?(?:\\S+\\s){0,4}?(?:واریز|برداشت|کسر|شارژ)\\s?(?:شد|گردید)"),
                Regex("${START}(?:به|از)\\sحساب\\s(?:شما\\s)?(?:\\S+\\s){0,3}?(?:واریز|برداشت|منتقل|کسر)\\s(?:شد|گردید)"),
                Regex("${START}(?:withdrawal|deposit|balance)$END\\s?:?\\s?\\d"),
            ),
        ),
        Pattern(
            ProtectionCategory.PAYMENT_CONFIRMATION,
            listOf(
                Regex("${START}(?:پرداخت|تراکنش|خرید)\\s(?:شما\\s)?(?:\\S+\\s){0,2}?(?:با\\s)?موفق(?:یت)?\\s?(?:انجام|ثبت)?\\s?(?:شد|گردید)?$END"),
                Regex("${START}(?:پرداخت|تراکنش)\\sموفق$END"),
                Regex("${START}رسید\\s(?:پرداخت|تراکنش)"),
                Regex("${START}(?:قبض|بدهی)\\s(?:\\S+\\s){0,3}?پرداخت\\s(?:شد|گردید)"),
            ),
        ),
        Pattern(
            ProtectionCategory.SECURITY_ALERT,
            listOf(
                Regex("${START}ورود\\s(?:جدید|موفق|ناموفق|مشکوک)\\s(?:به\\s)?(?:حساب|پنل|برنامه|اپلیکیشن)"),
                Regex("${START}(?:تغییر|بازنشانی)\\s(?:رمز|گذرواژه)"),
                Regex("${START}(?:فعالیت|تلاش)\\s(?:مشکوک|ناموفق)"),
                Regex("${START}دستگاه\\sجدید\\s(?:\\S+\\s){0,3}?(?:وارد|متصل)"),
                Regex("${START}(?:new\\s(?:login|sign\\s?in)|password\\s(?:changed|reset)|suspicious\\sactivity)$END"),
            ),
        ),
        Pattern(
            ProtectionCategory.EMERGENCY,
            listOf(
                Regex("${START}(?:هشدار|اخطار|اطلاعیه)\\s(?:\\S+\\s){0,2}?(?:سیل|زلزله|طوفان|اتش\\s?سوزی|اضطراری|سونامی|گرد\\sو\\sخاک|الودگی\\sهوا|اب\\sو\\sهوا|هواشناسی)"),
                Regex("${START}(?:مدیریت\\sبحران|هلال\\sاحمر|اورژانس|پدافند\\sغیرعامل)$END"),
                Regex("${START}(?:emergency\\salert|evacuat)"),
            ),
        ),
        Pattern(
            ProtectionCategory.DELIVERY_TRACKING,
            listOf(
                Regex("${START}(?:بسته|مرسوله|محموله)\\s(?:پستی\\s)?(?:شما|تان)\\s(?:\\S+\\s){0,6}?(?:تحویل|ارسال|توزیع|اماده|پست)\\s?(?:داده\\s)?(?:شد|گردید|می\\sشود|است)"),
                Regex("${START}(?:کد|شماره)\\s(?:رهگیری|پیگیری|مرسوله)\\s(?:مرسوله\\s|بسته\\s)?\\d{4,}"),
                Regex("${START}(?:پیک|راننده|مامور\\sپست)\\s(?:\\S+\\s){0,3}?(?:در\\sراه|رسید|نزدیک)"),
            ),
        ),
        Pattern(
            ProtectionCategory.ORDER_STATUS,
            listOf(
                Regex("${START}سفارش\\s?(?:شما|تان|ت)?\\s(?:\\S+\\s){0,6}?(?:ثبت|ارسال|تحویل|لغو|اماده|پردازش|تایید|تائید|دریافت|بسته\\sبندی|مرجوع)\\s?(?:شد|گردید|است|می\\sشود)$END"),
                Regex("${START}وضعیت\\s(?:سفارش|درخواست|مرسوله)"),
                Regex("${START}(?:شماره|کد)\\sسفارش\\s(?:شما\\s)?\\d{4,}"),
                Regex("${START}(?:بلیت|بلیط|رزرو|اقامت|پرواز)\\s(?:شما\\s)?(?:\\S+\\s){0,4}?(?:صادر|ثبت|تایید|لغو)\\s(?:شد|گردید)"),
            ),
        ),
        Pattern(
            ProtectionCategory.MEDICAL_APPOINTMENT,
            listOf(
                Regex("${START}(?:وقت|نوبت)\\s(?:\\S+\\s)?(?:معاینه|ویزیت|دکتر|پزشک|دندانپزشکی|ازمایش|سونوگرافی|رادیولوژی|ملاقات|مشاوره|فیزیوتراپی|واکسن|درمان)"),
                Regex("${START}(?:نوبت|وقت)\\s(?:شما|تان)\\s(?:\\S+\\s){0,4}?(?:ثبت|رزرو|تایید|لغو)\\s(?:شد|گردید)"),
                Regex("${START}(?:جواب|نتیجه)\\s(?:ازمایش|ازمایشات|سونوگرافی)"),
                Regex("${START}(?:وقت|نوبت)\\s(?:شما|تان)\\s(?:\\S+\\s){0,2}?(?:فردا|امروز|ساعت|روز)"),
            ),
        ),
        Pattern(
            ProtectionCategory.GOVERNMENT_SERVICE,
            listOf(
                Regex("${START}(?:ابلاغیه|ابلاغ\\sالکترونیک|سامانه\\sثنا|قوه\\sقضاییه|دادگاه|دادسرا|شورای\\sحل\\sاختلاف|دولت\\sمن|ثبت\\sاحوال|سازمان\\sامور\\sمالیاتی|تامین\\sاجتماعی|نظام\\sوظیفه|پلیس\\s\\+?10|راهور|خلافی)$END"),
                Regex("${START}(?:یارانه|کالابرگ)\\s(?:\\S+\\s){0,4}?(?:واریز|شارژ|اعتبار)"),
            ),
        ),
        Pattern(
            ProtectionCategory.BILL_PAYMENT,
            listOf(
                Regex("${START}شناسه\\s(?:قبض|پرداخت)\\s?\\d"),
                Regex("${START}(?:مهلت|موعد)\\sپرداخت\\s(?:قبض|قسط|اقساط|بدهی)"),
                Regex("${START}(?:قسط|اقساط)\\s(?:\\S+\\s){0,3}?(?:سررسید|معوق|پرداخت\\sنشده)"),
            ),
        ),
    )

    /**
     * Returns the strongest matching protection category, or null.
     * @param essentialProtection when false only high confidence categories (OTP, banking, payment,
     *   security alerts, emergencies) are applied; those can never be disabled.
     */
    fun evaluate(message: NormalizedMessage, sender: String?, essentialProtection: Boolean, hasStrongPromoSignals: Boolean): ProtectionMatch? {
        val text = message.matching
        for (p in patterns) {
            if (!essentialProtection && !p.category.highConfidence) continue
            if (p.requires != null && !p.requires.containsMatchIn(text)) continue
            for (r in p.regexes) {
                val m = r.find(text) ?: continue
                return ProtectionMatch(p.category, m.value.trim())
            }
        }
        if (essentialProtection && !hasStrongPromoSignals && SenderIdentity.classify(sender) == SenderType.PERSONAL_MOBILE) {
            return ProtectionMatch(ProtectionCategory.PERSONAL_MESSAGE, null)
        }
        return null
    }
}
