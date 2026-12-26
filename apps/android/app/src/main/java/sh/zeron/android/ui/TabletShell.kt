package sh.zeron.android.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import sh.zeron.android.core.AppModel
import uniffi.zeron_core.SubagentState
import java.util.Base64

/** What the inspector column shows, a stack per session (iPad's inspector navigation). */
sealed interface InspectorPage {
    /** The companions list, scrolled to a section. */
    data class Companions(val section: CompanionSection?) : InspectorPage
    /** A terminal on `chat`'s host (a side chat's own; null: the inspector's session). */
    data class Terminal(val terminalId: String?, val chat: String? = null) : InspectorPage
    data class Subagent(val parent: String, val doc: String, val title: String, val running: Boolean) : InspectorPage
    data class SideChat(val id: String) : InspectorPage
}

/** Which way a folding feature separates the window (vertical: left/right, horizontal: top/bottom). */
enum class HingeAxis { Vertical, Horizontal }

/** A FoldingFeature's window coordinates in dp, from Jetpack WindowInfoTracker. */
data class FoldingHinge(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val axis: HingeAxis,
    val separating: Boolean,
)

/** A pane's rectangle in the shell's window (dp). */
internal data class PaneRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)

    fun intersects(hinge: FoldingHinge): Boolean =
        left < hinge.right && right > hinge.left && top < hinge.bottom && bottom > hinge.top
}

internal data class TabletShellPlan(val sidebar: PaneRect?, val main: PaneRect, val inspector: PaneRect?)

/**
 * Large-screen pane rectangles that avoid a folding feature/hinge. On a vertical
 * hinge the sidebar holds the left half and the session (and inspector) the right;
 * with no sidebar the session holds the left half and the inspector the right. On
 * a horizontal hinge the shell uses the larger hinge-free band (the top half for
 * a tabletop). Without a hinge, panes are the ordinary sidebar/main/inspector row.
 */
internal fun planTabletShell(
    width: Float,
    height: Float,
    hinge: FoldingHinge?,
    sidebarShown: Boolean,
    inspectorShown: Boolean,
    sidebarWidth: Float,
    inspectorWidth: Float = 400f,
): TabletShellPlan {
    if (width <= 0f || height <= 0f) {
        return TabletShellPlan(null, PaneRect(0f, 0f, width, height), null)
    }
    if (hinge == null) {
        return rowPlan(0f, height, 0f, width, sidebarShown, inspectorShown, sidebarWidth, inspectorWidth)
    }
    if (hinge.axis == HingeAxis.Horizontal) {
        val topEnd = hinge.top.coerceIn(0f, height)
        val bottomStart = hinge.bottom.coerceIn(0f, height)
        val topHeight = topEnd
        val bottomHeight = height - bottomStart
        val band = when {
            topHeight >= bottomHeight && topHeight > 0f -> 0f to topEnd
            bottomHeight > 0f -> bottomStart to height
            else -> 0f to height
        }
        return rowPlan(band.first, band.second, 0f, width, sidebarShown, inspectorShown, sidebarWidth, inspectorWidth)
    }
    val leftEnd = hinge.left.coerceIn(0f, width)
    val rightStart = hinge.right.coerceIn(0f, width)
    val leftWidth = leftEnd
    val rightWidth = width - rightStart
    // A hinge touching an edge leaves only one usable side; keep every pane there.
    if (leftWidth <= 0f && rightWidth <= 0f) {
        return rowPlan(0f, height, 0f, width, sidebarShown, inspectorShown, sidebarWidth, inspectorWidth)
    }
    if (leftWidth <= 0f) {
        return rowPlan(0f, height, rightStart, width, sidebarShown, inspectorShown, sidebarWidth, inspectorWidth)
    }
    if (rightWidth <= 0f) {
        return rowPlan(0f, height, 0f, leftEnd, sidebarShown, inspectorShown, sidebarWidth, inspectorWidth)
    }
    val sidebar = if (sidebarShown) PaneRect(0f, 0f, sidebarWidth.coerceIn(0f, leftWidth), height) else null
    if (!sidebarShown) {
        val main = PaneRect(0f, 0f, leftWidth, height)
        val inspector = if (inspectorShown) {
            PaneRect(rightStart, 0f, rightStart + inspectorWidth.coerceIn(0f, rightWidth), height)
        } else null
        return TabletShellPlan(null, main, inspector)
    }
    if (!inspectorShown) {
        return TabletShellPlan(sidebar, PaneRect(rightStart, 0f, width, height), null)
    }
    val inset = fitInspectorWidth(rightWidth, inspectorWidth)
    val mainRight = rightStart + (rightWidth - inset)
    return TabletShellPlan(
        sidebar,
        PaneRect(rightStart, 0f, mainRight, height),
        PaneRect(mainRight, 0f, width, height),
    )
}

