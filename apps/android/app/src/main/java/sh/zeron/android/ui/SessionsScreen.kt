package sh.zeron.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import androidx.compose.runtime.DisposableEffect
import sh.zeron.android.core.SessionDropTarget
import sh.zeron.android.core.sourceTargetFor
import sh.zeron.android.core.projectGroups
import sh.zeron.android.core.BotChildRow
import sh.zeron.android.core.BotRow
import sh.zeron.android.core.BotRowState
import sh.zeron.android.core.listsAmongChats
import sh.zeron.android.design.BotWash
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Switch
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import sh.zeron.android.core.ActivityList
import sh.zeron.android.core.AppModel
import sh.zeron.android.core.listsAmongArchived
import sh.zeron.android.design.HarnessMark
import sh.zeron.android.design.LocalDarkTheme
import sh.zeron.android.design.ProjectColors
import sh.zeron.android.design.ZIcon
import sh.zeron.android.design.ZIcons
import uniffi.zeron_core.ChatIndicator
import uniffi.zeron_core.ConnectivityState
import uniffi.zeron_core.PullRequestState
import uniffi.zeron_core.SessionRow
import uniffi.zeron_core.WorkspaceSnapshot

private val SEARCH_BAR_HEIGHT = 56.dp

/**
 * The Material 3 search bar on top of the list, as Gmail has it: the list's
 * options behind the leading menu, "Search sessions" opening search, voice
 * when a host can take a call, and the account's avatar opening Settings.
 */
