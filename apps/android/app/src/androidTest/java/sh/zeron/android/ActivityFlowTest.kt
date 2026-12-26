package sh.zeron.android

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Issues #5 and #6: Home Activity mode, its shelves, Sleep/Wake/Stop Waiting and settings. */
@RunWith(AndroidJUnit4::class)
class ActivityFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @After
    fun tearDown() = resetAppState()

    private fun openMenu() {
        compose.onNodeWithContentDescription("Session options").performClick()
    }

    @Test
    fun the_menu_turns_activity_on_and_off() {
        launchDemo(activity = false).use {
            compose.waitForText("Demo workspace")
            assertFalse("Activity starts off", onMain { appModel().activityOn.value })

            openMenu()
            compose.waitForText("Activity")
            compose.onNodeWithText("Activity").performClick()
            compose.awaitCondition("activity turned on from the menu") { appModel().activityOn.value }

            // The one Activity list and its shelves replace the ordinary groups.
            compose.scrollUntilText("Activity")
            compose.scrollUntilText("Transcript scroll pinning")
            compose.waitForText("Woke")

            compose.scrollToTop()
            openMenu()
            // With Activity on the section header also says Activity; the menu item is last.
            val activities = compose.onAllNodesWithText("Activity")
            activities[activities.fetchSemanticsNodes().size - 1].performClick()
            compose.awaitCondition("activity turned off from the menu") { !appModel().activityOn.value }
            compose.scrollToTop()
            compose.scrollUntilText("Chats")
            assertFalse(compose.hasText("Activity"))
        }
    }

    @Test
    fun shelves_list_the_waiting_chat_and_the_asleep_chat() {
        launchDemo(activity = true).use {
            compose.waitForText("Demo workspace")

            // Woken from sleep and not looked at since: the alarm corner.
            compose.scrollUntilText("Transcript scroll pinning")
            compose.waitForText("Woke")

            compose.scrollToBottom()
            compose.clickBottomMostText("Working")
            compose.waitForText("Keyboard avoidance for composer")
            compose.waitForText("Waiting on xcodebuild", substring = true)

            compose.scrollToBottom()
            compose.onNodeWithText("Asleep").performClick()
            compose.waitForText("Draft the launch post")
        }
    }

    @Test
    fun sleep_preset_moves_a_chat_to_asleep_and_wake_returns_it() {
        launchDemo(activity = true).use {
            compose.waitForText("Demo workspace")

            compose.longClickText("Wrangler deploy hygiene")
            compose.waitForText("Sleep")
            compose.onNodeWithText("Sleep").performClick()
            compose.waitForText("Sleep Until")
            compose.waitForText("In 1 Hour")
            compose.onNodeWithText("In 1 Hour").performClick()

            compose.awaitCondition("chat-deploy is asleep") {
                appModel().row("chat-deploy")?.sleepUntilMs != null
            }
            compose.waitForTextGone("Wrangler deploy hygiene")

            compose.scrollToBottom()
            compose.onNodeWithText("Asleep").performClick()
            compose.waitForText("Wrangler deploy hygiene")

            compose.longClickText("Wrangler deploy hygiene")
            compose.waitForText("Wake")
            compose.onNodeWithText("Wake").performClick()
            compose.awaitCondition("chat-deploy is awake") {
                appModel().row("chat-deploy")?.sleepUntilMs == null
            }
        }
    }

    @Test
    fun stop_waiting_finishes_the_waiting_chat_and_empty_shelf() {
        launchDemo(activity = true).use {
            compose.waitForText("Demo workspace")

            compose.scrollToBottom()
            compose.clickBottomMostText("Working")
            compose.waitForText("Keyboard avoidance for composer")

            compose.longClickText("Keyboard avoidance for composer")
            compose.waitForText("Stop Waiting")
            compose.onNodeWithText("Stop Waiting").performClick()

            compose.awaitCondition("chat-ios-keyboard stops waiting") {
                val row = appModel().row("chat-ios-keyboard")
                row != null && !row.waitsOnProcess && row.waitingOn.isEmpty()
            }
            compose.waitForTextGone("Waiting on xcodebuild", substring = true)
        }
    }

    @Test
    fun activity_settings_toggle_and_archive_choice() {
        launchDemo(activity = false).use {
            compose.waitForText("Demo workspace")
            openMenu()
            compose.waitForText("Activity settings…")
            compose.onNodeWithText("Activity settings…").performClick()
            compose.waitForText("Activity sidebar")

            compose.onNodeWithText("Activity sidebar").performClick()
            compose.awaitCondition("activity turned on from the sheet") { appModel().activityOn.value }

            compose.onNodeWithText("Archive idle chats").performClick()
            compose.waitForText("After 7 Days")
            compose.onNodeWithText("After 7 Days").performClick()
            compose.awaitCondition("archive after 7 days") { appModel().activityArchiveAfter.value == 7 }
            compose.waitForText("After 7 Days")

            compose.onNodeWithText("Activity sidebar").performClick()
            compose.awaitCondition("activity turned off from the sheet") { !appModel().activityOn.value }
        }
    }
}
