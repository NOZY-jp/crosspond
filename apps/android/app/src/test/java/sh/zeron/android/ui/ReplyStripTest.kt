package sh.zeron.android.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zeron_core.ReplyTarget

/** The reply strip's labels and the busy-turn refusal (issue #3, upstream #597). */
class ReplyStripTest {
    private fun target(role: String, name: String? = null, excerpt: String = "Hello there") =
        ReplyTarget("entry-1", role, name, excerpt, 0L)

    @Test
    fun header_names_the_speaker_as_ios_does() {
        assertEquals("REPLYING TO YOU", replyHeader(target("user")))
        assertEquals("REPLYING TO @ADA", replyHeader(target("assistant", name = "Ada")))
        assertEquals("REPLYING TO THE AGENT", replyHeader(target("assistant")))
        assertEquals("REPLYING TO THIS CHAT", replyHeader(target("system")))
    }

    @Test
    fun a_reply_cannot_queue_or_steer_behind_a_live_turn() {
        assertEquals(REPLY_BUSY_NOTICE, replyBusyNotice(replyStaged = true, running = true))
        assertNull(replyBusyNotice(replyStaged = true, running = false))
        assertNull(replyBusyNotice(replyStaged = false, running = true))
    }

    @Test
    fun clearing_the_draft_also_clears_the_reply_target() {
        val draft = ComposerModel("hello")
        draft.replyTarget = target("assistant")
        draft.clear()
        assertNull(draft.replyTarget)
        assertTrue(draft.text.isEmpty())
    }
}
