package ir.smsguard.detection

import ir.smsguard.detection.normalization.PersianNormalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NormalizationTest {
    private val n = PersianNormalizer()

    @Test
    fun `opt-out variants share the same matching form`() {
        val variants = listOf("لغو11", "لغو۱۱", "لغو١١", "لغو ۱۱", "لغو:۱۱", "لغو-11", "لـغـو۱۱", "ل غ و ۱۱")
        variants.forEach { assertEquals("لغو 11", n.normalize(it).matching, "variant: $it") }
        variants.forEach { assertEquals("لغو11", n.normalize(it).compact, "variant: $it") }
    }

    @Test
    fun `discount variants`() {
        assertEquals("20% تخفیف", n.normalize("20٪تخفیف").matching)
        assertEquals("20 درصد تخفیف", n.normalize("۲۰ درصد تخفیف").matching)
        assertEquals("20+5% تخفیف", n.normalize("20+5%تخفیف").matching)
        assertEquals("تخفیف", n.normalize("تخـفیف").matching)
        assertEquals("تخفیف", n.normalize("ت خ ف ی ف").matching)
        assertEquals("ارسال رایگان", n.normalize("ارسال\u200Cرایگان").matching)
        assertEquals("اعتبارخرید", n.normalize("اعتبارخرید").matching)
    }

    @Test
    fun `arabic letters, diacritics, zero width and directional marks`() {
        assertEquals("کیک", n.normalize("كيك").normalized)
        assertEquals("مدرسه", n.normalize("مدرسة").normalized)
        assertEquals("کتاب", n.normalize("کِتابٌ").normalized)
        assertEquals("سلام", n.normalize("\u200Fس\u200Bلا\u202Bم\u202C").normalized)
        assertEquals("abc test", n.normalize("ABC   Test").matching)
    }

    @Test
    fun `original is preserved and normalized keeps line breaks`() {
        val original = "سلام  دوست\u200Cعزیز\n\n\n۱۲۳"
        val result = n.normalize(original)
        assertEquals(original, result.original)
        assertEquals("سلام دوست\u200Cعزیز\n\n123", result.normalized)
        assertEquals("سلام دوست عزیز 123", result.matching)
    }

    @Test
    fun `thousand separators are removed only inside numbers`() {
        assertEquals("مبلغ 500000 تومان", n.normalize("مبلغ ۵۰۰,۰۰۰ تومان").matching)
        assertEquals("مبلغ 500000 تومان", n.normalize("مبلغ ۵۰۰٬۰۰۰ تومان").matching)
        assertEquals("1 2", n.normalize("1,2").matching)
    }

    @Test
    fun `urls are extracted with case preserved and removed from matching text`() {
        val r = n.normalize("خرید از dgka.me/YT4C و ZILAN.ir امروز")
        assertEquals(listOf("dgka.me/YT4C", "ZILAN.ir"), r.urls)
        assertEquals("خرید از و امروز", r.matching)
    }

    @Test
    fun `emoji are counted`() {
        assertEquals(3, n.normalize("🔥✨📍 متن").emojiCount)
        assertEquals(0, n.normalize("متن ساده").emojiCount)
    }

    @Test
    fun `mixed persian english content`() {
        val r = n.normalize("خرید PS5 با Code: ABC")
        assertEquals("خرید ps 5 با code abc", r.matching.replace("ps5", "ps 5"))
        assertTrue(r.matching.contains("code abc"))
    }

    @Test
    fun `normal words with single letter conjunctions are not joined`() {
        assertEquals("نان و پنیر و سبزی", n.normalize("نان و پنیر و سبزی").matching)
    }
}
