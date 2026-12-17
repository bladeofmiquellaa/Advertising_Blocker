package ir.smsguard.notification

/**
 * Remembers, per notification key, which messages were already handled, so that updates of a
 * conversation notification (which repeat older messages) only yield the new ones.
 *
 * Messages are identified by sender, timestamp and text rather than by timestamp alone, so a new
 * message that shares a timestamp with an earlier one, or arrives late with an older timestamp, is
 * still processed. Messages older than [baseline] were on screen before the listener connected and
 * are skipped. The database fingerprint check remains the final duplicate guard.
 */
class NewMessageTracker(private val maxKeys: Int = 256, private val maxMessagesPerKey: Int = 500) {
    private val seen = object : LinkedHashMap<String, LinkedHashSet<String>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LinkedHashSet<String>>?) = size > maxKeys
    }

    /** Messages older than this were already present before the listener connected. */
    @Volatile
    var baseline: Long = 0L

    @Synchronized
    fun newMessages(key: String, messages: List<ExtractedMessage>): List<ExtractedMessage> {
        val ids = seen.getOrPut(key) { LinkedHashSet() }
        val fresh = messages.filter { m -> (m.timestamp <= 0L || m.timestamp > baseline) && identity(m) !in ids }
        remember(ids, messages)
        return fresh
    }

    /** Marks all messages of an existing notification as already seen (used on listener connection). */
    @Synchronized
    fun markSeen(key: String, messages: List<ExtractedMessage>) {
        if (messages.isEmpty()) return
        remember(seen.getOrPut(key) { LinkedHashSet() }, messages)
    }

    @Synchronized
    fun forget(key: String) {
        seen.remove(key)
    }

    private fun remember(ids: LinkedHashSet<String>, messages: List<ExtractedMessage>) {
        messages.forEach { ids.add(identity(it)) }
        val excess = ids.size - maxMessagesPerKey
        if (excess > 0) {
            val iterator = ids.iterator()
            repeat(excess) { iterator.next(); iterator.remove() }
        }
    }

    private fun identity(m: ExtractedMessage): String = "${m.timestamp}|${m.sender.orEmpty()}|${m.body}"
}
