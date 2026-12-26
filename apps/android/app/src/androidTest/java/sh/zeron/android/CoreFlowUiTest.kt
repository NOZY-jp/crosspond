package sh.zeron.android

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Core offline-demo flows: launch, search, open a chat, send, and new session. */
@RunWith(AndroidJUnit4::class)
class CoreFlowUiTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @After
    fun tearDown() = resetAppState()

    @Test
    fun home_opens_a_session_and_sends_a_message() {
        launchDemo().use {
            compose.waitForText("Search sessions")
            compose.waitForText("Demo workspace")

            compose.clickText("Clean up ~/Downloads")
            compose.waitForText("Clean up ~/Downloads")
            compose.waitForComposer()

            compose.composerField().performTextInput("hello from ui test")
            compose.waitForDescription("Send")
            compose.onNodeWithContentDescription("Send").performClick()

            compose.waitUntil(timeoutMillis = 20_000) { compose.editableText().isEmpty() }
            awaitSessionTranscript(appModel(), "chat-home", "the sent message") { frame ->
                frame.plainText().contains("hello from ui test")
            }
        }
    }

    @Test
    fun search_finds_a_session_and_opens_it() {
        launchDemo().use {
            compose.waitForText("Search sessions")
            compose.onNodeWithContentDescription("Search sessions").performClick()
            compose.waitForText("Sessions, projects, branches")

            compose.composerField().performTextInput("Wrangler")
            compose.waitForText("Wrangler deploy hygiene")
            compose.waitForText("1 results")

            compose.onNodeWithText("Wrangler deploy hygiene").performClick()
            compose.waitForText("Wrangler deploy hygiene")
            compose.waitForComposer()
        }
    }

    @Test
    fun new_session_opens_the_composer() {
        launchDemo().use {
            compose.waitForText("Search sessions")
            compose.clickNewSessionFab()
            compose.waitForText("Describe the task")
            compose.waitForText("New session")
            compose.waitForComposer()
        }
    }
}
