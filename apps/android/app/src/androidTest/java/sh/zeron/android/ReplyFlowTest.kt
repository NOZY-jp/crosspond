package sh.zeron.android

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Issue #3: reply to a message from the transcript. */
@RunWith(AndroidJUnit4::class)
class ReplyFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @After
    fun tearDown() = resetAppState()

    private fun stageReplyOnDeploy() {
        compose.waitForText("Wrangler deploy hygiene")
        compose.waitForComposer()
        awaitSessionTranscript(appModel(), "chat-deploy", "the prompt row") { frame ->
            frame.plainText().contains("Audit the wrangler config")
        }

        // Long-press the prompt row, found in the layout frame (the transcript is canvas-painted).
        val top = compose.transcriptTopPx()
        val rowAnchor = transcriptRowAnchor(appModel(), "chat-deploy", "Audit the wrangler config")
        val anchor = rowAnchor ?: error("prompt row should be in the transcript")
        compose.onRoot().performTouchInput {
            longClick(Offset(anchor.x, top + anchor.y))
        }

        compose.waitForText("Reply")
        compose.onNodeWithText("Reply").performClick()
        compose.waitForText("REPLYING TO", substring = true)
    }

    @Test
    fun reply_stages_a_quote_and_cancel_clears_it() {
        launchDemo(route = "chat:chat-deploy").use {
            stageReplyOnDeploy()
            // Invoke the button's click action directly; the IME animation can
            // still be moving the bottom chrome when a touch would land.
            compose.onNodeWithContentDescription("Cancel reply")
                .performSemanticsAction(SemanticsActions.OnClick)
            compose.waitForTextGone("REPLYING TO", substring = true)
        }
    }

    @Test
    fun a_staged_reply_is_sent_with_its_quote() {
        launchDemo(route = "chat:chat-deploy").use {
            stageReplyOnDeploy()
            compose.composerField().performTextInput("answer in thread")
            compose.onNodeWithContentDescription("Send").performClick()

            compose.waitUntil(timeoutMillis = 20_000) {
                !compose.hasText("REPLYING TO", substring = true)
            }
            awaitSessionTranscript(appModel(), "chat-deploy", "the reply with its quote") { frame ->
                frame.plainText().contains("answer in thread")
            }
        }
    }
}
