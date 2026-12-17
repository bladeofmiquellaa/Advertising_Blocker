package ir.smsguard.detection.reputation

enum class SenderType { PERSONAL_MOBILE, SERVICE_NUMBER, ALPHANUMERIC, UNKNOWN }

/** Canonical form of sender identifiers so that +98912..., 0912... and ۰۹۱۲... map to the same sender. */
object SenderIdentity {
    private val separators = Regex("[\\s\\-()\\u200C\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]")

    fun normalize(raw: String?): String? {
        if (raw == null) return null
        var s = raw.trim()
        if (s.isEmpty()) return null
        s = buildString(s.length) {
            for (c in s) {
                append(
                    when (c) {
                        in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
                        in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
                        else -> c
                    },
                )
            }
        }
        val compact = separators.replace(s, "")
        if (compact.matches(Regex("\\+?\\d{3,15}"))) {
            var digits = compact.removePrefix("+")
            if (digits.startsWith("0098")) digits = "0" + digits.removePrefix("0098")
            else if (digits.startsWith("98") && digits.length == 12) digits = "0" + digits.removePrefix("98")
            else if (digits.startsWith("9") && digits.length == 10) digits = "0$digits"
            return digits
        }
        return s.lowercase().replace(Regex("\\s+"), " ")
    }

    fun classify(raw: String?): SenderType {
        val s = normalize(raw) ?: return SenderType.UNKNOWN
        return when {
            s.matches(Regex("09\\d{9}")) -> SenderType.PERSONAL_MOBILE
            s.matches(Regex("\\d{3,15}")) -> SenderType.SERVICE_NUMBER
            else -> SenderType.ALPHANUMERIC
        }
    }
}
