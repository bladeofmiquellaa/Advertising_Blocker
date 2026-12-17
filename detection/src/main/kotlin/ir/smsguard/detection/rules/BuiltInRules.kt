package ir.smsguard.detection.rules

import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.normalization.NormalizedMessage
import ir.smsguard.detection.normalization.UrlExtractor
import ir.smsguard.detection.rules.PatternBuilder.END
import ir.smsguard.detection.rules.PatternBuilder.START
import ir.smsguard.detection.rules.PatternBuilder.phrases
import ir.smsguard.detection.rules.PatternBuilder.regex

/**
 * Built-in heuristic rules tuned for Iranian promotional SMS. Weights are initial heuristics and can be
 * changed by the user; they are not statistically calibrated.
 *
 * All regexes run on [NormalizedMessage.matching]: lowercase, ASCII digits, no punctuation, ZWNJ as space,
 * آ unified to ا and digits separated from Persian letters ("لغو11" -> "لغو 11").
 */
object BuiltInRules {

    // ---- Opt-out instructions -------------------------------------------------------------------------
    private val optOutCode = RuleDefinition(
        id = "optout_code",
        group = RuleGroup.OPT_OUT,
        defaultWeight = 80,
        description = "Advertising opt-out code such as لغو11 / لغو ۱۱ / ل غ و ۱۱ / ارسال 11 جهت لغو",
        matcher = RuleMatcher { msg ->
            val spans = ArrayList<MatchSpan>()
            spans += RegexMatcher(
                regex(
                    "${START}لغو\\s?(?:11|1|0)$END",
                    "${START}(?:ارسال|ارسل)\\s(?:عدد\\s)?(?:11|1)\\s(?:جهت|برای)\\sلغو",
                    "${START}(?:جهت|برای)\\sلغو(?:\\s(?:عضویت|ارسال|دریافت))?\\s(?:عدد\\s|کد\\s)?(?:11|1)\\s(?:را\\s)?(?:ارسال|بفرستید)",
                    "${START}(?:lghv|laghv|cancel|stop)\\s?11$END",
                ),
            ).find(msg)
            // A bare "لغو <digits>" is accepted only as the message suffix, where opt-out codes are placed.
            spans += RegexMatcher(regex("${START}لغو\\s?\\d{1,3}$"), tailChars = 12).find(msg)
            if (spans.isEmpty()) spans += RegexMatcher(regex("لغو11$"), MatchTarget.COMPACT, tailChars = 10).find(msg)
            spans
        },
    )

    private val optOutSend = RuleDefinition(
        id = "optout_send",
        group = RuleGroup.OPT_OUT,
        defaultWeight = 65,
        description = "«لغو ارسال» used as an unsubscribe instruction",
        matcher = optOutPhrase("ارسال"),
    )

    private val optOutMembership = RuleDefinition(
        id = "optout_membership",
        group = RuleGroup.OPT_OUT,
        defaultWeight = 65,
        description = "«لغو عضویت» used as an unsubscribe instruction",
        matcher = optOutPhrase("عضویت"),
    )

    /**
     * «لغو ارسال/عضویت» counts only when phrased as an instruction (جهت/برای ..., followed by a code or a
     * keyword to send) or when it ends the message. "درخواست لغو عضویت شما انجام شد" does not match.
     */
    private fun optOutPhrase(word: String) = RegexMatcher(
        regex(
            "${START}(?:جهت|برای)\\sلغو\\s?$word",
            "${START}لغو\\s?$word\\s?(?:پیامک\\s)?(?:عدد\\s|کد\\s)?(?:\\d{1,5}|[a-z]{1,6})\\s?(?:را\\s)?(?:ارسال|بفرستید|به\\s)",
            "${START}لغو\\s?$word(?:\\s(?:عدد|کد))?(?:\\s\\d{1,5})?$",
        ),
    )

