package sh.zeron.android

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Issue #4: @bot mention suggestions and unresolved-handle warnings. */
@RunWith(AndroidJUnit4::class)
class MentionFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @After
    fun tearDown() = resetAppState()

    @Test
    fun mentions_offer_bots_and_warn_about_unknown_handles() {
        launchDemo(route = "chat:chat-deploy").use {
            compose.waitForText("Wrangler deploy hygiene")
            compose.waitForComposer()

            // A bot query offers the workspace's bots under BOTS.
            compose.composerField().performTextInput("@her")
            compose.waitForText("BOTS")
            compose.waitForText("@hermes")

            compose.onNodeWithText("@hermes").performClick()
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.editableText().contains("@hermes")
            }
            compose.waitForTextGone("BOTS")

            // A finished token no bot resolves warns in the host's words, and clears on edit.
            compose.composerField().performTextInput("@ghost ")
            compose.waitForText("@ghost: no bot by that name")
            assertTrue(compose.hasText("@ghost: no bot by that name"))

            compose.composerField().performTextReplacement("@hermes ")
            compose.waitForTextGone("@ghost: no bot by that name")
        }
    }
}
