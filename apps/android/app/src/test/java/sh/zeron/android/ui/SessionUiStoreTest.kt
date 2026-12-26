package sh.zeron.android.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionUiStoreTest {
    private class Harness {
        val scheduled = mutableListOf<() -> Unit>()
        val closed = mutableListOf<String>()
        val store = SessionUiStore<String>(
            releaseDelayMs = 5_000L,
            schedule = { _, block -> scheduled += block },
            onClose = { closed += it },
        )
        var created = 0
        fun acquire(chat: String): String = store.acquire(chat) { "state-${++created}" }
    }

    @Test
    fun reacquiring_before_the_release_grace_reuses_the_same_state() {
        val h = Harness()
        val first = h.acquire("chat-1")
        var cleanups = 0
        h.store.release("chat-1", first) { cleanups++ }

        // Fold/unfold or activity recreation settles inside the grace period.
        val second = h.acquire("chat-1")
        assertSame(first, second)
        assertEquals(1, h.created)
        h.scheduled.forEach { it() }
        assertEquals(0, cleanups)
        assertTrue(h.closed.isEmpty())

        h.store.release("chat-1", second) { cleanups++ }
        h.scheduled.last().invoke()
        assertEquals(1, cleanups)
        assertEquals(listOf("state-1"), h.closed)

        val third = h.acquire("chat-1")
        assertEquals("state-2", third)
        assertEquals(2, h.created)
    }

    @Test
    fun overlapping_screens_defer_teardown_until_the_last_release() {
        val h = Harness()
        val first = h.acquire("chat-1")
        val second = h.acquire("chat-1")
        assertSame(first, second)
        var cleanups = 0

        h.store.release("chat-1", first) { cleanups++ }
        assertTrue(h.scheduled.isEmpty())
        assertTrue(h.closed.isEmpty())

        h.store.release("chat-1", second) { cleanups++ }
        h.scheduled.single().invoke()
        assertEquals(1, cleanups)
        assertEquals(listOf("state-1"), h.closed)
    }

    @Test
    fun clear_closes_retained_entries_immediately() {
        val h = Harness()
        val a = h.acquire("a")
        val b = h.acquire("b")
        assertNotNull(a)
        assertNotNull(b)
        h.store.clear()
        assertEquals(setOf("state-1", "state-2"), h.closed.toSet())
        assertNotNull(h.acquire("a"))
        assertEquals(3, h.created)
    }
}