    // ---- Discounts --------------------------------------------------------------------------------------
    private val percentDiscount = RuleDefinition(
        id = "percent_discount",
        group = RuleGroup.DISCOUNT,
        defaultWeight = 35,
        description = "Percentage discount: 20% تخفیف, تا ۲۰٪ تخفیف, ۲۰ درصد تخفیف",
        matcher = RegexMatcher(
            regex(
                "\\d{1,2}(?:\\+\\d{1,2})?\\s?(?:%|درصد)\\s?(?:\\S+\\s){0,2}?تخفیف",
                "تخفیف\\s(?:\\S+\\s){0,2}?(?:تا\\s)?\\d{1,2}\\s?(?:%|درصد)",
                "${START}تا\\s\\d{1,2}\\s?(?:%|درصد)",
                "\\d{1,2}\\+\\d{1,2}%",
            ),
        ),
    )

    private val discountWord = RuleDefinition(
        id = "discount",
        group = RuleGroup.DISCOUNT,
        defaultWeight = 25,
        description = "تخفیف / آف (off)",
        matcher = RegexMatcher(regex("تخفیف", "${START}(?:off|sale)$END", "${START}اف$END(?=\\s?\\d|\\s(?:ویژه|بزرگ))")),
    )

    private val amazingDiscount = RuleDefinition(
        id = "amazing_discount",
        group = RuleGroup.DISCOUNT,
        defaultWeight = 35,
        description = "تخفیف شگفت‌انگیز",
        matcher = RegexMatcher(phrases("تخفیف شگفت انگیز", "تخفیف ویژه", "تخفیف استثنایی", "تخفیف باورنکردنی", "تخفیف بزرگ")),
    )

    private val discountCodePhrase = RuleDefinition(
        id = "discount_code",
        group = RuleGroup.DISCOUNT,
        defaultWeight = 30,
        description = "کد تخفیف or a promotional code such as «کد: YT4C»",
        matcher = RegexMatcher(
            regex(
                PatternBuilder.phraseRegex("کد تخفیف"),
                // A short alphanumeric code (must contain a latin letter, so numeric OTPs never match)
                "${START}(?:کد|کوپن|code|coupon)\\s(?=[a-z0-9]{3,12}$END)(?=[a-z0-9]*[a-z])[a-z0-9]{3,12}$END",
                "${START}(?:کوپن|coupon)$END",
            ),
        ),
    )

    private val discountCodeValue = RuleDefinition(
        id = "discount_code_value",
        group = RuleGroup.DISCOUNT,
        defaultWeight = 20,
        description = "An alphanumeric code value (letters and digits) given after a discount/coupon keyword",
        matcher = RegexMatcher(
            regex("${START}(?:کد|کوپن|code|coupon)(?:\\s?تخفیف)?\\s(?:\\S+\\s){0,6}?(?=[a-z0-9]*[a-z])(?=[a-z0-9]*\\d)[a-z0-9]{4,12}$END"),
        ),
    )

