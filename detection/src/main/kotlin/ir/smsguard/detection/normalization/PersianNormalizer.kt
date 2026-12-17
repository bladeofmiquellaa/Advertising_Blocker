package ir.smsguard.detection.normalization

import java.text.Normalizer

/**
 * Persian text normalization engine.
 *
 * Designed to be conservative: it unifies visual variants (Arabic letters, digits, kashida, diacritics,
 * zero width and directional characters) but never rewrites words, so the meaning of legitimate
 * messages does not change. Aggressive transformations (joining separated letters, removing
 * punctuation) are confined to the matching representation.
 */
class PersianNormalizer {

    fun normalize(original: String): NormalizedMessage {
        val normalized = normalizeText(original)
        val urls = UrlExtractor.extract(normalized)
        val withoutUrls = UrlExtractor.remove(normalized)
        val emojiCount = EmojiDetector.count(original)
        val matching = toMatching(withoutUrls)
        return NormalizedMessage(
            original = original,
            normalized = normalized,
            matching = matching,
            compact = matching.replace(" ", ""),
            urls = urls,
            emojiCount = emojiCount,
        )
    }

    /** Matching representation of a rule phrase or keyword, so rules and messages are normalized identically. */
    fun normalizeForMatching(text: String): String = toMatching(UrlExtractor.remove(normalizeText(text)))

    /** Step 1: character-level unification that keeps the text readable. */
    fun normalizeText(input: String): String {
        val nfkc = Normalizer.normalize(input, Normalizer.Form.NFKC)
        val sb = StringBuilder(nfkc.length)
        for (ch in nfkc) {
            when {
                ch in REMOVED_CHARS -> Unit
                isDiacritic(ch) -> Unit
                ch == ZWNJ -> if (sb.isNotEmpty() && sb.last() != ZWNJ && sb.last() != ' ') sb.append(ZWNJ)
                ch == '\n' || ch == '\r' -> sb.append('\n')
                ch.isWhitespace() || ch in EXTRA_SPACES -> sb.append(' ')
                else -> sb.append(mapChar(ch))
            }
        }
        return collapseSpaces(sb.toString())
    }

    /** Step 2: aggressive representation for rule matching. */
    private fun toMatching(normalized: String): String {
        var text = normalized.lowercase()
        // Thousand separators inside numbers: 1,000 -> 1000
        text = THOUSANDS_SEPARATOR.replace(text, "")
        val sb = StringBuilder(text.length + 16)
        for (ch in text) {
            when {
                ch == 'آ' -> sb.append('ا')
                ch == 'ئ' -> sb.append('ی')
                ch == ZWNJ -> sb.append(' ')
                ch == '%' || ch == '+' -> sb.append(' ').append(ch).append(' ')
                Character.isLetterOrDigit(ch) -> sb.append(ch)
                else -> sb.append(' ')
            }
        }
        var result = sb.toString()
        // Space between Persian/Arabic letters and digits: "لغو11" -> "لغو 11", "500میلیون" -> "500 میلیون"
        result = PERSIAN_LETTER_DIGIT.replace(result, "$1 $2")
        result = DIGIT_PERSIAN_LETTER.replace(result, "$1 $2")
        result = MULTI_SPACE.replace(result, " ").trim()
        // Percent/plus were padded for tokenisation; tighten "20 + 5 %" back to "20+5%"
        result = PERCENT_TIGHTEN.replace(result, "$1%")
        result = PLUS_TIGHTEN.replace(result, "$1+$2")
        return joinSeparatedLetters(result)
    }

    /**
     * Re-joins deliberately separated words: "ت خ ف ی ف" -> "تخفیف", "ل غ و 11" -> "لغو 11".
     * Only runs of three or more single-letter tokens are joined, which does not occur in normal Persian prose.
     */
    private fun joinSeparatedLetters(text: String): String {
        if (text.isEmpty()) return text
        val tokens = text.split(' ')
        val out = ArrayList<String>(tokens.size)
        var i = 0
        while (i < tokens.size) {
            if (isSingleLetter(tokens[i])) {
                var j = i
                while (j < tokens.size && isSingleLetter(tokens[j])) j++
                if (j - i >= 3) {
                    out.add(tokens.subList(i, j).joinToString(""))
                } else {
                    out.addAll(tokens.subList(i, j))
                }
                i = j
            } else {
                out.add(tokens[i])
                i++
            }
        }
        return out.joinToString(" ")
    }

    private fun isSingleLetter(token: String): Boolean = token.length == 1 && Character.isLetter(token[0])

    private fun collapseSpaces(text: String): String {
        val lines = text.split('\n').map { line ->
            MULTI_SPACE.replace(line, " ").trim().trim(ZWNJ)
        }
        val sb = StringBuilder()
        var blank = 0
        for (line in lines) {
            if (line.isEmpty()) {
                blank++
                if (blank > 1) continue
            } else {
                blank = 0
            }
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(line)
        }
        return sb.toString().trim()
    }

    private fun isDiacritic(ch: Char): Boolean =
        ch in '\u064B'..'\u065F' || ch == '\u0670' || ch in '\u06D6'..'\u06ED' || ch in '\u08D3'..'\u08FF'

    private fun mapChar(ch: Char): Char = when (ch) {
        // Yeh variants
        '\u064A', '\u0649', '\u06CC', '\u06CD', '\u06D0', '\u06D2', '\u06D3' -> 'ی'
        // Kaf variants
        '\u0643', '\u06AA' -> 'ک'
        // Heh variants
        '\u0629', '\u06C0', '\u06C1', '\u06C2', '\u06D5', '\u06BE' -> 'ه'
        // Alef variants (آ is kept in the readable form)
        '\u0623', '\u0625', '\u0671', '\u0672', '\u0673' -> 'ا'
        '\u0624' -> 'و'
        // Digits
        in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
        in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
        // Percent signs
        '\u066A', '\uFE6A', '\uFF05', '\u0609', '\u060A' -> '%'
        // Arabic thousands / decimal separators
        '\u066C' -> ','
        '\u066B' -> '.'
        // Persian punctuation kept readable but unified
        '\u061B' -> ';'
        '\u061F' -> '?'
        '\u060C' -> '،'
        // Dashes
        '\u2010', '\u2011', '\u2012', '\u2013', '\u2014', '\u2015', '\u2212' -> '-'
        else -> ch
    }

    private companion object {
        const val ZWNJ = '\u200C'
        val REMOVED_CHARS: Set<Char> = setOf(
            '\u0640', // kashida (tatweel)
            '\u200B', '\u200D', '\uFEFF', '\u2060', '\u180E', '\u00AD', // zero width / soft hyphen
            '\u200E', '\u200F', '\u061C', // LRM, RLM, ALM
            '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', // embeddings / overrides
            '\u2066', '\u2067', '\u2068', '\u2069', // isolates
            '\uFE0F', '\uFE0E', // variation selectors
        )
        val EXTRA_SPACES: Set<Char> = setOf('\u00A0', '\u202F', '\u205F', '\u3000')
        val MULTI_SPACE = Regex("[ \\t]+")
        val THOUSANDS_SEPARATOR = Regex("(?<=\\d)[,،](?=\\d{3}(?!\\d))")
        val PERSIAN_LETTER_DIGIT = Regex("([\\u0600-\\u06FF])(\\d)")
        val DIGIT_PERSIAN_LETTER = Regex("(\\d)([\\u0600-\\u06FF])")
        val PERCENT_TIGHTEN = Regex("(\\d) %")
        val PLUS_TIGHTEN = Regex("(\\d) \\+ (\\d)")
    }
}
