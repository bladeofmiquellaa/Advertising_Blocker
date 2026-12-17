package ir.smsguard.detection.normalization

/** Counts pictographic emoji code points (ZWJ sequences and modifiers count once per base pictograph). */
object EmojiDetector {
    fun count(text: String): Int {
        var count = 0
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            if (isEmoji(cp)) count++
            i += Character.charCount(cp)
        }
        return count
    }

    fun isEmoji(cp: Int): Boolean =
        cp in 0x1F300..0x1F5FF || // symbols & pictographs
            cp in 0x1F600..0x1F64F || // emoticons
            cp in 0x1F680..0x1F6FF || // transport & map
            cp in 0x1F900..0x1F9FF || // supplemental symbols
            cp in 0x1FA70..0x1FAFF || // symbols & pictographs extended-A
            cp in 0x1F1E6..0x1F1FF || // regional indicators
            cp in 0x1F000..0x1F2FF || // mahjong, cards, enclosed
            cp in 0x2600..0x27BF || // misc symbols, dingbats
            cp in 0x2B05..0x2B55 || // arrows, stars, circles
            cp == 0x2934 || cp == 0x2935 || cp == 0x3030 || cp == 0x303D
}
