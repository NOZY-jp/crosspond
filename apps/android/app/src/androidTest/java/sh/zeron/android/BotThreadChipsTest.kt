package sh.zeron.android

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Issue #8: bot thread chips ride their reply and open the child chat. */
@RunWith(AndroidJUnit4::class)
class BotThreadChipsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @After
    fun tearDown() = resetAppState()

    @Test
    fun atlas_transcript_renders_thread_chips_and_opens_the_child_chat() {
        launchDemo(route = "chat:chat-atlas").use {
            compose.waitForText("Atlas")
            compose.waitForComposer()

            // The demo's Atlas turns answer turn-atlas-0/1/2, matching the host
            // thread ledger; each chip carries the child chat's zeron-chat link.
            compose.awaitSessionTranscript(appModel(), "chat-atlas", "all three thread chips") { frame ->
                val rows = (0u until frame.rowCount()).mapNotNull { frame.display(it) }
                val urls = rows.flatMap { row -> row.links.map { it.url } }
                rows.any { it.text.contains("Earlier row audit") } &&
                    rows.any { it.text.contains("Diff the two rows") } &&
                    rows.any { it.text.contains("Regression sweep for the home tree") } &&
                    urls.any { it.contains("chat-atlas-sweep-diff") } &&
                    urls.any { it.contains("chat-atlas-sweep") }
            }

            // The composer sets the bottom inset after its first layout, so let
            // the follow spring settle before converting chip geometry to screen
            // coordinates.
            compose.awaitCondition("chat-atlas transcript settled at its tail") {
                val tx = retainedSessionUi(appModel(), "chat-atlas")?.transcript ?: return@awaitCondition false
                tx.following && kotlin.math.abs(tx.offset - tx.maxOffset) < 1f
            }

            // Tap the waiting chip's link in canvas coordinates and open its
            // child chat. Verify the retained child session appears (re-clicking
            // if the moving transcript swallowed the first tap).
            var opened = false
            for (attempt in 0 until 3) {
                val target = findTranscriptLink(
                    appModel(),
                    "chat-atlas",
                    "Regression sweep for the home tree",
                    "chat-atlas-sweep",
                )
                assertNotNull("thread chip link", target)
                val density = app().resources.displayMetrics.density
                val top = compose.transcriptTopPx()
                val x = (target!!.linkX + target.linkW / 2f) * density
                val y = top + (target.rowY - target.offset + target.linkY + target.linkH / 2f) * density
                compose.onRoot().performTouchInput { click(Offset(x, y)) }
                try {
                    compose.awaitCondition("the child chat opened", timeoutMillis = 4_000) {
                        retainedSessionUi(appModel(), "chat-atlas-sweep") != null
                    }
                    opened = true
                    break
                } catch (_: AssertionError) {
                    // Try the freshly laid-out link position once more.
                }
            }
            assertTrue("tapping the thread chip opens chat-atlas-sweep (after $opened)", opened)

            compose.waitForText("Regression sweep for the home tree")
            compose.waitForComposer()
            compose.awaitSessionTranscript(appModel(), "chat-atlas-sweep", "the child chat transcript") { frame ->
                val rows = (0u until frame.rowCount()).mapNotNull { frame.display(it) }
                rows.none { row ->
                    row.text.contains("Earlier row audit") ||
                        row.text.contains("Diff the two rows") ||
                        row.text.contains("Regression sweep for the home tree") ||
                        row.links.any { it.url.contains("chat-atlas-sweep-diff") }
                }
            }
            assertTrue(
                "the child chat has no parent-level thread chips",
                !transcriptPlainText(appModel(), "chat-atlas-sweep").contains("Earlier row audit"),
            )
        }
    }
}
