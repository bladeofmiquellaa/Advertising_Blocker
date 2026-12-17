package ir.smsguard.notification

/**
 * Remembers, per notification key, the newest message timestamp already handled, so that updates of a
 * conversation notification (which repeat older messages) only yield the new messages. The database
 * fingerprint check remains the final duplicate guard.
 */
class NewMessageTracker(private val maxEntries: Int = 256) {
    private val newest = object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?) = size > maxEntries
    }

    /** Messages older than this were already present before the listener connected. */
    @Volatile
    var baseline: Long = 0L

    @Synchronized
    fun newMessages(key: String, messages: List<ExtractedMessage>): List<ExtractedMessage> {
        val after = maxOf(newest[key] ?: Long.MIN_VALUE, baseline)
        val fresh = messages.filter { it.timestamp > after || it.timestamp <= 0L }
        val maxTs = messages.maxOfOrNull { it.timestamp } ?: return emptyList()
        newest[key] = maxOf(newest[key] ?: Long.MIN_VALUE, maxTs)
        return fresh
    }

    /** Marks all messages of an existing notification as already seen (used on listener connection). */
    @Synchronized
    fun markSeen(key: String, messages: List<ExtractedMessage>) {
        val maxTs = messages.maxOfOrNull { it.timestamp } ?: return
        newest[key] = maxOf(newest[key] ?: Long.MIN_VALUE, maxTs)
    }

    @Synchronized
    fun forget(key: String) {
        newest.remove(key)
    }
}
