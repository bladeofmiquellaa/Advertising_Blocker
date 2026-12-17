package ir.smsguard.detection.normalization

/** Finds web links, including scheme-less links such as `example.ir/abc` that are common in Iranian SMS. */
object UrlExtractor {
    private const val TLDS =
        "ir|com|net|org|me|io|co|ly|gl|link|shop|store|app|info|xyz|site|online|to|cc|in|tv|club|live|biz|pro|click|top|one|ai"

    val URL_REGEX = Regex(
        "(?i)(?<![\\p{L}\\p{N}@./])(?:https?://)?(?:www\\.)?(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+(?:$TLDS)(?![a-z0-9])(?::\\d{2,5})?(?:/[^\\s\\u0600-\\u06FF]*)?",
    )

    fun extract(text: String): List<String> = URL_REGEX.findAll(text)
        .map { it.value.trimEnd('.', ',', ')', '!', '?', '،') }
        .filter { it.isNotBlank() }
        .toList()

    fun remove(text: String): String = URL_REGEX.replace(text, " ")

    /** Returns the host part of a link (lowercase, without www.). */
    fun host(url: String): String = url.lowercase()
        .removePrefix("https://").removePrefix("http://").removePrefix("www.")
        .substringBefore('/').substringBefore(':')

    /** Returns the path part without the leading slash. */
    fun path(url: String): String = url.substringAfter("://", url).substringAfter('/', "")
}
