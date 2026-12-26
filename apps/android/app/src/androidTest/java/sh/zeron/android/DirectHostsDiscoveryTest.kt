package sh.zeron.android

import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Hosts page sweeps for tailnet hosts when it opens (issue #9) and shows
 * each answer state — found hosts, no new hosts, an error, a sweep still
 * looking, or an older host that has to pair with its string.
 */
@RunWith(AndroidJUnit4::class)
class DirectHostsDiscoveryTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private fun openHosts(kind: String?, block: (ActivityScenario<MainActivity>) -> Unit) {
        val intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java).apply {
            putExtra("signedout", true)
            if (kind != null) putExtra("host-discovery", kind)
        }
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            // The app model outlives activities: when this suite runs after
            // AppLaunchSmokeTest in the same instrumentation process, the demo
            // client is still up and `boot(signedout=true)` returns early.
            // Leave it so the welcome path is reached whatever ran before.
            scenario.onActivity { activity ->
                (activity.application as ZeronApplication).model.signOut()
            }
            compose.waitUntil(timeoutMillis = 30_000) {
                compose.onAllNodesWithText("Connect to a computer").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Connect to a computer").performClick()
            compose.waitUntil(timeoutMillis = 30_000) {
                compose.onAllNodesWithText("On your tailnet").fetchSemanticsNodes().isNotEmpty()
            }
            block(scenario)
        }
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 30_000) {
            compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun discovered_hosts_are_listed_with_manual_entry_still_available() = openHosts("found") {
        waitForText("Studio")
        waitForText("studio.tail.ts.net:47821 · macOS · Not paired")
        waitForText("Build box")
        waitForText("Scan your tailnet")
        waitForText("Scan pairing code")
        waitForText("Pair with a string")
        waitForText("Find a host")
    }

    @Test
    fun an_empty_sweep_says_no_new_hosts() = openHosts("empty") {
        waitForText("No new hosts")
        waitForText("pair with the host's string instead")
    }

    @Test
    fun a_failed_sweep_shows_the_error_and_a_retry_affordance() = openHosts("error") {
        waitForText("Couldn't sweep this tailnet")
        waitForText("Tap to try again")
    }

    @Test
    fun a_slow_sweep_shows_the_scanning_state() = openHosts("loading") {
        waitForText("Looking for hosts…")
        waitForText("Scanning…")
    }

    @Test
    fun an_older_host_taps_to_the_paste_fallback() = openHosts("legacy") {
        waitForText("Old box")
        compose.onNodeWithText("Old box").performClick()
        waitForText("Pair with its string")
        waitForText("This host is older than pairing by approval")
    }
}