private fun rowPlan(
    top: Float,
    bottom: Float,
    left: Float,
    right: Float,
    sidebarShown: Boolean,
    inspectorShown: Boolean,
    sidebarWidth: Float,
    inspectorWidth: Float,
): TabletShellPlan {
    val width = (right - left).coerceAtLeast(0f)
    val sidebar = if (sidebarShown) {
        PaneRect(left, top, left + sidebarWidth.coerceIn(0f, width), bottom)
    } else null
    val inspector = if (inspectorShown) {
        PaneRect(right - inspectorWidth.coerceIn(0f, width), top, right, bottom)
    } else null
    val mainLeft = sidebar?.right ?: left
    val mainRight = inspector?.left ?: right
    val main = PaneRect(minOf(mainLeft, mainRight), top, maxOf(mainLeft, mainRight), bottom)
    return TabletShellPlan(sidebar, main, inspector)
}

private fun fitInspectorWidth(available: Float, requested: Float): Float {
    if (available <= 0f) return 0f
    val max = if (available > 420f) available - 280f else available / 2f
    return requested.coerceIn(0f, max.coerceAtLeast(0f))
}

/**
 * The large-screen shell's state (iOS `SplitRootController`): the open
 * session, the sidebar's mode, the Settings dialog, and the inspector beside
 * the session holding its companions.
 */
@Stable
class TabletShellState {
    /** The session in the main column (null: the new-session page). */
    var selected by mutableStateOf<String?>(null)
        private set
    /** The user's sidebar (Ctrl+B); it also steps aside for the inspector on narrower screens. */
    var sidebar by mutableStateOf(true)
    /** The sidebar shows search instead of the sessions list. */
    var searching by mutableStateOf(false)
    /** The Settings dialog's first page, while it's up. */
    var settings by mutableStateOf<String?>(null)
    /** Bumped to rebuild (and focus) the new-session page. */
    var draftToken by mutableIntStateOf(0)
        private set
    /** The session whose companions the inspector holds. */
    var inspectorChat by mutableStateOf<String?>(null)
        private set
    val inspector = mutableStateListOf<InspectorPage>()
    val inspectorShown: Boolean get() = inspectorChat != null && inspector.isNotEmpty()

    fun select(id: String?) {
        selected = id
        // Another session came up: the open panel follows it.
        if (inspectorShown && inspectorChat != id) {
            if (id == null) hideInspector() else show(id, listOf(InspectorPage.Companions(null)))
        }
    }

    fun newSession() {
        select(null)
        draftToken++
    }

    /** The companions panel beside the session, or put away when it's already showing it. */
    fun toggleCompanions(chatId: String, section: CompanionSection?) {
        if (inspectorShown && inspectorChat == chatId && inspector.size == 1 && section == null) return hideInspector()
        show(chatId, listOf(InspectorPage.Companions(section)))
    }

    /** A companion screen in the inspector, over the session's panel so Back returns to it. */
    fun push(chatId: String, page: InspectorPage) {
        if (inspectorChat != chatId || inspector.isEmpty()) show(chatId, listOf(InspectorPage.Companions(null)))
        inspector.add(page)
    }

    fun pop() {
        if (inspector.size > 1) inspector.removeAt(inspector.lastIndex) else hideInspector()
    }

    fun hideInspector() {
        inspector.clear()
        inspectorChat = null
    }

    private fun show(chatId: String, pages: List<InspectorPage>) {
        inspectorChat = chatId
        inspector.clear()
        inspector.addAll(pages)
    }

    /** Serialized form for rememberSaveable: folds/rotation restore the same chat and inspector stack. */
    internal fun encode(): String = buildString {
        append("v1\n")
        append(shellEnc(selected)).append('\n')
        append(if (sidebar) "1" else "0").append('\n')
        append(if (searching) "1" else "0").append('\n')
        append(shellEnc(settings)).append('\n')
        append(draftToken).append('\n')
        append(shellEnc(inspectorChat)).append('\n')
        for (page in inspector) append("p ").append(encodeInspectorPage(page)).append('\n')
    }