    // ---- Commercial offers ------------------------------------------------------------------------------
    private val specialSale = RuleDefinition("special_sale", RuleGroup.COMMERCIAL_OFFER, 35, "فروش ویژه",
        RegexMatcher(phrases("فروش ویژه", "فروش فوق العاده", "فروش استثنایی", "بلک فرایدی", "black friday")))
    private val specialOffer = RuleDefinition("special_offer", RuleGroup.COMMERCIAL_OFFER, 30, "پیشنهاد ویژه",
        RegexMatcher(phrases("پیشنهاد ویژه", "پیشنهاد شگفت انگیز", "پیشنهاد استثنایی", "آفر ویژه")))
    private val exceptionalPrice = RuleDefinition("exceptional_price", RuleGroup.COMMERCIAL_OFFER, 30, "قیمت استثنایی",
        RegexMatcher(phrases("قیمت استثنایی", "قیمت ویژه", "قیمت باورنکردنی", "ارزان ترین قیمت", "قیمت های ویژه", "زیر قیمت")))
    private val promoPrice = RuleDefinition(
        id = "promo_price",
        group = RuleGroup.COMMERCIAL_OFFER,
        defaultWeight = 30,
        description = "Promotional price: «شده ۱,۰۰۰ تومن», «فقط ۹۹ هزار تومان», «از ۴۹۰ تومان»",
        matcher = RegexMatcher(
            regex(
                "${START}(?:شده|فقط|تنها|فقط با|با قیمت|به جای)\\s\\d[\\d.]*\\s?(?:هزار|میلیون|تومن|تومان|ت$END)\\s?(?:تومان|تومن)?",
                "${START}\\d[\\d.]*\\s?(?:هزار\\s)?(?:تومان|تومن)\\s(?:به جای|بجای)",
            ),
        ),
    )
    private val freeShipping = RuleDefinition("free_shipping", RuleGroup.COMMERCIAL_OFFER, 25, "ارسال رایگان",
        RegexMatcher(phrases("ارسال رایگان", "ارسال مجانی", "حمل رایگان", "free shipping", "free delivery")))
    private val cashPurchase = RuleDefinition("cash_purchase", RuleGroup.COMMERCIAL_OFFER, 20, "خرید نقدی / ویژه خرید",
        RegexMatcher(phrases("خرید نقدی", "ویژه خرید", "ویژه خریداران", "خرید حضوری و انلاین")))
    private val auction = RuleDefinition("clearance_sale", RuleGroup.COMMERCIAL_OFFER, 30, "حراج",
        RegexMatcher(regex("${START}حراج", "${START}(?:sale|clearance)$END")))
    private val festival = RuleDefinition("sales_festival", RuleGroup.COMMERCIAL_OFFER, 30, "جشنواره فروش",
        RegexMatcher(phrases("جشنواره فروش", "جشنواره خرید", "جشنواره تخفیف", "فستیوال", "حراجستان")))
    private val installment = RuleDefinition("installment_purchase", RuleGroup.COMMERCIAL_OFFER, 20, "خرید اقساطی",
        RegexMatcher(phrases("خرید اقساطی", "فروش اقساطی", "اقساط بدون ضامن", "خرید قسطی", "بدون پیش پرداخت")))
    private val commercialOccasion = RuleDefinition(
        id = "commercial_occasion",
        group = RuleGroup.COMMERCIAL_OFFER,
        defaultWeight = 20,
        description = "Commercial occasion: یلدا، نوروز، بلک فرایدی، روز پدر ...",
        matcher = RegexMatcher(
            regex("${START}(?:شب\\s)?یلدا", "${START}نوروز", "${START}روز\\s(?:پدر|مادر|زن|مرد|معلم|دختر)$END", "${START}ولنتاین", "${START}سپندارمذگان", "${START}عید(?:\\s(?:نوروز|فطر|قربان))?$END", "${START}black\\s?friday$END", "${START}حراج\\s?(?:پایان|اخر)\\sسال"),
        ),
    )
    private val onlineStore = RuleDefinition("online_store", RuleGroup.COMMERCIAL_OFFER, 15, "فروشگاه اینترنتی / سوپرمارکت آنلاین",
        RegexMatcher(phrases("فروشگاه اینترنتی", "فروشگاه انلاین", "سوپرمارکت", "هایپرمارکت", "مگامال", "مرکز خرید")))

    // ---- Purchase invitations ---------------------------------------------------------------------------
    private val viewAndBuy = RuleDefinition("view_and_buy", RuleGroup.PURCHASE_INVITATION, 25, "مشاهده و خرید",
        RegexMatcher(phrases("مشاهده و خرید", "مشاهده محصولات", "مشاهده و سفارش", "خرید انلاین", "خرید از سایت")))
    private val purchaseInvite = RuleDefinition(
        id = "purchase_invitation",
        group = RuleGroup.PURCHASE_INVITATION,
        defaultWeight = 25,
        description = "Invitation to buy: دعوت به خرید، همین حالا بخرید، کافیه ... بخری، سفارش دهید",
        matcher = RegexMatcher(
            regex(
                PatternBuilder.phraseRegex("دعوت به خرید"),
                "${START}(?:همین\\s?(?:حالا|الان|امروز)|هم اکنون)\\s(?:\\S+\\s){0,2}?(?:بخرید|بخر|سفارش|خرید)",
                "${START}کافیه\\s(?:\\S+\\s){0,6}?(?:بخری|بخرید|خرید کنی)",
                "${START}(?:بخرید|بخر|سفارش دهید|سفارش بده)$END",
                "${START}(?:خرید|سفارش)\\s(?:کنید|کن)$END",
                "${START}از\\s(?:\\S+\\s)?(?:بخرید|بخر)$END",
                "${START}(?:shop|buy)\\s?now$END",
            ),
        ),
    )

