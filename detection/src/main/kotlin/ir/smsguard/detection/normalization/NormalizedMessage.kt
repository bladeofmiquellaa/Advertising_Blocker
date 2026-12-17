package ir.smsguard.detection.normalization

/**
 * Separate representations of the same message. [original] is never modified.
 *
 * - [normalized]: unified letters, digits and spacing. Still readable, keeps line breaks and punctuation.
 * - [matching]: lowercase, single spaced, punctuation/emoji/URLs removed, separated letters re-joined.
 *   All keyword and phrase rules run against this representation.
 * - [compact]: [matching] without any whitespace; only used by a few robust rules (e.g. opt-out codes).
 */
data class NormalizedMessage(
    val original: String,
    val normalized: String,
    val matching: String,
    val compact: String,
    val urls: List<String>,
    val emojiCount: Int,
) {
    val isBlank: Boolean get() = matching.isBlank() && urls.isEmpty()
}
