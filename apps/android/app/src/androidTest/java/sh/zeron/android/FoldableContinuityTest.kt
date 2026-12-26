package sh.zeron.android

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Issue #11: a configuration change keeps the open session, its scroll anchor and its draft. */
@RunWith(AndroidJUnit4::class)
class FoldableContinuityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @After
    fun tearDown() = resetAppState()

    @Test
    fun transcript_viewport_and_composer_draft_survive_activity_recreation() {
        launchDemo(route = "chat:chat-veil").use { scenario ->
            compose.waitForText("Streaming veil on transcript rows")
            compose.waitForComposer()

            // Wait for the demo transcript to lay out past a viewport so scrolling is meaningful.
            compose.awaitCondition("chat-veil transcript is loaded and scrollable") {
                val ui = retainedSessionUi(appModel(), "chat-veil")
                val frame = ui?.transcript?.frame
                frame != null &&
                    frame.plainText().contains("Port the streaming fade-in veil") &&
                    frame.totalHeight() > ui.transcript.viewport + 300f
            }
            val before = onMain { retainedSessionUi(appModel(), "chat-veil") }
            assertNotNull("chat-veil should have retained UI state", before)

            // Scroll away from the tail (finger down moves the viewport up).
            val initialOffset = onMain { before!!.transcript.offset }
            compose.swipeTranscript(down = true)
            compose.awaitCondition("transcript scrolled away from the tail") {
                val ui = retainedSessionUi(appModel(), "chat-veil")
                ui != null && ui.transcript.offset < initialOffset - 1f
            }
            compose.composerField().performTextInput("fold-draft-11")
            compose.awaitCondition("the draft reached the retained composer") {
                retainedSessionUi(appModel(), "chat-veil")?.draft?.text == "fold-draft-11"
            }
            val savedOffset = onMain { retainedSessionUi(appModel(), "chat-veil")!!.transcript.offset }

            scenario.recreate()

            compose.waitForText("Streaming veil on transcript rows")
            compose.waitForComposer()
            compose.awaitCondition("the draft survived recreation") {
                retainedSessionUi(appModel(), "chat-veil")?.draft?.text == "fold-draft-11"
            }
            compose.waitUntil(timeoutMillis = 20_000) {
                compose.editableText().contains("fold-draft-11")
            }

            val after = onMain { retainedSessionUi(appModel(), "chat-veil") }
            assertNotNull(after)
            assertSame("the same SessionUi is retained across recreation", before, after)
            assertEquals(
                "the transcript keeps its scroll anchor",
                savedOffset,
                onMain { after!!.transcript.offset },
                1.5f,
            )
        }
    }
}
