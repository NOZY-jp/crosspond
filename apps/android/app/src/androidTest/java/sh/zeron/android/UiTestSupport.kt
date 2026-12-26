package sh.zeron.android

import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import sh.zeron.android.core.AppModel
import sh.zeron.android.core.MathSettings
import sh.zeron.android.ui.SessionUi

/** Shared helpers for the offline-demo instrumented UI tests. */
fun app(): ZeronApplication = ApplicationProvider.getApplicationContext()

fun appModel(): AppModel = app().model

/** Run a block on the main thread and return its value. */
fun <T> onMain(block: () -> T): T {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    var result: Any? = null
    var error: Throwable? = null
    instrumentation.runOnMainSync {
        try {
            result = block()
        } catch (t: Throwable) {
            error = t
        }
    }
    error?.let { throw it }
    @Suppress("UNCHECKED_CAST")
    return result as T
}

/** Wait for a main-thread condition while pumping the Compose test scheduler. */
fun ComposeTestRule.awaitCondition(what: String, timeoutMillis: Long = 20_000, predicate: () -> Boolean) {
    try {
        waitUntil(timeoutMillis = timeoutMillis) { onMain(predicate) }
    } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
        throw AssertionError("Timed out waiting for $what", e)
    }
}

/**
 * Return the process AppModel to a clean offline-demo state. The model is
 * application-scoped, so every test resets before launching its own activity.
 */
fun resetAppState() {
    val context = app()
    val model = context.model
    runCatching { model.signOut() }
    model.setActivityOn(false)
    model.setActivityWorkingShelf(true)
    model.setActivityArchiveAfter(0)
    model.closeActivityShelves()
    model.setMath(MathSettings())
    model.setGroupByProject(false)
    for (id in listOf(
        "bots",
        "pinned",
        "recent",
        "activity.list",
        "activity.working",
        "activity.asleep",
        "activity.archived",
    )) {
        model.setGroupCollapsed(id, false)
    }
    context.getSharedPreferences("drafts", 0).edit().clear().commit()
}

/** Launch the real activity on the offline demo with a clean model. */
fun launchDemo(
    route: String? = null,
    fast: Boolean = true,
    activity: Boolean? = null,
): ActivityScenario<MainActivity> {
    resetAppState()
    val intent = Intent(app(), MainActivity::class.java).apply {
        putExtra("demo", true)
        if (fast) putExtra("fast", true)
        if (route != null) putExtra("route", route)
        if (activity != null) putExtra("activity", activity)
    }
    return ActivityScenario.launch(intent)
}

// ── Compose assertions and gestures ───────────────────────────────────────

fun ComposeTestRule.hasText(text: String, substring: Boolean = false): Boolean =
    onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()

fun ComposeTestRule.hasDescription(description: String, substring: Boolean = false): Boolean =
    onAllNodesWithContentDescription(description, substring = substring).fetchSemanticsNodes().isNotEmpty()

fun ComposeTestRule.waitForText(
    text: String,
    substring: Boolean = false,
    timeoutMillis: Long = 30_000,
) {
    waitUntil(timeoutMillis) { hasText(text, substring) }
}

fun ComposeTestRule.waitForTextGone(
    text: String,
    substring: Boolean = false,
    timeoutMillis: Long = 30_000,
) {
    waitUntil(timeoutMillis) { !hasText(text, substring) }
}

fun ComposeTestRule.waitForDescription(description: String, timeoutMillis: Long = 30_000) {
    waitUntil(timeoutMillis) { hasDescription(description) }
}

/** Swipe the page up until [text] is composed, matching iOS's scroll-to-row helper. */
fun ComposeTestRule.scrollToText(
    text: String,
    substring: Boolean = false,
    maxSwipes: Int = 18,
): Boolean {
    if (hasText(text, substring)) return true
    repeat(maxSwipes) {
        onRoot().performTouchInput {
            swipe(
                start = Offset(center.x, height * 0.76f),
                end = Offset(center.x, height * 0.28f),
                durationMillis = 220,
            )
        }
        waitForIdle()
        if (hasText(text, substring)) return true
    }
    return hasText(text, substring)
}