    companion object {
        val Saver: Saver<TabletShellState, String> = Saver(
            save = { it.encode() },
            restore = { decode(it) },
        )

        internal fun decode(raw: String): TabletShellState? {
            val lines = raw.split('\n')
            if (lines.firstOrNull() != "v1" || lines.size < 7) return null
            val state = TabletShellState()
            state.selected = shellDec(lines[1])
            state.sidebar = lines[2] == "1"
            state.searching = lines[3] == "1"
            state.settings = shellDec(lines[4])
            state.draftToken = lines[5].toIntOrNull() ?: 0
            state.inspectorChat = shellDec(lines[6])
            state.inspector.clear()
            for (line in lines.drop(7)) {
                if (line.isEmpty()) continue
                val parts = line.split(' ')
                if (parts.firstOrNull() != "p") return null
                val page = decodeInspectorPage(parts.drop(1)) ?: return null
                state.inspector.add(page)
            }
            return state
        }
    }
}

private fun shellEnc(s: String?): String =
    if (s == null) "-" else "~" + Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray(Charsets.UTF_8))

private fun shellDec(s: String): String? = when {
    s == "-" -> null
    s.startsWith("~") -> runCatching {
        String(Base64.getUrlDecoder().decode(s.substring(1)), Charsets.UTF_8)
    }.getOrNull()
    else -> null
}

private fun encodeInspectorPage(page: InspectorPage): String = when (page) {
    is InspectorPage.Companions -> listOf("c", shellEnc(page.section?.name)).joinToString(" ")
    is InspectorPage.Terminal -> listOf("t", shellEnc(page.terminalId), shellEnc(page.chat)).joinToString(" ")
    is InspectorPage.Subagent -> listOf("s", shellEnc(page.parent), shellEnc(page.doc), shellEnc(page.title), if (page.running) "1" else "0").joinToString(" ")
    is InspectorPage.SideChat -> listOf("i", shellEnc(page.id)).joinToString(" ")
}

private fun decodeInspectorPage(parts: List<String>): InspectorPage? = when (parts.firstOrNull()) {
    "c" -> {
        val section = shellDec(parts.getOrNull(1) ?: "-")?.let { name -> CompanionSection.entries.firstOrNull { it.name == name } }
        InspectorPage.Companions(section)
    }
    "t" -> InspectorPage.Terminal(shellDec(parts.getOrNull(1) ?: "-"), shellDec(parts.getOrNull(2) ?: "-"))
    "s" -> {
        val parent = shellDec(parts.getOrNull(1) ?: "-") ?: return null
        val doc = shellDec(parts.getOrNull(2) ?: "-") ?: return null
        val title = shellDec(parts.getOrNull(3) ?: "-") ?: "Subagent"
        InspectorPage.Subagent(parent, doc, title, parts.getOrNull(4) == "1")
    }
    "i" -> shellDec(parts.getOrNull(1) ?: "-")?.let { InspectorPage.SideChat(it) }
    else -> null
}

/**
 * Zeron on a large screen (iPad's split): the phone's Sessions page as a
 * sidebar (with its bottom bar), the open session — or the new-session page —
 * in the main column, and the session's companions in an inspector column
 * beside it. Narrower screens let the sidebar step aside while the inspector
 * shows.
 */
@Composable
private fun ShellMain(shell: TabletShellState, session: @Composable (String) -> Unit, draft: @Composable () -> Unit) {
    val id = shell.selected
    if (id != null) {
        key(id) { session(id) }
    } else {
        key(shell.draftToken) { draft() }
    }
}

@Composable
private fun ShellInspector(shell: TabletShellState, page: @Composable (chatId: String, page: InspectorPage) -> Unit) {
    val chat = shell.inspectorChat
    val top = shell.inspector.lastOrNull()
    if (chat != null && top != null) {
        // Pushed pages slide in from the trailing edge, popped ones back out.
        AnimatedContent(
            shell.inspector.size to top,
            transitionSpec = {
                val forward = targetState.first >= initialState.first
                (slideInHorizontally { if (forward) it else -it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (forward) -it / 3 else it } + fadeOut())
            },
            label = "inspector",
        ) { (_, p) -> page(chat, p) }
    }
}