    // ---- Financial incentives ---------------------------------------------------------------------------
    private val purchaseCredit = RuleDefinition(
        id = "purchase_credit",
        group = RuleGroup.FINANCIAL_INCENTIVE,
        defaultWeight = 30,
        description = "اعتبار خرید / ۵۰۰ میلیون اعتبار / بن خرید",
        matcher = RegexMatcher(
            regex(
                PatternBuilder.phraseRegex("اعتبار خرید"),
                PatternBuilder.phraseRegex("اعتبار هدیه"),
                PatternBuilder.phraseRegex("بن خرید"),
                PatternBuilder.phraseRegex("کارت هدیه"),
                "\\d+\\s?(?:هزار|میلیون|میلیارد)\\s?(?:تومان\\s|تومن\\s)?اعتبار",
            ),
        ),
    )
    private val lottery = RuleDefinition("lottery", RuleGroup.FINANCIAL_INCENTIVE, 30, "قرعه‌کشی",
        RegexMatcher(regex(PatternBuilder.phraseRegex("قرعه کشی"), "${START}قرعه\\s?کشی", "${START}بخت\\s?ازمایی")))
    private val prize = RuleDefinition("prize", RuleGroup.FINANCIAL_INCENTIVE, 20, "جایزه / برنده شوید",
        RegexMatcher(regex("${START}جایز(?:ه|ه ها)$END", "${START}جوایز", "${START}برنده\\s(?:شوید|شو|بشی|باشید|شدن)")))
    private val prizeRain = RuleDefinition("prize_rain", RuleGroup.FINANCIAL_INCENTIVE, 25, "جایزه‌باران / جایزه‌بارون",
        RegexMatcher(phrases("جایزه باران", "جایزه بارون", "جایزه بارون", "هدیه باران", "هدیه بارون")))
    private val purchaseGift = RuleDefinition("purchase_gift", RuleGroup.FINANCIAL_INCENTIVE, 25, "هدیه خرید",
        RegexMatcher(
            regex(
                PatternBuilder.phraseRegex("هدیه خرید"),
                "خرید\\s(?:\\S+\\s){0,3}?هدیه",
                "هدیه\\s(?:\\S+\\s){0,2}?(?:با|برای|به ازای)\\s(?:هر\\s)?خرید",
                "${START}(?:\\d+\\s?)?(?:ت|تومان|تومن|هزار)\\s?\\d+\\s?هدیه",
            ),
        ))
    private val giftWord = RuleDefinition("gift", RuleGroup.FINANCIAL_INCENTIVE, 10, "هدیه",
        RegexMatcher(regex("${START}هدیه$END", "${START}کادو$END", "${START}رایگان$END")))
    private val cashback = RuleDefinition("cashback", RuleGroup.FINANCIAL_INCENTIVE, 25, "بازگشت وجه / کش‌بک",
        RegexMatcher(phrases("کش بک", "بازگشت وجه", "cashback", "امتیاز خرید", "سود خرید")))