fun ComposeTestRule.scrollUntilText(
    text: String,
    substring: Boolean = false,
    maxSwipes: Int = 18,
) {
    if (!scrollToText(text, substring, maxSwipes)) {
        throw AssertionError("Could not find '$text' after $maxSwipes swipes")
    }
}

fun ComposeTestRule.longClickText(text: String, substring: Boolean = false) {
    scrollUntilText(text, substring)
    onNodeWithText(text, substring = substring).performTouchInput { longClick() }
}

fun ComposeTestRule.clickText(text: String, substring: Boolean = false) {
    scrollUntilText(text, substring)
    onNodeWithText(text, substring = substring).performClick()
}

/** Swipe the page up to its foot (where Activity's shelves sit). */
fun ComposeTestRule.scrollToBottom(swipes: Int = 10) {
    repeat(swipes) {
        onRoot().performTouchInput {
            swipe(
                start = Offset(center.x, height * 0.80f),
                end = Offset(center.x, height * 0.20f),
                durationMillis = 180,
            )
        }
        waitForIdle()
    }
}

/** Swipe the page back to its top (the search bar and overflow menu). */
fun ComposeTestRule.scrollToTop(swipes: Int = 10) {
    repeat(swipes) {
        onRoot().performTouchInput {
            swipe(
                start = Offset(center.x, height * 0.25f),
                end = Offset(center.x, height * 0.85f),
                durationMillis = 180,
            )
        }
        waitForIdle()
    }
}

/** Click the bottom-most node with [text] (a shelf header sits below matching status labels). */
fun ComposeTestRule.clickBottomMostText(text: String, substring: Boolean = false) {
    val nodes = onAllNodesWithText(text, substring = substring)
    val found = nodes.fetchSemanticsNodes()
    if (found.isEmpty()) throw AssertionError("No node with text '$text'")
    val index = found.indices.maxBy { found[it].boundsInRoot.top }
    nodes[index].performClick()
}

fun ComposeTestRule.composerField(): androidx.compose.ui.test.SemanticsNodeInteraction =
    onNode(hasSetTextAction())

/** Enter text and wait until the composer's state has actually settled on it. */
fun ComposeTestRule.typeInComposer(text: String) {
    composerField().performTextInput(text)
    waitUntil(timeoutMillis = 10_000) { editableText() == text }
    waitForIdle()
}

/** Click Send once the action button has recomposed to its enabled state. */
fun ComposeTestRule.clickSend() {
    waitUntil(timeoutMillis = 10_000) {
        val buttons = onAllNodesWithContentDescription("Send").fetchSemanticsNodes()
        buttons.any { !it.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled) }
    }
    waitForIdle()
    onNodeWithContentDescription("Send").performClick()
}

/** Tap the extended "New session" FAB (Material3 clears its text semantics). */
fun ComposeTestRule.clickNewSessionFab() {
    val root = onRoot().fetchSemanticsNode().boundsInRoot
    val nodes = onAllNodes(hasClickAction()).fetchSemanticsNodes()
    val index = nodes.indexOfFirst { node ->
        val b = node.boundsInRoot
        b.width > b.height * 1.2f && b.left > root.width * 0.35f && b.top > root.height * 0.7f
    }
    if (index < 0) throw AssertionError("New session FAB not found")
    onAllNodes(hasClickAction())[index].performClick()
}

fun ComposeTestRule.editableText(): String =
    composerField().fetchSemanticsNode().config
        .getOrElse(SemanticsProperties.EditableText) { androidx.compose.ui.text.AnnotatedString("") }
        .text

fun ComposeTestRule.waitForComposer(timeoutMillis: Long = 30_000) {
    waitUntil(timeoutMillis) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
}

// ── Retained session state (transcript viewport + draft) ──────────────────

/**
 * The SessionUi the open SessionScreen retains for [chatId], or null before it
 * has attached. Acquires and immediately releases it so the UI's own hold is
 * unaffected.
 */
