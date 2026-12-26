package sh.zeron.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Issue #10: the Settings → Math controls (render toggle, face, size). */
@RunWith(AndroidJUnit4::class)
class SettingsMathUiTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @After
    fun tearDown() = resetAppState()

    /** Bring a Settings row fully into view before tapping it (LazyColumn prefetches off-screen rows). */
    private fun clickSettingsRow(text: String) {
        compose.scrollUntilText(text)
        compose.waitForIdle()
        compose.onNodeWithText(text).performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithText(text).assertIsDisplayed()
        compose.onNodeWithText(text).performClick()
    }

    @Test
    fun math_settings_toggle_face_and_size() {
        launchDemo(route = "settings").use {
            compose.waitForText("Settings")
            compose.scrollUntilText("Render math")

            compose.waitForText("Fira Math — A sans that sits beside the interface font.")
            compose.waitForText("100% of the text around it")

            clickSettingsRow("Render math")
            compose.waitForText("Off shows LaTeX as its source")
            compose.waitForTextGone("Math font")

            clickSettingsRow("Render math")
            compose.waitForText("Math font")
            compose.waitForText("Math size")

            clickSettingsRow("Math font")
            compose.waitForText("STIX Two")
            compose.onNodeWithText("STIX Two").performClick()
            compose.waitForTextGone("STIX Two")
            compose.waitForText("STIX Two — A serif with the Times-like TeX look.")

            clickSettingsRow("Math size")
            compose.waitForText("135%")
            compose.onNodeWithText("135%").performClick()
            compose.waitForTextGone("135%")
            compose.waitForText("135% of the text around it")

            compose.awaitCondition("math settings persisted") {
                val math = appModel().math.value
                math.render &&
                    math.face == uniffi.zeron_core.MathFace.STIX_TWO &&
                    math.size == 135
            }
            assertTrue(onMain { appModel().math.value.render })
        }
    }
}