    // ---- Deadlines --------------------------------------------------------------------------------------
    private val onlyToday = RuleDefinition("only_today", RuleGroup.PROMOTIONAL_DEADLINE, 25, "فقط امروز",
        RegexMatcher(phrases("فقط امروز", "تنها امروز", "فقط تا امروز", "فقط تا فردا", "فقط امشب")))
    private val untilTonight = RuleDefinition("until_tonight", RuleGroup.PROMOTIONAL_DEADLINE, 20, "تا امشب",
        RegexMatcher(regex("${START}تا\\s?(?:امشب|اخر شب|پایان امشب|نیمه شب)$END")))
    private val limitedTime = RuleDefinition("limited_time", RuleGroup.PROMOTIONAL_DEADLINE, 20, "محدودیت زمانی",
        RegexMatcher(
            regex(
                PatternBuilder.phraseRegex("محدودیت زمانی"),
                PatternBuilder.phraseRegex("زمان محدود"),
                "${START}فقط\\s\\d{1,3}\\s(?:ساعت|روز)$END",
                "${START}تا\\s(?:پایان|اخر)\\s(?:هفته|ماه|امروز|سال)$END",
                "${START}(?:\\d{1,2}|چند)\\sساعت\\s(?:باقی|مانده|فرصت)",
            ),
        ))
    private val limitedChance = RuleDefinition("limited_chance", RuleGroup.PROMOTIONAL_DEADLINE, 25, "فرصت محدود",
        RegexMatcher(phrases("فرصت محدود", "اخرین فرصت", "فرصت طلایی", "موجودی محدود", "تعداد محدود", "تا اتمام موجودی", "فرصت رو از دست نده")))

    // ---- URLs -------------------------------------------------------------------------------------------
    private val shortenedLink = RuleDefinition(
        id = "shortened_link",
        group = RuleGroup.URL,
        defaultWeight = 20,
        description = "Shortened or tracking link: known shortener, or a short domain followed by a short random looking path",
        matcher = RuleMatcher { msg -> msg.urls.filter(::isShortened).map { MatchSpan(MatchTarget.URLS, 0, 0, it) } },
    )
    private val webLink = RuleDefinition("web_link", RuleGroup.URL, 10, "Any web link",
        RuleMatcher { msg -> msg.urls.map { MatchSpan(MatchTarget.URLS, 0, 0, it) } })

    // ---- Formatting -------------------------------------------------------------------------------------
    private val excessiveEmoji = RuleDefinition("excessive_emoji", RuleGroup.PROMOTIONAL_FORMATTING, 10, "Three or more emoji",
        RuleMatcher { msg -> if (msg.emojiCount >= 3) listOf(MatchSpan(MatchTarget.WHOLE_MESSAGE, 0, 0, msg.emojiCount.toString())) else emptyList() })

    // ---- Personalized recommendations ------------------------------------------------------------------
    private val productYouSaw = RuleDefinition("product_you_saw", RuleGroup.PERSONALIZED_RECOMMENDATION, 35, "کالایی که دیدی",
        RegexMatcher(
            regex(
                "${START}(?:کالا|کالایی|محصول|محصولی|جنسی)\\s(?:که\\s)?(?:دیدی|دیدید|پسندیدی|پسندیدید|بازدید کردی|بازدید کردید|نگاه کردی)",
                "${START}(?:کالا|محصول)\\s?های\\s(?:مورد علاقه|دیده شده)",
                "${START}سبد\\sخرید(?:ت|تان|تون)?\\s(?:\\S+\\s){0,2}?(?:منتظر|جا مانده|جامانده|خالیه|پر)",
            ),
        ))
    private val personalizedOffer = RuleDefinition("personalized_offer", RuleGroup.PERSONALIZED_RECOMMENDATION, 35, "پیشنهاد خرید شخصی‌سازی‌شده",
        RegexMatcher(
            regex(
                "${START}(?:پیشنهاد|تخفیف|هدیه)\\s(?:ویژه\\s|اختصاصی\\s)?(?:مخصوص|فقط برای|برای)\\s(?:شما|تو)$END",
                "${START}(?:اختصاصی|مخصوص)\\s(?:شما|تو)$END",
                "${START}به\\sسلیقه\\s(?:شما|تو)",
            ),
        ))

    /** Every built-in rule, in evaluation order. */
    val all: List<RuleDefinition> = listOf(
        optOutCode, optOutSend, optOutMembership,
        percentDiscount, amazingDiscount, discountCodePhrase, discountCodeValue, discountWord,
        specialSale, specialOffer, exceptionalPrice, promoPrice, freeShipping, cashPurchase, auction, festival,
        installment, commercialOccasion, onlineStore,
        viewAndBuy, purchaseInvite,
        purchaseCredit, lottery, prizeRain, prize, purchaseGift, giftWord, cashback,
        onlyToday, untilTonight, limitedTime, limitedChance,
        shortenedLink, webLink,
        excessiveEmoji,
        productYouSaw, personalizedOffer,
    )

