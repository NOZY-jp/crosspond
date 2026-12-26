package sh.zeron.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zeron_core.DiscoveredHost

/**
 * The automatic hosts sweep and the rows it draws (issue #9): idle before the
 * first sweep, scanning, then hosts or an explicit error — and an empty sweep
 * is the ordinary phone answer, not a failure.
 */
class DirectHostDiscoveryTest {
    private fun discovered(
        name: String = "Studio",
        host: String = "studio.tail.ts.net",
        port: UShort = 47821.toUShort(),
        platform: String? = "macOS",
        fingerprint: String? = "a".repeat(64),
    ) = DiscoveredHost(name, host, port, platform, "https://$host:$port", fingerprint)

    @Test
    fun a_sweep_goes_from_idle_to_scanning_to_found_hosts() {
        val idle = DirectHostDiscovery.Idle
        assertFalse(idle.scanning)
        assertFalse(idle.scanned)
        assertFalse(idle.empty)

        val scanning = DirectHostDiscovery.scanning()
        assertTrue(scanning.scanning)
        assertFalse(scanning.empty)

        val found = DirectHostDiscovery.found(listOf(discovered(), discovered(name = "Build box", host = "build-box.tail.ts.net", platform = "linux")))
        assertFalse(found.scanning)
        assertTrue(found.scanned)
        assertFalse(found.empty)
        assertNull(found.error)
        assertEquals(2, found.hosts.size)
    }

    @Test
    fun an_empty_sweep_is_an_answer_and_a_failure_is_an_error() {
        val empty = DirectHostDiscovery.found(emptyList())
        assertTrue(empty.empty)
        assertNull(empty.error)
        assertEquals(0, empty.hosts.size)

        val failed = DirectHostDiscovery.failed("Sweep failed")
        assertTrue(failed.scanned)
        assertFalse(failed.empty)
        assertFalse(failed.scanning)
        assertEquals("Sweep failed", failed.error)
    }

    @Test
    fun a_discovered_row_reads_like_the_ios_row() {
        val host = discovered()
        assertEquals("Studio", host.displayTitle())
        assertEquals("studio.tail.ts.net:47821 · macOS · Not paired", host.discoverySubtitle())

        val unnamed = discovered(name = " ", host = "box.tail.ts.net", port = 0u.toUShort(), platform = null)
        assertEquals("box.tail.ts.net", unnamed.displayTitle())
        assertEquals("box.tail.ts.net · Not paired", unnamed.discoverySubtitle())
    }

    @Test
    fun pairing_by_approval_needs_the_full_pin() {
        assertTrue(discovered().canAskToPair())
        assertFalse(discovered(fingerprint = null).canAskToPair())
        assertFalse(discovered(fingerprint = "a".repeat(63)).canAskToPair())
    }
}