@Composable
private fun SessionsSearchBar(
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    account: String,
    actions: @Composable RowScope.() -> Unit,
    menu: @Composable (open: Boolean, dismiss: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Surface(
        onClick = onSearch,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
            .fillMaxWidth()
            .height(SEARCH_BAR_HEIGHT)
            .semantics { contentDescription = "Search sessions" },
    ) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                IconButton(onClick = { open = true }) { ZIcon(ZIcons.Menu, "Session options", Modifier.size(24.dp)) }
                menu(open) { open = false }
            }
            Text(
                "Search sessions",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            actions()
            // The account, Settings behind it (Google apps' avatar).
            Box(
                Modifier
                    .padding(start = 4.dp, end = 8.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClickLabel = "Settings", onClick = onSettings)
                    .semantics { contentDescription = "Settings, $account" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    account.trim().take(1).uppercase().ifEmpty { "Z" },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

private enum class Filter(val label: String) { All("All"), NeedsYou("Needs you"), Working("Working"), Pinned("Pinned") }

/** "2 working · 1 needs you" — the live summary beside New session. */
fun liveSummary(ws: WorkspaceSnapshot): String? {
    val (working, awaiting) = liveCounts(ws)
    val parts = listOfNotNull(
        if (working > 0) "$working working" else null,
        if (awaiting > 0) "$awaiting need${if (awaiting == 1) "s" else ""} you" else null,
    )
    return parts.joinToString(" · ").ifEmpty { null }
}

private fun frontRows(ws: WorkspaceSnapshot): List<SessionRow> {
    val seen = HashSet<String>()
    return (ws.front.pinned + ws.front.sections.flatMap { it.sessions } + ws.front.recent)
        .filter { listsAmongChats(it) && seen.add(it.id) }
}

private fun liveCounts(ws: WorkspaceSnapshot): Pair<Int, Int> {
    val rows = frontRows(ws)
    return rows.count { it.indicator == ChatIndicator.WORKING || it.indicator == ChatIndicator.WAITING } to rows.count { it.indicator == ChatIndicator.AWAITING_INPUT }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SessionsScreen(
    model: AppModel,
    onOpen: (String) -> Unit,
    onOpenBot: (String) -> Unit = {},
    onArchived: () -> Unit,
    selected: String? = null,
    onSearch: () -> Unit = {},
    onSettings: () -> Unit = {},
    /** Inside the search bar, before the avatar (voice, when a host can take a call). */
    searchActions: @Composable RowScope.() -> Unit = {},
) {
    val workspace by model.workspace.collectAsState()
    val connectivity by model.connectivity.collectAsState()
    val groupByProject by model.groupByProject.collectAsState()
    val collapsedGroups by model.collapsed.collectAsState()
    val bots by model.bots.collectAsState()
    val activityOn by model.activityOn.collectAsState()
    val activityWorkingShelf by model.activityWorkingShelf.collectAsState()
    val activityOpenShelves by model.activityOpenShelves.collectAsState()
    var showActivitySettings by remember { mutableStateOf(false) }
    var archivedShown by rememberSaveable { mutableStateOf(ActivityList.ARCHIVED_FIRST) }
    var expandedBots by remember { mutableStateOf(setOf<String>()) }
    var makingBot by remember { mutableStateOf<String?>(null) }
    // Groups opened whole past their first five (Desktop's pager, issue #835):
    // held for the process, as the collapsed groups are not (they persist).
    var expandedPagers by remember { mutableStateOf<Set<String>>(emptySet()) }
    val togglePager: (String) -> Unit = { gid ->
        expandedPagers = if (gid in expandedPagers) expandedPagers - gid else expandedPagers + gid
    }
    var filter by rememberSaveable { mutableStateOf(Filter.All) }
    val scope = rememberCoroutineScope()
    var newSection by remember { mutableStateOf<String?>(null) }
    var renameSection by remember { mutableStateOf<uniffi.zeron_core.SectionView?>(null) }
    var reorder by remember { mutableStateOf(false) }
    val drag = remember { SessionDragController() }
    LaunchedEffect(filter, activityOn) { drag.cancel() }
    var refreshing by remember { mutableStateOf(false) }
    val pull = rememberPullToRefreshState()
    val ws = workspace
    val counts = remember(ws) { ws?.let { liveCounts(it) } ?: (0 to 0) }

    val subtitle = when {
        connectivity?.state == ConnectivityState.OFFLINE -> "Offline"
        connectivity?.state == ConnectivityState.RECONNECTING -> "Reconnecting…"
        model.isDemo -> "Demo workspace"
        // Who's signed in belongs in Settings, not over the list.
        else -> null
    }

    // "New section…" from a row's Move menu files that row into it. Remembered: every row
    // takes `actions`, so a fresh instance per recomposition re-composes every visible row.
    val userSections = ws?.front?.sections
    val actions = remember(model, onOpen, selected, userSections) {
        RowActions(
            model = model,
            onOpen = onOpen,
            archive = { row -> model.archive(row.id) },
            sections = userSections.orEmpty().map { it.id to it.name },
            newSection = { chatId -> newSection = chatId ?: "" },
            selected = selected,
            drag = drag,
        )
    }

    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    // The search bar slides away while the list scrolls down and comes back on the way up (Gmail's).
    val barSpace = with(density) { (SEARCH_BAR_HEIGHT + 16.dp).toPx() + WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
    var barHidden by remember { mutableFloatStateOf(0f) }
    var rootTop by remember { mutableFloatStateOf(0f) }
    val barScroll = remember(barSpace) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                barHidden = (barHidden - available.y).coerceIn(0f, barSpace)
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    // Back at the top it's always there.
    val atTop by remember { derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset < 8 } }
    LaunchedEffect(atTop) { if (atTop) barHidden = 0f }
    val dropLineColor = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize().nestedScroll(barScroll).onGloballyPositioned { rootTop = it.boundsInWindow().top }) {
        sh.zeron.android.design.WallpaperHero(
            model.wallpaper,
            scrollFade = {
                if (list.firstVisibleItemIndex > 0) 0f
                else 1f - list.firstVisibleItemScrollOffset / (with(density) { 400.dp.toPx() })
            },
        )
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                scope.launch {
                    model.refresh()
                    refreshing = false
                }
            },
            state = pull,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pull,
                    isRefreshing = refreshing,
                    modifier = Modifier.align(Alignment.TopCenter).padding(WindowInsets.statusBars.asPaddingValues()),
                )
            },
        ) {
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + SEARCH_BAR_HEIGHT + 16.dp, bottom = 112.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                // Only when there's something to say: offline, reconnecting, the demo.
                if (subtitle != null) {
                    item("status") {
                        val offline = connectivity?.state == ConnectivityState.OFFLINE
                        Row(
                            Modifier
                                .padding(start = 28.dp, end = 16.dp, top = 4.dp)
                                .then(if (offline) Modifier.clickable(onClickLabel = "Try again") { scope.launch { model.refresh() } } else Modifier),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (offline) {
                                ZIcon(ZIcons.Offline, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                if (offline) "$subtitle · Tap to retry" else subtitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (offline) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                item("filters") {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (f in Filter.entries) {
                            Pill(
                                f.label,
                                filter == f,
                                onClick = { filter = f },
                                count = when (f) {
                                    Filter.NeedsYou -> counts.second
                                    Filter.Working -> counts.first
                                    else -> null
                                },
                            )
                        }
                    }
                }
                if (ws == null) return@LazyColumn
                val front = ws.front
                // Bot conversations and their threads belong to the Bots section,
                // never the ordinary Pinned / section / Chats lists (iOS
                // `listsAmongChats`).
                val pinned = front.pinned.filter(::listsAmongChats)
                val recent = front.recent.filter(::listsAmongChats)
                val archivedRows = ws.archived.filter(::listsAmongArchived)
                val nowMs = System.currentTimeMillis()
                val activityPage = if (activityOn) {
                    ActivityList.page(
                        rows = (recent + front.sections.flatMap { it.sessions }).filter(::listsAmongChats),
                        workingShelf = activityWorkingShelf,
                        nowMs = nowMs,
                    )
                } else null
                if (filter == Filter.All) {
                    botsSection(
                        bots = bots,
                        collapsed = "bots" in collapsedGroups,
                        onToggle = { model.setGroupCollapsed("bots", "bots" !in collapsedGroups) },
                        expanded = expandedBots,
                        onExpand = { expandedBots = expandedBots + it },
                        makingBot = makingBot,
                        onOpenBot = onOpenBot,
                        onOpenChild = onOpen,
                        onNewConversation = { bot ->
                            if (makingBot != null) return@botsSection
                            makingBot = bot.id
                            scope.launch {
                                val id = model.newBotConversation(bot.id)
                                makingBot = null
                                if (id != null) {
                                    model.refreshWorkspace()
                                    onOpen(id)
                                } else {
                                    model.toast("Couldn't start a conversation with ${bot.name}.")
                                }
                            }
                        },
                    )
                }
                when (filter) {
                    Filter.All -> if (activityOn && activityPage != null) {
                        if (pinned.isNotEmpty()) {
                            val pinnedDecorations = pinned.associate { it.id to ActivityList.decorate(it, nowMs) }
                            group(
                                "pinned", "Pinned", pinned, actions,
                                collapsed = "pinned" in collapsedGroups,
                                onToggle = { model.setGroupCollapsed("pinned", "pinned" !in collapsedGroups) },
                                pagerExpanded = "pinned" in expandedPagers,
                                onTogglePager = { togglePager("pinned") },
                                menu = listOf(MenuAction("Reorder…", ZIcons.Sort) { reorder = true }),
                                decorations = pinnedDecorations,
                                activity = true,
                                draggable = true,
                                drop = SessionDropGroup("pinned", SessionDropTarget.Pinned, pinned.map { it.id }),
                            )
                        }
                        if (activityPage.list.isNotEmpty()) {
                            group(
                                ActivityList.Section.LIST, "Activity", activityPage.list.map { it.row }, actions,
                                collapsed = ActivityList.Section.LIST in collapsedGroups,
                                onToggle = { model.setGroupCollapsed(ActivityList.Section.LIST, ActivityList.Section.LIST !in collapsedGroups) },
                                decorations = activityPage.decorations,
                                activity = true,
                                draggable = true,
                            )
                        }
                        if (activityPage.working.isNotEmpty()) {
                            group(
                                ActivityList.Section.WORKING, "Working", activityPage.working.map { it.row }, actions,
                                collapsed = ActivityList.Section.WORKING !in activityOpenShelves,
                                onToggle = { model.setActivityShelfOpen(ActivityList.Section.WORKING, ActivityList.Section.WORKING !in activityOpenShelves) },
                                decorations = activityPage.decorations,
                                activity = true,
                                draggable = true,
                            )
                        }
                        if (activityPage.asleep.isNotEmpty()) {
                            group(
                                ActivityList.Section.ASLEEP, "Asleep", activityPage.asleep.map { it.row }, actions,
                                collapsed = ActivityList.Section.ASLEEP !in activityOpenShelves,
                                onToggle = { model.setActivityShelfOpen(ActivityList.Section.ASLEEP, ActivityList.Section.ASLEEP !in activityOpenShelves) },
                                decorations = activityPage.decorations,
                                activity = true,
                                draggable = true,
                            )
                        }
                        if (archivedRows.isNotEmpty()) {
                            activityArchivedShelf(
                                model, archivedRows,
                                open = ActivityList.Section.ARCHIVED in activityOpenShelves,
                                onToggle = { model.setActivityShelfOpen(ActivityList.Section.ARCHIVED, ActivityList.Section.ARCHIVED !in activityOpenShelves) },
                                shown = archivedShown,
                                onShowMore = { archivedShown += ActivityList.ARCHIVED_STEP },
                                onOpen = onOpen,
                            )
                        }
                    } else {
                        if (pinned.isNotEmpty()) {
                            group(
                                "pinned", "Pinned", pinned, actions,
                                collapsed = "pinned" in collapsedGroups,
                                onToggle = { model.setGroupCollapsed("pinned", "pinned" !in collapsedGroups) },
                                pagerExpanded = "pinned" in expandedPagers,
                                onTogglePager = { togglePager("pinned") },
                                menu = listOf(MenuAction("Reorder…", ZIcons.Sort) { reorder = true }),
                                draggable = true,
                                drop = SessionDropGroup("pinned", SessionDropTarget.Pinned, pinned.map { it.id }),
                            )
                        }
                        for (section in front.sections) {
                            val rows = section.sessions.filter(::listsAmongChats)
                            if (rows.isEmpty()) continue
                            group(
                                section.id, section.name, rows, actions,
                                collapsed = section.collapsed,
                                onToggle = { model.setSectionCollapsed(section.id, !section.collapsed) },
                                pagerExpanded = section.id in expandedPagers,
                                onTogglePager = { togglePager(section.id) },
                                menu = listOf(
                                    MenuAction("Rename section…", ZIcons.Rename) { renameSection = section },
                                    MenuAction("Delete section", ZIcons.Delete, destructive = true) { model.deleteSection(section.id) },
                                ),
                                draggable = true,
                                drop = SessionDropGroup(section.id, SessionDropTarget.Section(section.id), rows.map { it.id }),
                            )
                        }
                        if (groupByProject) {
                            // Checkouts of one repository together; project-less sessions per device.
                            for (g in projectGroups(recent, ws.projects)) {
                                group(
                                    g.id, g.name, g.sessions, actions,
                                    collapsed = g.id in collapsedGroups,
                                    onToggle = { model.setGroupCollapsed(g.id, g.id !in collapsedGroups) },
                                    pagerExpanded = g.id in expandedPagers,
                                    onTogglePager = { togglePager(g.id) },
                                    draggable = true,
                                )
                            }
                        } else if (recent.isNotEmpty()) {
                            group(
                                "recent", "Chats", recent, actions,
                                collapsed = "recent" in collapsedGroups,
                                onToggle = { model.setGroupCollapsed("recent", "recent" !in collapsedGroups) },
                                pagerExpanded = "recent" in expandedPagers,
                                onTogglePager = { togglePager("recent") },
                                draggable = true,
                                drop = SessionDropGroup("recent", SessionDropTarget.Recent, recent.map { it.id }),
                            )
                        }
                    }
                    Filter.NeedsYou -> group("f", null, frontRows(ws).filter { it.indicator == ChatIndicator.AWAITING_INPUT }, actions)
                    Filter.Working -> group("f", null, frontRows(ws).filter { it.indicator == ChatIndicator.WORKING || it.indicator == ChatIndicator.WAITING }, actions)
                    Filter.Pinned -> group(
                        "f", null, pinned, actions,
                        draggable = true,
                        drop = SessionDropGroup("f", SessionDropTarget.Pinned, pinned.map { it.id }),
                    )
                }
                val empty = when (filter) {
                    Filter.All -> {
                        val noChats = pinned.isEmpty() && front.sections.all { it.sessions.none(::listsAmongChats) } && recent.isEmpty()
                        if (activityOn) noChats && archivedRows.isEmpty() else noChats
                    }
                    Filter.NeedsYou -> counts.second == 0
                    Filter.Working -> counts.first == 0
                    Filter.Pinned -> pinned.isEmpty()
                }
                if (empty) item("empty") { EmptyState(filter) }
            }
        }
        StatusBarScrim(list)
        SessionsSearchBar(
            onSearch = onSearch,
            onSettings = onSettings,
            account = model.accountName,
            actions = searchActions,
            menu = { open, dismiss ->
                GroupedActionMenu(
                    open,
                    dismiss,
                    groups = listOf(
                        listOf(
                            MenuAction("Activity", ZIcons.List, checked = activityOn) { model.setActivityOn(!activityOn) },
                            MenuAction("Activity settings…", ZIcons.Settings) { showActivitySettings = true },
                        ),
                        buildList {
                            if (!activityOn) add(MenuAction("New section…", ZIcons.Folder) { newSection = "" })
                            add(MenuAction("Collapse all", ZIcons.Collapse) {
                                val front = ws?.front ?: return@MenuAction
                                for (section in front.sections) if (!section.collapsed) model.setSectionCollapsed(section.id, true)
                                if (activityOn) {
                                    listOf("bots", "pinned", ActivityList.Section.LIST).forEach { model.setGroupCollapsed(it, true) }
                                    model.closeActivityShelves()
                                } else {
                                    val local = listOf("bots", "pinned", "recent") +
                                        if (groupByProject) projectGroups(front.recent.filter(::listsAmongChats), ws.projects).map { it.id } else emptyList()
                                    local.forEach { model.setGroupCollapsed(it, true) }
                                }
                            })
                            if (!activityOn) add(MenuAction("Group by project", ZIcons.Project, checked = groupByProject) { model.setGroupByProject(!groupByProject) })
                        },
                        listOf(MenuAction("Archived", ZIcons.Archive, onClick = onArchived)),
                    ),
                )
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .graphicsLayer { translationY = -barHidden },
        )
        val lineY = drag.dropLineY(drag.drag?.drop)?.minus(rootTop)
        if (lineY != null) {
            Canvas(Modifier.fillMaxSize().zIndex(3f)) {
                val inset = 28.dp.toPx()
                drawLine(
                    color = dropLineColor,
                    start = Offset(inset, lineY),
                    end = Offset(size.width - inset, lineY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }

    newSection?.let { chatId ->
        TextPromptDialog("New section", "", "Create", ZIcons.Folder, onDismiss = { newSection = null }) { name ->
            val id = model.createSection(name)
            if (id != null && chatId.isNotEmpty()) model.move(chatId, id)
        }
    }
    renameSection?.let { section ->
        TextPromptDialog("Rename section", section.name, "Rename", ZIcons.Rename, onDismiss = { renameSection = null }) { name ->
            model.renameSection(section.id, name)
        }
    }
    if (reorder && ws != null) PinReorderSheet(model, ws.front.pinned.filter(::listsAmongChats)) { reorder = false }
    if (showActivitySettings) ActivitySettingsSheet(model) { showActivitySettings = false }
}

/** What a session row can do, shared by every group on the page. */
class RowActions(
    val model: AppModel,
    val onOpen: (String) -> Unit,
    val archive: (SessionRow) -> Unit,
    /** User sections a row can move to (id, name). */
    val sections: List<Pair<String, String>>,
    /** Prompt for a new section, filing `chatId` into it (null: just create). */
    val newSection: (String?) -> Unit,
    /** The chat open beside the list (large screens). */
    val selected: String? = null,
    /** Long-press drag-and-drop geometry for Home (null on search, where drops are not allowed). */
    val drag: SessionDragController? = null,
)

/** How many of a group's rows show before the rest fold under its pager: Desktop's first five (issue #835). */
internal const val GROUP_SHOWN_WHEN_COLLAPSED = 5

/** A group's foot row: "Show N more" folded, "Show less" opened whole (Desktop's pager), or none when all fit. */
internal enum class GroupPager { MORE, LESS, NONE }

internal fun groupPager(rowCount: Int, expanded: Boolean): GroupPager = when {
    rowCount <= GROUP_SHOWN_WHEN_COLLAPSED -> GroupPager.NONE
    expanded -> GroupPager.LESS
    else -> GroupPager.MORE
}

@Composable
private fun LazyItemScope.GroupHeader(
    title: String,
    count: Int,
    collapsed: Boolean,
    onToggle: (() -> Unit)?,
    menu: List<MenuAction>,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.animateItem().then(modifier)) {
        Row(
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = { onToggle?.invoke() },
                    onLongClick = if (menu.isNotEmpty()) ({ open = true }) else null,
                )
                .padding(start = 28.dp, end = 12.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                Text("$count", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (menu.isNotEmpty()) {
                IconButton(onClick = { open = true }, modifier = Modifier.size(32.dp)) {
                    ZIcon(ZIcons.More, "$title options", Modifier.size(18.dp))
                }
            }
            if (onToggle != null) {
                IconButton(onClick = onToggle, modifier = Modifier.size(32.dp)) {
                    ZIcon(if (collapsed) ZIcons.ChevronDown else ZIcons.ChevronUp, if (collapsed) "Expand" else "Collapse", Modifier.size(18.dp))
                }
            }
        }
        Box(Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 20.dp)) { ActionMenu(open, { open = false }, menu) }
    }
}

private fun LazyListScope.group(
    id: String,
    title: String?,
    rows: List<SessionRow>,
    actions: RowActions,
    collapsed: Boolean = false,
    onToggle: (() -> Unit)? = null,
    pagerExpanded: Boolean = false,
    onTogglePager: (() -> Unit)? = null,
    menu: List<MenuAction> = emptyList(),
    decorations: Map<String, ActivityList.Decoration> = emptyMap(),
    activity: Boolean = false,
    draggable: Boolean = false,
    drop: SessionDropGroup? = null,
) {
    if (title != null) {
        item("h-$id") {
            val drag = actions.drag
            if (drop != null && drag != null) {
                DisposableEffect(drop) {
                    drag.bindGroup(drop)
                    onDispose {
                        drag.unbindGroup(drop.id)
                        drag.unregisterHeader(drop.id)
                    }
                }
            }
            val dropping = drag?.drag?.drop
            val atHeader = dropping != null && dropping.groupId == drop?.id && dropping.anchorRowId == null
            GroupHeader(
                title, rows.size, collapsed, onToggle, menu,
                modifier = Modifier
                    .onGloballyPositioned { if (drop != null && drag != null) drag.registerHeader(drop.id, it.boundsInWindow()) }
                    .then(
                        if (atHeader) Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        else Modifier,
                    ),
            )
        }
    } else {
        item("h-$id") {
            val drag = actions.drag
            if (drop != null && drag != null) {
                DisposableEffect(drop) {
                    drag.bindGroup(drop)
                    onDispose {
                        drag.unbindGroup(drop.id)
                        drag.unregisterHeader(drop.id)
                    }
                }
            }
            Box(
                Modifier
                    .height(8.dp)
                    .fillMaxWidth()
                    .onGloballyPositioned { if (drop != null && drag != null) drag.registerHeader(drop.id, it.boundsInWindow()) },
            )
        }
    }
    if (collapsed) return
    val pager = if (onTogglePager != null) groupPager(rows.size, pagerExpanded) else GroupPager.NONE
    val shownRows = if (pager == GroupPager.MORE) rows.take(GROUP_SHOWN_WHEN_COLLAPSED) else rows
    itemsIndexed(shownRows, key = { _, r -> "$id/${r.id}" }) { i, row ->
        val dragging = actions.drag?.drag?.rowId == row.id
        Box(
            Modifier
                .animateItem()
                .zIndex(if (dragging) 1f else 0f)
                .padding(horizontal = 16.dp)
                .padding(bottom = ListItemDefaults.SegmentedGap),
        ) {
            SwipeableSessionRow(
                row, i, shownRows.size, actions, decorations[row.id], activity,
                rowGroupId = id, draggable = draggable,
            )
        }
    }
    if (pager != GroupPager.NONE) {
        item("pager-$id") {
            GroupPagerRow(pager, rows.size - GROUP_SHOWN_WHEN_COLLAPSED, onTogglePager!!)
        }
    }
}

/** Activity's Archived shelf: folded until opened, ten rows then 25 more a tap (iOS's shelf). */
private fun LazyListScope.activityArchivedShelf(
    model: AppModel,
    rows: List<SessionRow>,
    open: Boolean,
    onToggle: () -> Unit,
    shown: Int,
    onShowMore: () -> Unit,
    onOpen: (String) -> Unit,
) {
    item("h-${ActivityList.Section.ARCHIVED}") {
        GroupHeader("Archived", rows.size, collapsed = !open, onToggle = onToggle, menu = emptyList())
    }
    if (!open) return
    val visible = rows.take(shown)
    itemsIndexed(visible, key = { _, r -> "${ActivityList.Section.ARCHIVED}/${r.id}" }) { i, row ->
        Box(Modifier.animateItem().padding(horizontal = 16.dp).padding(bottom = ListItemDefaults.SegmentedGap)) {
            ArchivedRow(model, row, i, visible.size, onOpen)
        }
    }
    if (rows.size > visible.size) {
        item("pager-${ActivityList.Section.ARCHIVED}") {
            GroupPagerRow(GroupPager.MORE, rows.size - visible.size, onShowMore)
        }
    }
}

/** "Show N more" / "Show less": Desktop's pager — its chevron first, its words quiet (issue #835). */
@Composable
private fun GroupPagerRow(pager: GroupPager, moreCount: Int, onClick: () -> Unit) {
    val label = if (pager == GroupPager.LESS) "Show less" else "Show $moreCount more"
    val icon = if (pager == GroupPager.LESS) ZIcons.ChevronUp else ZIcons.ChevronDown
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(start = 28.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZIcon(icon, label, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Swipe right to pin (or unpin), left to archive — or, in Activity, Sleep/Wake. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SwipeableSessionRow(
    row: SessionRow,
    index: Int,
    count: Int,
    actions: RowActions,
    decoration: ActivityList.Decoration? = null,
    activity: Boolean = false,
    rowGroupId: String = "",
    draggable: Boolean = false,
) {
    val state = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    val shape = segmentedShapes(index, count).shape
    var sleepSheet by remember { mutableStateOf(false) }
    var customSleep by remember { mutableStateOf(false) }
    val asleep = row.sleepUntilMs != null
    val drag = actions.drag
    val dragState = drag?.drag
    val dragging = dragState?.rowId == row.id
    Box(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (draggable && rowGroupId.isNotEmpty() && drag != null) {
                    drag.registerRow(row.id, rowGroupId, coords.boundsInWindow())
                }
            },
    ) {
        DisposableEffect(row.id) { onDispose { drag?.unregisterRow(row.id) } }
        SwipeToDismissBox(
            state = state,
        onDismiss = {
            when (it) {
                SwipeToDismissBoxValue.EndToStart -> if (activity) {
                    if (asleep) {
                        actions.model.wake(row.id)
                        scope.launch { state.reset() }
                    } else {
                        scope.launch { state.reset() }
                        sleepSheet = true
                    }
                } else {
                    actions.archive(row)
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    actions.model.setPinned(row.id, !row.pinned)
                    scope.launch { state.reset() }
                }
                else -> Unit
            }
        },
        backgroundContent = {
            if (dragging) {
                Box(Modifier.fillMaxSize())
            } else {
                val pinning = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                val icon = when {
                    pinning -> ZIcons.Pin
                    activity && asleep -> ZIcons.Sun
                    activity -> ZIcons.Moon
                    else -> ZIcons.Archive
                }
                val label = when {
                    pinning -> if (row.pinned) "Unpin" else "Pin"
                    activity && asleep -> "Wake"
                    activity -> "Sleep"
                    else -> "Archive"
                }
                val container = when {
                    pinning -> MaterialTheme.colorScheme.secondaryContainer
                    activity -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.tertiaryContainer
                }
                val content = when {
                    pinning -> MaterialTheme.colorScheme.onSecondaryContainer
                    activity -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onTertiaryContainer
                }
                Surface(Modifier.fillMaxSize(), shape = shape, color = container) {
                    Box(
                        Modifier.padding(horizontal = 28.dp),
                        contentAlignment = if (pinning) Alignment.CenterStart else Alignment.CenterEnd,
                    ) {
                        ZIcon(icon, label, tint = content)
                    }
                }
            }
        },
        ) {
            SessionItem(
                row, index, count, actions, decoration, activity,
                onSleep = if (activity) ({ sleepSheet = true }) else null,
                drag = if (draggable) drag else null,
                dragGroupId = rowGroupId,
                dragEnabled = draggable,
            )
        }
    }
    if (sleepSheet) {
        SleepUntilSheet(
            actions.model, row,
            onDismiss = { sleepSheet = false },
            onCustom = {
                sleepSheet = false
                customSleep = true
            },
        )
    }
    if (customSleep) {
        SleepPickerSheet(
            chatTitle = row.title,
            onDismiss = { customSleep = false },
            onSleep = { untilMs ->
                actions.model.sleep(row.id, untilMs)
                customSleep = false
            },
        )
    }
}

/** The list card colour: paper-white in light, raised in dark. */
@Composable
fun cardColor() = if (LocalDarkTheme.current) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SessionItem(
    row: SessionRow,
    index: Int,
    count: Int,
    actions: RowActions,
    decoration: ActivityList.Decoration? = null,
    activity: Boolean = false,
    onSleep: (() -> Unit)? = null,
    drag: SessionDragController? = null,
    dragGroupId: String = "",
    dragEnabled: Boolean = false,
) {
    var menu by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var suppressClick by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val model = actions.model
    val dragState = drag?.drag
    val dragging = dragState?.rowId == row.id
    val shape = segmentedShapes(index, count).shape
    Box(
        Modifier.then(
            if (drag != null && dragEnabled) {
                Modifier.pointerInput(row.id, dragGroupId, dragEnabled) {
                    // The Initial pass sees the press before the row's own clickable
                    // consumes it, so a long press can lift the row; a swipe or tap
                    // before the timeout is left to the card's click/swipe.
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        suppressClick = false
                        val interrupted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: return@withTimeoutOrNull true
                                if (!change.pressed ||
                                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                                ) {
                                    return@withTimeoutOrNull true
                                }
                            }
                            @Suppress("UNREACHABLE_CODE") false
                        }
                        if (interrupted == true) return@awaitEachGesture
                        val d = drag
                        val rect = d.rowRect(row.id) ?: return@awaitEachGesture
                        val start = Offset(rect.left + down.position.x, rect.top + down.position.y)
                        d.begin(row.id, sourceTargetFor(row), start)
                        suppressClick = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        var moved = false
                        var last = down.position
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            val delta = change.position - last
                            last = change.position
                            if (delta.x != 0f || delta.y != 0f) {
                                moved = true
                                change.consume()
                                d.moveBy(delta.x, delta.y)
                            }
                        }
                        val state = d.drag
                        val active = state?.active == true
                        val slot = state?.drop?.slot
                        val source = state?.source
                        d.cancel()
                        if (active && slot != null && source != null) {
                            model.applySessionDrop(row.id, source, slot)
                        } else if (!moved) {
                            menu = true
                        }
                    }
                }
            } else {
                Modifier
            },
        ),
    ) {
        Box(
            Modifier.graphicsLayer {
                if (dragging && dragState != null) {
                    translationX = dragState.pointerWindow.x - dragState.startWindow.x
                    translationY = dragState.pointerWindow.y - dragState.startWindow.y
                    scaleX = 1.02f
                    scaleY = 1.02f
                    shadowElevation = 8.dp.toPx()
                    this.shape = shape
                }
            },
        ) {
            SegmentedListItem(
                onClick = { if (!suppressClick) actions.onOpen(row.id) },
                onLongClick = if (dragEnabled && drag != null) {
                    null
                } else {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    }
                },
                shapes = segmentedShapes(index, count),
                colors = ListItemDefaults.segmentedColors(
                    containerColor = if (row.id == actions.selected) MaterialTheme.colorScheme.secondaryContainer else cardColor(),
                ),
                leadingContent = { HarnessTile(row) },
                supportingContent = { Subline(row) },
                trailingContent = {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            UnreadPill(row.unreadCount)
                            SubagentsPill(runningThreadCount(row.runningSubagents, row.workingSideChats))
                            StatusLabel(row, decoration)
                        }
                        row.pullRequest?.let { PrBadge(it.number, it.state) }
                    }
                },
            ) {
                Text(
                    row.title,
                    style = if (row.unseen) MaterialTheme.typography.titleMediumEmphasized else MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ActionMenu(
            menu,
            { menu = false },
            buildList {
                add(MenuAction(if (row.pinned) "Unpin" else "Pin", ZIcons.Pin) { model.setPinned(row.id, !row.pinned) })
                if (!activity) add(MenuAction("Move to section…", ZIcons.Folder) { moving = true })
                add(MenuAction("Rename…", ZIcons.Rename) { renaming = true })
                if (activity) {
                    if (row.sleepUntilMs != null) {
                        add(MenuAction("Wake", ZIcons.Sun) { model.wake(row.id) })
                    } else if (onSleep != null) {
                        add(MenuAction("Sleep", ZIcons.Moon) { onSleep() })
                    }
                    if (row.waitsOnProcess) {
                        add(MenuAction("Stop Waiting", ZIcons.Close) { model.stopWaiting(row.id) })
                    }
                }
                add(MenuAction("Archive", ZIcons.Archive, destructive = true) { actions.archive(row) })
            },
        )
        ChoiceMenu(
            moving,
            { moving = false },
            listOf(
                MenuSection("Move to section", actions.sections.map { (id, name) ->
                    MenuChoice(name, row.sectionId == id, leading = { ZIcon(ZIcons.Folder, null, Modifier.size(20.dp)) }) { model.move(row.id, id) }
                } + listOf(
                    MenuChoice("No section", row.sectionId == null, leading = { ZIcon(ZIcons.Home, null, Modifier.size(20.dp)) }) { model.move(row.id, null) },
                    MenuChoice("New section…", false, leading = { ZIcon(ZIcons.Plus, null, Modifier.size(20.dp)) }) { actions.newSection(row.id) },
                )),
            ),
        )
    }
    if (renaming) RenameDialog(row.title, onDismiss = { renaming = false }) { model.rename(row.id, it) }
}

/** The harness mark on a tile toned by the session's project. */
@Composable
fun HarnessTile(row: SessionRow) {
    val tone = ProjectColors.color(row.colorIndex(), LocalDarkTheme.current)
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(tone.copy(alpha = if (LocalDarkTheme.current) 0.18f else 0.12f)),
        contentAlignment = Alignment.Center,
    ) { HarnessMark(row.harness, 24.dp, tint = MaterialTheme.colorScheme.onSurface) }
}

/**
 * What a waiting chat waits on, in a line (the desktop hover card's): the
 * first of it ("Codex · Build box · Audit the parser") and how many more.
 */
internal fun waitingLine(row: SessionRow): String? = waitingParts(row)?.let { (first, more) -> first + more }

/** [waitingLine] in two: what it waits on first (cut short when it must) and how many more (never cut). */
internal fun waitingParts(row: SessionRow): Pair<String, String>? {
    val first = row.waitingOn.firstOrNull() ?: return null
    val more = row.waitingOn.size - 1
    return "Waiting on $first" to if (more > 0) " (+$more more)" else ""
}

/** Project monogram + name, then the branch — the desktop sidebar subline; a waiting chat's says what it waits on. */
@Composable
private fun Subline(row: SessionRow) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val waiting = waitingParts(row)
    Row(verticalAlignment = Alignment.CenterVertically) {
        val project = row.project
        if (project != null) {
            ProjectTile(project.name, project.colorIndex.toInt(), 16.dp)
            Spacer(Modifier.width(6.dp))
        }
        // (The project's tile still says whose it is.)
        if (waiting != null) {
            val (first, more) = waiting
            Text(first, style = MaterialTheme.typography.bodyMedium, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (more.isNotEmpty()) Text(more, style = MaterialTheme.typography.bodyMedium, color = muted, maxLines = 1, softWrap = false)
            return@Row
        }
        Text(
            project?.name ?: "No project",
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        row.branch?.takeIf { it.isNotEmpty() }?.let { branch ->
            Spacer(Modifier.width(10.dp))
            ZIcon(ZIcons.Branch, null, Modifier.size(14.dp), tint = muted.copy(alpha = 0.7f))
            Spacer(Modifier.width(3.dp))
            Text(branch, style = MaterialTheme.typography.bodyMedium, color = muted.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun PrBadge(number: ULong, state: PullRequestState) {
    val tone = when (state) {
        PullRequestState.OPEN -> successColor()
        PullRequestState.MERGED -> MaterialTheme.colorScheme.primary
        PullRequestState.CLOSED -> MaterialTheme.colorScheme.error
    }
    Surface(shape = RoundedCornerShape(8.dp), color = tone.copy(alpha = 0.12f), contentColor = tone) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            ZIcon(ZIcons.PullRequest, null, Modifier.size(13.dp))
            Spacer(Modifier.width(3.dp))
            Text("$number", style = MaterialTheme.typography.labelMediumEmphasized)
        }
    }
}

@Composable
fun RenameDialog(current: String, onDismiss: () -> Unit, onRename: (String) -> Unit) =
    TextPromptDialog("Rename session", current, "Rename", ZIcons.Rename, onDismiss, onRename)

/** A one-field dialog (rename a session, name or rename a section). */
@Composable
fun TextPromptDialog(title: String, current: String, confirm: String, icon: Int, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { ZIcon(icon, null) },
        title = { Text(title) },
        text = {
            OutlinedTextField(
                text, { text = it },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()); onDismiss() }, enabled = text.isNotBlank()) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun LazyListScope.botsSection(
    bots: List<BotRow>,
    collapsed: Boolean,
    onToggle: () -> Unit,
    expanded: Set<String>,
    onExpand: (String) -> Unit,
    makingBot: String?,
    onOpenBot: (String) -> Unit,
    onOpenChild: (String) -> Unit,
    onNewConversation: (BotRow) -> Unit,
) {
    item("h-bots") {
        Row(
            Modifier.fillMaxWidth().combinedClickable(onClick = onToggle)
                .padding(start = 28.dp, end = 12.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text("Bots", style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                Text("${bots.size}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onToggle, modifier = Modifier.size(32.dp)) {
                ZIcon(if (collapsed) ZIcons.ChevronDown else ZIcons.ChevronUp, if (collapsed) "Expand" else "Collapse", Modifier.size(18.dp))
            }
        }
    }
    if (collapsed) return
    if (bots.isEmpty()) {
        item("bots-empty") {
            Column(Modifier.padding(start = 28.dp, end = 28.dp, top = 4.dp, bottom = 12.dp)) {
                Text("No bots yet", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(2.dp))
                Text("Bots made on a host show up here with what they're doing.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
            }
        }
        return
    }
    for (bot in bots) {
        item("bot/${bot.id}", contentType = "bot-group") {
            BotGroup(
                bot = bot,
                plan = botBranchPlan(bot.children, expanded = bot.id in expanded),
                making = makingBot == bot.id,
                onOpenBot = { onOpenBot(bot.id) },
                onOpenChild = onOpenChild,
                onNew = { onNewConversation(bot) },
                onExpand = { onExpand(bot.id) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

/** One bot row, its chats, and the per-bot spine drawn behind them on the page. */
@Composable
private fun BotGroup(
    bot: BotRow,
    plan: BotBranchPlan,
    making: Boolean,
    onOpenBot: () -> Unit,
    onOpenChild: (String) -> Unit,
    onNew: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rest = bot.children.size - plan.shown.size
    val detail = bot.children.drop(plan.shown.size).take(2).joinToString(" · ") { it.title }
    Box(modifier.fillMaxWidth()) {
        if (plan.shown.isNotEmpty() || plan.more) {
            BotBranch(shownRows = plan.shown.size, more = plan.more, modifier = Modifier.matchParentSize())
        }
        Column(Modifier.fillMaxWidth()) {
            BotRowItem(bot, making = making, onClick = onOpenBot, onNew = onNew)
            for (row in plan.shown) {
                BotChildItem(row.child, onClick = { onOpenChild(row.child.id) })
            }
            if (plan.more) BotMoreRow(rest, detail, onExpand)
        }
    }
}

/** One chat row under its bot, and whether it closes the branch. */
internal data class BotBranchRow(val child: BotChildRow, val last: Boolean)

/** The chats drawn under a bot and whether the folded "N more" row follows. */
internal data class BotBranchPlan(val shown: List<BotBranchRow>, val more: Boolean)

/**
 * Which chats a bot shows and where its branch closes: the last chat drawn is
 * last only when no pager follows it; a folded branch ends on its "N more" row.
 */
internal fun botBranchPlan(children: List<BotChildRow>, expanded: Boolean): BotBranchPlan {
    val fold = children.size > 5 && !expanded
    val visible = if (fold) children.take(5) else children
    return BotBranchPlan(
        shown = visible.mapIndexed { i, child -> BotBranchRow(child, last = !fold && i == visible.lastIndex) },
        more = fold,
    )
}

// Option C (issue #965): flat rows on the page, no per-row cards or gaps. The
// avatar sits 14dp in (28dp wide, centre 28dp), bot title at 52dp, child icon
// at 52dp and child title at 78dp, trailing group at 20dp from the right.
// Each bot's 1.5dp outline@55% trunk starts 2dp below its avatar and ends at
// its last child row's centre (or the folded "N more" row).
internal val BOT_ROW_HEIGHT = 48.dp
internal val BOT_CHILD_ROW_HEIGHT = 40.dp
internal val BOT_AVATAR_SIZE = 28.dp
internal val BOT_BRANCH_GAP = 2.dp
internal val BOT_TRUNK_X = 28.dp
internal val BOT_BRANCH_ARM_END = 48.dp
internal val BOT_BRANCH_BEND = 7.dp
internal val BOT_BRANCH_STROKE = 1.5.dp
internal val BOT_BRANCH_START = BOT_ROW_HEIGHT / 2f + BOT_AVATAR_SIZE / 2f + BOT_BRANCH_GAP
private val BOT_ROW_START = 14.dp
private val BOT_ROW_END = 20.dp
private val BOT_CHILD_START = 52.dp
private val BOT_CHILD_END = 20.dp

/** Y positions (dp from the bot group's top) of the rows' branch elbows; the last closes the spine. */
internal fun botBranchCenters(shownRows: Int, more: Boolean): List<Float> {
    val total = shownRows + if (more) 1 else 0
    val botRow = BOT_ROW_HEIGHT.value
    val childRow = BOT_CHILD_ROW_HEIGHT.value
    return List(total) { i -> botRow + childRow * i + childRow / 2f }
}

/** One bot's spine and branches, drawn behind its rows with one stroke width and colour. */
@Composable
private fun BotBranch(shownRows: Int, more: Boolean, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    Canvas(modifier) {
        val centers = botBranchCenters(shownRows, more)
        if (centers.isEmpty()) return@Canvas
        val trunkX = BOT_TRUNK_X.toPx()
        val bend = BOT_BRANCH_BEND.toPx()
        val armEnd = BOT_BRANCH_ARM_END.toPx()
        val k = 0.5522847498f * bend
        val last = centers.last() * density
        val path = Path()
        // This bot's trunk starts below its avatar and curves into its last arm.
        path.moveTo(trunkX, BOT_BRANCH_START.toPx())
        path.lineTo(trunkX, last - bend)
        path.cubicTo(trunkX, last - bend + k, trunkX + bend - k, last, trunkX + bend, last)
        path.lineTo(armEnd, last)
        // Earlier rows branch off the same trunk at their centres.
        for (center in centers.dropLast(1)) {
            val cy = center * density
            path.moveTo(trunkX, cy - bend)
            path.cubicTo(trunkX, cy - bend + k, trunkX + bend - k, cy, trunkX + bend, cy)
            path.lineTo(armEnd, cy)
        }
        drawPath(
            path,
            color,
            style = Stroke(width = BOT_BRANCH_STROKE.toPx(), cap = StrokeCap.Butt, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun BotRowItem(bot: BotRow, making: Boolean, onClick: () -> Unit, onNew: () -> Unit) {
    val dim = if (bot.deviceOnline) 1f else 0.5f
    Row(
        Modifier.fillMaxWidth().height(BOT_ROW_HEIGHT)
            .clickable(onClickLabel = bot.name, onClick = onClick)
            .padding(start = BOT_ROW_START, end = BOT_ROW_END),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(BOT_AVATAR_SIZE).alpha(dim).clip(CircleShape)) {
            Image(
                BotWash.image(bot.id, 64),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            bot.name,
            style = MaterialTheme.typography.titleMediumEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).alpha(dim),
        )
        IconButton(
            onClick = onNew,
            enabled = bot.deviceOnline && !making,
            modifier = Modifier.size(44.dp),
        ) {
            if (making) {
                LoadingIndicator(Modifier.size(18.dp))
            } else {
                ZIcon(
                    ZIcons.Plus,
                    "New conversation with ${bot.name}",
                    Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = dim),
                )
            }
        }
    }
}

@Composable
private fun BotChildItem(child: BotChildRow, onClick: () -> Unit) {
    val dim = if (child.state == BotRowState.Offline) 0.5f else 1f
    Row(
        Modifier.fillMaxWidth().height(BOT_CHILD_ROW_HEIGHT)
            .clickable(onClickLabel = child.title, onClick = onClick)
            .padding(start = BOT_CHILD_START, end = BOT_CHILD_END),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (child.unreadCount > 0) {
            Box(Modifier.alpha(dim)) { UnreadPill(child.unreadCount.toUInt()) }
        } else {
            ZIcon(ZIcons.Chat, null, Modifier.size(16.dp).alpha(dim), tint = MaterialTheme.colorScheme.outline)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            child.title,
            style = if (child.unseen) MaterialTheme.typography.titleMediumEmphasized else MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).alpha(dim),
        )
        if (child.runningSubagents > 0) {
            Spacer(Modifier.width(6.dp))
            Box(Modifier.alpha(dim)) { SubagentsPill(child.runningSubagents.toUInt()) }
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.alpha(dim)) { BotChildStateLabel(child) }
    }
}

@Composable
private fun BotMoreRow(rest: Int, detail: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(BOT_CHILD_ROW_HEIGHT)
            .clickable(onClickLabel = "$rest more chats", onClick = onClick)
            .padding(start = BOT_CHILD_START, end = BOT_CHILD_END),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("＋ $rest more", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BotChildStateLabel(child: BotChildRow) {
    when (child.state) {
        BotRowState.Working -> Row(verticalAlignment = Alignment.CenterVertically) {
            LoadingIndicator(Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Working", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        BotRowState.NeedsInput -> Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            Spacer(Modifier.width(5.dp))
            Text("Input", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        BotRowState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
            Spacer(Modifier.width(5.dp))
            Text("Failed", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
        }
        BotRowState.Offline -> Text("Offline", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.outline)
        BotRowState.Idle -> Text(child.timeLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun EmptyState(filter: Filter) {
    Column(Modifier.fillMaxWidth().padding(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ZIcon(ZIcons.Chat, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(12.dp))
        Text(
            when (filter) {
                Filter.All -> "No sessions yet"
                Filter.NeedsYou -> "Nothing needs you"
                Filter.Working -> "No agents working"
                Filter.Pinned -> "Nothing pinned"
            },
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

/** Settings → Activity on iOS, as a sheet from the Sessions menu. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActivitySettingsSheet(model: AppModel, onDismiss: () -> Unit) {
    val sheet = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val on by model.activityOn.collectAsState()
    val working by model.activityWorkingShelf.collectAsState()
    val archiveAfter by model.activityArchiveAfter.collectAsState()
    var choosingArchive by remember { mutableStateOf(false) }
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
            Text(
                "Activity",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                SegmentedListItem(
                    onClick = { model.setActivityOn(!on) },
                    shapes = segmentedShapes(0, 4),
                    colors = ListItemDefaults.segmentedColors(containerColor = cardColor()),
                    leadingContent = { IconTile(ZIcons.List) },
                    supportingContent = { Text("One list of chats that need you, the latest at the top.") },
                    trailingContent = { Switch(checked = on, onCheckedChange = { model.setActivityOn(it) }) },
                ) { Text("Activity sidebar") }
                SegmentedListItem(
                    onClick = { if (on) model.setActivityWorkingShelf(!working) },
                    shapes = segmentedShapes(1, 4),
                    colors = ListItemDefaults.segmentedColors(containerColor = cardColor()),
                    leadingContent = { IconTile(ZIcons.Fold) },
                    supportingContent = { Text("Running chats and those waiting on work that wakes them") },
                    trailingContent = {
                        Switch(checked = working, onCheckedChange = { if (on) model.setActivityWorkingShelf(it) }, enabled = on)
                    },
                    modifier = Modifier.alpha(if (on) 1f else 0.45f),
                ) { Text("Fold working chats into Working") }
                SegmentedListItem(
                    onClick = {},
                    shapes = segmentedShapes(2, 4),
                    colors = ListItemDefaults.segmentedColors(containerColor = cardColor()),
                    leadingContent = { IconTile(ZIcons.Moon) },
                    supportingContent = { Text("Swipe or touch and hold a chat") },
                    modifier = Modifier.alpha(if (on) 1f else 0.45f),
                ) { Text("Sleep") }
                Box {
                    SegmentedListItem(
                        onClick = { if (on) choosingArchive = true },
                        shapes = segmentedShapes(3, 4),
                        colors = ListItemDefaults.segmentedColors(containerColor = cardColor()),
                        leadingContent = { IconTile(ZIcons.Archive) },
                        supportingContent = { Text("Chats idle longer than this move to Archived") },
                        trailingContent = {
                            Text(
                                ActivityList.archiveAfterLabel(archiveAfter),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        modifier = Modifier.alpha(if (on) 1f else 0.45f),
                    ) { Text("Archive idle chats") }
                    ChoiceMenu(
                        choosingArchive,
                        { choosingArchive = false },
                        listOf(
                            MenuSection(
                                "Archive idle chats",
                                ActivityList.archiveAfterChoices.map { days ->
                                    MenuChoice(ActivityList.archiveAfterLabel(days), days == archiveAfter) { model.setActivityArchiveAfter(days) }
                                },
                            ),
                        ),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Swipe a chat, or touch and hold it, and choose Sleep to put it in Asleep until a time you pick, on every device. It wakes early if it asks you something, needs an approval or fails, and comes back to the top. Pinned, working and asleep chats stay out of auto-archive, as do chats waiting on you.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}