@Composable
fun TabletShell(
    model: AppModel,
    shell: TabletShellState,
    roomy: Boolean,
    windowWidth: Dp,
    windowHeight: Dp,
    hinge: FoldingHinge?,
    sidebarWidth: Dp,
    sidebar: @Composable () -> Unit,
    session: @Composable (String) -> Unit,
    draft: @Composable () -> Unit,
    page: @Composable (chatId: String, page: InspectorPage) -> Unit,
) {
    val sidebarShown = shell.sidebar && !(shell.inspectorShown && !roomy)
    // Back steps through the inspector's pages and the sidebar's search before leaving.
    androidx.activity.compose.BackHandler(shell.inspectorShown) { shell.pop() }
    androidx.activity.compose.BackHandler(!shell.inspectorShown && shell.searching) { shell.searching = false }
    if (hinge == null) {
        Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            AnimatedVisibility(sidebarShown, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                Row(Modifier.fillMaxHeight()) {
                    // About a phone's width, so the rows read as they do on a phone.
                    Box(Modifier.width(sidebarWidth).fillMaxHeight()) { sidebar() }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight()) { ShellMain(shell, session, draft) }
            AnimatedVisibility(
                shell.inspectorShown,
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut(),
            ) {
                Row(Modifier.fillMaxHeight()) {
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(Modifier.width(400.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                        ShellInspector(shell, page)
                    }
                }
            }
        }
        return
    }
    // A folding feature/hinge is present: place every pane on one side of it.
    val plan = planTabletShell(
        width = windowWidth.value,
        height = windowHeight.value,
        hinge = hinge,
        sidebarShown = sidebarShown,
        inspectorShown = shell.inspectorShown,
        sidebarWidth = sidebarWidth.value,
    )
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        plan.sidebar?.takeIf { it.width > 0f }?.let { rect ->
            Box(Modifier.offset(rect.left.dp, rect.top.dp).size(rect.width.dp, rect.height.dp)) {
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxHeight()) { sidebar() }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
        Box(Modifier.offset(plan.main.left.dp, plan.main.top.dp).size(plan.main.width.dp, plan.main.height.dp)) {
            ShellMain(shell, session, draft)
        }
        plan.inspector?.takeIf { it.width > 0f }?.let { rect ->
            Box(Modifier.offset(rect.left.dp, rect.top.dp).size(rect.width.dp, rect.height.dp)) {
                Row(Modifier.fillMaxSize()) {
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                        ShellInspector(shell, page)
                    }
                }
            }
        }
    }
}

/** One inspector page: the companions list, or a companion screen pushed over it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InspectorPageContent(model: AppModel, shell: TabletShellState, chatId: String, page: InspectorPage) {
    when (page) {
        is InspectorPage.Companions -> Column(Modifier.fillMaxSize()) {
            val c = rememberCompanions(model, chatId)
            val title = model.row(chatId)?.let { if (it.parentChatId != null) childHeading(it) else it.title } ?: "Session"
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    CompanionsSubtitle(c)
                }
                TonalCircleButton(sh.zeron.android.design.ZIcons.Close, "Close", onClick = shell::hideInspector, size = 44.dp, container = MaterialTheme.colorScheme.surfaceContainerHighest)
            }
            Spacer(Modifier.size(8.dp))
            CompanionsContent(
                model,
                chatId,
                title,
                page.section,
                dismissThen = { it() },
                onOpenSubagent = { a ->
                    a.docId?.let { doc -> shell.push(chatId, InspectorPage.Subagent(chatId, doc, a.title, a.state == SubagentState.RUNNING)) }
                },
                onOpenSideChat = { id -> shell.push(chatId, InspectorPage.SideChat(id)) },
                onOpenTerminal = { tab -> shell.push(chatId, InspectorPage.Terminal(tab?.ref?.id)) },
                showTitle = false,
                modifier = Modifier.weight(1f),
            )
        }
        is InspectorPage.Terminal -> TerminalScreen(model, page.chat ?: chatId, terminalId = page.terminalId, onBack = shell::pop, raiseKeyboard = false)
        is InspectorPage.Subagent -> SubagentScreen(
            model,
            parentId = page.parent,
            docId = page.doc,
            title = page.title,
            running = page.running,
            onBack = shell::pop,
            onOpenSubagent = { parent, doc, title, running -> shell.push(chatId, InspectorPage.Subagent(parent, doc, title, running)) },
        )
        // A side chat beside its parent; its own companions use the sheet.
        is InspectorPage.SideChat -> SessionScreen(
            model,
            page.id,
            onBack = shell::pop,
            onOpenSideChat = { id -> shell.push(chatId, InspectorPage.SideChat(id)) },
            onOpenChat = shell::select,
            onOpenTerminal = { chat, terminal -> shell.push(chatId, InspectorPage.Terminal(terminal, chat)) },
            onOpenSubagent = { parent, doc, title, running -> shell.push(chatId, InspectorPage.Subagent(parent, doc, title, running)) },
        )
    }
}