fun retainedSessionUi(model: AppModel, chatId: String): SessionUi? = try {
    val ui = model.sessionUi.acquire(chatId) { throw IllegalStateException("not retained") }
    model.sessionUi.release(chatId, ui) {}
    ui
} catch (_: IllegalStateException) {
    null
}

fun ComposeTestRule.awaitSessionTranscript(
    model: AppModel,
    chatId: String,
    what: String,
    timeoutMillis: Long = 20_000,
    predicate: (uniffi.zeron_core.LayoutFrame) -> Boolean,
) {
    awaitCondition("transcript of $chatId ($what)", timeoutMillis) {
        val frame = retainedSessionUi(model, chatId)?.transcript?.frame
        frame != null && frame.rowCount() > 0u && predicate(frame)
    }
}

fun transcriptPlainText(model: AppModel, chatId: String): String = onMain {
    retainedSessionUi(model, chatId)?.transcript?.frame?.plainText().orEmpty()
}

/** The screen-space Y midpoint (px) of the first transcript row whose text/copy text contains [needle]. */
fun transcriptRowAnchor(
    model: AppModel,
    chatId: String,
    needle: String,
    widthFraction: Float = 0.5f,
    heightFraction: Float = 0.5f,
): Offset? = onMain {
    val ui = retainedSessionUi(model, chatId) ?: return@onMain null
    val frame = ui.transcript.frame ?: return@onMain null
    val density = app().resources.displayMetrics.density
    var y: Float? = null
    for (i in 0u until frame.rowCount()) {
        val display = frame.display(i) ?: continue
        if (!display.text.contains(needle) && !display.copyText.contains(needle)) continue
        val placement = frame.placement(i) ?: continue
        y = placement.y - ui.transcript.offset + placement.height * heightFraction
        break
    }
    if (y == null) return@onMain null
    val rootWidth = app().resources.displayMetrics.widthPixels.toFloat()
    // The caller adds the transcript's top offset in the window.
    Offset(rootWidth * widthFraction, y * density)
}

data class TranscriptLinkTarget(
    val text: String,
    val url: String,
    val rowY: Float,
    val linkX: Float,
    val linkY: Float,
    val linkW: Float,
    val linkH: Float,
    val offset: Float,
)

fun findTranscriptLink(
    model: AppModel,
    chatId: String,
    titlePart: String,
    urlPart: String,
): TranscriptLinkTarget? = onMain {
    val ui = retainedSessionUi(model, chatId) ?: return@onMain null
    val frame = ui.transcript.frame ?: return@onMain null
    var found: TranscriptLinkTarget? = null
    loop@ for (i in 0u until frame.rowCount()) {
        val display = frame.display(i) ?: continue
        if (!display.text.contains(titlePart) && !display.copyText.contains(titlePart)) continue
        val placement = frame.placement(i) ?: continue
        val link = display.links.firstOrNull { it.scroller == null && it.url.contains(urlPart) } ?: continue
        found = TranscriptLinkTarget(
            text = display.text,
            url = link.url,
            rowY = placement.y,
            linkX = link.x,
            linkY = link.y,
            linkW = link.w,
            linkH = link.h,
            offset = ui.transcript.offset,
        )
        break@loop
    }
    found
}

/** Screen-space origin (px) of the transcript viewport (below the session header). */
fun ComposeTestRule.transcriptTopPx(): Float {
    val density = app().resources.displayMetrics.density
    val back = onNodeWithContentDescription("Back").fetchSemanticsNode().boundsInRoot
    // Header Row: 8dp vertical padding; the 48dp Back button sits inside it.
    return back.bottom + 8f * density
}

/** Scroll the transcript viewport to a fixed area without touching the composer. */
fun ComposeTestRule.swipeTranscript(down: Boolean = true) {
    val density = app().resources.displayMetrics.density
    val top = transcriptTopPx()
    val root = onRoot().fetchSemanticsNode().boundsInRoot
    val y0 = top + 120f * density
    val y1 = top + 360f * density
    onRoot().performTouchInput {
        val start = Offset(center.x, if (down) y0 else y1)
        val end = Offset(center.x, if (down) y1 else y0)
        swipe(start, end, durationMillis = 300)
    }
}