    val byId: Map<String, RuleDefinition> = all.associateBy { it.id }

    // ---- Combinations -----------------------------------------------------------------------------------
    private fun ev(vararg ids: String, groups: Set<RuleGroup> = emptySet()) = CombinationRule.Evidence(ids.toSet(), groups)

    val combinations: List<CombinationRule> = listOf(
        CombinationRule("combo_discount_link", 20, "Discount + shopping link",
            ev(groups = setOf(RuleGroup.DISCOUNT)), ev(groups = setOf(RuleGroup.URL))),
        CombinationRule("combo_lottery_purchase", 30, "Lottery + purchase invitation",
            ev("lottery", "prize", "prize_rain"), ev("cash_purchase", "online_store", groups = setOf(RuleGroup.PURCHASE_INVITATION))),
        CombinationRule("combo_gift_occasion", 20, "Gift + commercial occasion",
            ev("purchase_gift", "gift", "prize_rain"), ev("commercial_occasion")),
        CombinationRule("combo_price_free_shipping", 25, "Promotional price + free delivery",
            ev("promo_price", "exceptional_price", "special_sale"), ev("free_shipping")),
        CombinationRule("combo_percent_deadline", 25, "Discount percentage + deadline",
            ev("percent_discount", "amazing_discount"), ev(groups = setOf(RuleGroup.PROMOTIONAL_DEADLINE))),
        CombinationRule("combo_recommendation_link", 25, "Product recommendation + link",
            ev(groups = setOf(RuleGroup.PERSONALIZED_RECOMMENDATION)), ev(groups = setOf(RuleGroup.URL))),
        CombinationRule("combo_credit_commercial", 20, "Purchase credit + commercial context",
            ev("purchase_credit"), ev("percent_discount", "discount", groups = setOf(RuleGroup.COMMERCIAL_OFFER))),
        CombinationRule("combo_discount_code", 20, "Discount + discount code",
            ev("percent_discount", "discount", "amazing_discount"), ev("discount_code", "discount_code_value")),
        CombinationRule("combo_offer_optout", 25, "Promotional offer + opt-out instruction",
            ev(groups = setOf(RuleGroup.COMMERCIAL_OFFER, RuleGroup.DISCOUNT, RuleGroup.FINANCIAL_INCENTIVE)), ev(groups = setOf(RuleGroup.OPT_OUT))),
    )

    /** Upper bound on the total added by combinations. */
    const val MAX_COMBINATION_TOTAL = 60

    // ---- Link heuristics --------------------------------------------------------------------------------
    private val knownShorteners = setOf(
        "bit.ly", "tinyurl.com", "goo.gl", "t.co", "is.gd", "cutt.ly", "rb.gy", "ow.ly", "shorturl.at", "tiny.cc",
        "b2n.ir", "yun.ir", "l1nk.ir", "plink.ir", "s.id", "rebrand.ly", "bl.ink", "short.io", "v.gd", "clck.ru",
    )

    private val randomPath = Regex("^[A-Za-z0-9_-]{4,14}/?$")

    /**
     * Generic short-link heuristic (no domains from test messages are hard coded):
     * a known shortener, or a host whose registrable label has at most five characters combined with a
     * single short path segment mixing letters/digits or upper/lower case, as produced by link shorteners.
     */
    fun isShortened(url: String): Boolean {
        val host = UrlExtractor.host(url)
        if (host in knownShorteners) return true
        val labels = host.split('.')
        if (labels.size < 2) return false
        val registrable = labels[labels.size - 2]
        val path = UrlExtractor.path(url)
        if (!randomPath.matches(path)) return false
        val p = path.trimEnd('/')
        val mixed = (p.any { it.isDigit() } && p.any { it.isLetter() }) || (p.any { it.isUpperCase() } && p.any { it.isLowerCase() })
        return registrable.length <= 5 && mixed
    }
}
