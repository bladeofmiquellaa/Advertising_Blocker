package ir.smsguard.notification

import org.junit.Test
import kotlin.test.assertEquals

class NewMessageTrackerTest {
    private fun m(ts: Long) = ExtractedMessage("s", "b$ts", ts)

    @Test
    fun `notification updates only yield new messages`() {
        val t = NewMessageTracker()
        assertEquals(listOf(m(1), m(2)), t.newMessages("k", listOf(m(1), m(2))))
        assertEquals(listOf(m(3)), t.newMessages("k", listOf(m(1), m(2), m(3))))
        assertEquals(emptyList(), t.newMessages("k", listOf(m(1), m(2), m(3))))
    }

    @Test
    fun `a different message with the same timestamp is still new`() {
        val t = NewMessageTracker()
        t.newMessages("k", listOf(m(5)))
        val other = ExtractedMessage("s", "another text", 5)
        assertEquals(listOf(other), t.newMessages("k", listOf(m(5), other)))
    }

    @Test
    fun `a delayed message with an older timestamp is still new`() {
        val t = NewMessageTracker()
        t.newMessages("k", listOf(m(10)))
        assertEquals(listOf(m(7)), t.newMessages("k", listOf(m(7), m(10))))
    }

    @Test
    fun `messages before the baseline are ignored`() {
        val t = NewMessageTracker().apply { baseline = 10 }
        assertEquals(listOf(m(11)), t.newMessages("k", listOf(m(5), m(11))))
    }

    @Test
    fun `existing notifications marked seen on connection are not reprocessed`() {
        val t = NewMessageTracker()
        t.markSeen("k", listOf(m(1), m(2)))
        assertEquals(emptyList(), t.newMessages("k", listOf(m(1), m(2))))
        assertEquals(listOf(m(4)), t.newMessages("k", listOf(m(2), m(4))))
    }

    @Test
    fun `forgotten keys start fresh but respect the baseline`() {
        val t = NewMessageTracker().apply { baseline = 0 }
        t.newMessages("k", listOf(m(1)))
        t.forget("k")
        assertEquals(listOf(m(1)), t.newMessages("k", listOf(m(1))))
    }
}
