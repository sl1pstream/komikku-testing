package eu.kanade.tachiyomi.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastForEach
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabNavigator
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import eu.kanade.core.preference.asState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.libraryUpdateError.LibraryUpdateErrorScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import soup.compose.material.motion.animation.materialFadeThroughIn
import soup.compose.material.motion.animation.materialFadeThroughOut
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.FloatingBarInsets
import tachiyomi.presentation.core.components.material.LocalFloatingBarInsets
import tachiyomi.presentation.core.components.material.NavigationBar
import tachiyomi.presentation.core.components.material.NavigationRail
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object HomeScreen : Screen() {
    @Suppress("unused")
    private fun readResolve(): Any = HomeScreen

    private val librarySearchEvent = Channel<String>()
    private val openTabEvent = Channel<Tab>()
    private val showBottomNavEvent = Channel<Boolean>()

    // KMK -->
    // Session-level: survives leaving the home screen for a page without the
    // navbar and coming back, but resets on process death and on tab changes.
    private var floatingBarCollapsedState = mutableStateOf(false)
    // KMK <--

    @Suppress("ConstPropertyName")
    private const val TabFadeDuration = 200

    @Suppress("ConstPropertyName")
    private const val TabNavigatorKey = "HomeTabs"

    private val TABS = listOf(
        LibraryTab,
        UpdatesTab,
        HistoryTab,
        BrowseTab,
        MoreTab,
    )

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow

        // SY -->
        val scope = rememberCoroutineScope()
        val alwaysShowLabel by remember {
            Injekt.get<UiPreferences>().bottomBarLabels.asState(scope)
        }
        // KMK -->
        val floatingNavBar by remember {
            Injekt.get<UiPreferences>().floatingNavBar.asState(scope)
        }
        val floatingNavBarGlass by remember {
            Injekt.get<UiPreferences>().floatingNavBarGlass.asState(scope)
        }
        val floatingNavBarGlassBlur by remember {
            Injekt.get<UiPreferences>().floatingNavBarGlassBlur.asState(scope)
        }
        val floatingNavBarCollapseOnScroll by remember {
            Injekt.get<UiPreferences>().floatingNavBarCollapseOnScroll.asState(scope)
        }
        // KMK <--
        // SY <--

        TabNavigator(
            tab = LibraryTab,
            key = TabNavigatorKey,
        ) { tabNavigator ->
            // Provide usable navigator to content screen
            CompositionLocalProvider(LocalNavigator provides navigator) {
                // KMK -->
                val tabletUi = isTabletUi()
                val useFloatingBar = floatingNavBar && !tabletUi
                val useGlassBar = useFloatingBar && floatingNavBarGlass
                val hazeState = remember { HazeState() }
                val shownTabs = TABS.fastFilter { it.isEnabled() }
                val bottomNavVisible by produceState(initialValue = true) {
                    showBottomNavEvent.receiveAsFlow().collectLatest { value = it }
                }
                // Read at layout time, so the bar sliding away relayouts the tabs without recomposing them
                val barHeight = remember { mutableIntStateOf(0) }
                val floatingShown by rememberUpdatedState(useFloatingBar && bottomNavVisible)
                val floatingBarInsets = remember { FloatingBarInsets { if (floatingShown) barHeight.intValue else 0 } }
                val collapseOnScrollEnabled = rememberUpdatedState(useFloatingBar && floatingNavBarCollapseOnScroll)
                // KMK -->
                var floatingBarCollapsed by floatingBarCollapsedState
                // Tracks the tab this composition started on, so the reset effect below
                // only fires for a real tab switch — not when the navigator is recreated
                // after returning from a page that had no navbar.
                val lastTabClass = remember { mutableStateOf(tabNavigator.current::class) }
                // KMK <--
                LaunchedEffect(tabNavigator.current::class) {
                    // KMK -->
                    if (lastTabClass.value != tabNavigator.current::class) {
                        floatingBarCollapsed = false
                    }
                    lastTabClass.value = tabNavigator.current::class
                    // KMK <--
                }
                val floatingScrollConnection = remember {
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (!collapseOnScrollEnabled.value) return Offset.Zero
                            if (available.y < -12f) floatingBarCollapsed = true
                            if (available.y > 12f) floatingBarCollapsed = false
                            return Offset.Zero
                        }
                    }
                }
                // KMK <--
                Scaffold(
                    startBar = {
                        if (isTabletUi()) {
                            NavigationRail {
                                TABS
                                    // SY -->
                                    .fastFilter { it.isEnabled() }
                                    // SY <--
                                    .fastForEach {
                                        NavigationRailItem(it/* SY --> */, alwaysShowLabel/* SY <-- */)
                                    }
                            }
                        }
                    },
                    bottomBar = {
                        // KMK -->
                        if (!tabletUi && !floatingNavBar) {
                            // KMK <--
                            AnimatedVisibility(
                                visible = bottomNavVisible,
                                enter = expandVertically(),
                                exit = shrinkVertically(),
                            ) {
                                NavigationBar {
                                    // KMK -->
                                    shownTabs.fastForEach {
                                        NavigationBarItem(it, alwaysShowLabel)
                                    }
                                    // KMK <--
                                }
                            }
                            // KMK -->
                        }
                        // KMK <--
                    },
                    contentWindowInsets = WindowInsets(0),
                ) { contentPadding ->
                    // KMK -->
                    Box(modifier = Modifier.fillMaxSize()) {
                        val layoutDirection = LocalLayoutDirection.current
                        Box(
                            modifier = Modifier
                                .padding(
                                    if (useGlassBar) {
                                        // Glass blurs what's behind it, so the tabs extend full-bleed to
                                        // the bottom edge and keep clear of the bar through
                                        // LocalFloatingBarInsets in their own Scaffolds instead
                                        PaddingValues(
                                            top = contentPadding.calculateTopPadding(),
                                            bottom = 0.dp,
                                            start = contentPadding.calculateStartPadding(layoutDirection),
                                            end = contentPadding.calculateEndPadding(layoutDirection),
                                        )
                                    } else {
                                        contentPadding
                                    },
                                )
                                .consumeWindowInsets(contentPadding)
                                // The source is the tabs layer itself, drawn before the bar overlay:
                                // Haze samples what this layer drew behind the pill
                                .then(if (useGlassBar) Modifier.hazeSource(hazeState) else Modifier)
                                .nestedScroll(floatingScrollConnection),
                        ) {
                            // The tabs draw under the bar; their Scaffolds keep content clear of it
                            // through LocalFloatingBarInsets
                            CompositionLocalProvider(LocalFloatingBarInsets provides floatingBarInsets) {
                                AnimatedContent(
                                    targetState = tabNavigator.current,
                                    transitionSpec = {
                                        materialFadeThroughIn(initialScale = 1f, durationMillis = TabFadeDuration) togetherWith
                                            materialFadeThroughOut(durationMillis = TabFadeDuration)
                                    },
                                    label = "tabContent",
                                    contentKey = { it.key },
                                ) {
                                    tabNavigator.saveableState(key = "currentTab", it) {
                                        it.Content()
                                    }
                                }
                            }
                        }
                        if (useFloatingBar) {
                            // KMK -->
                            val barVisibility = remember { MutableTransitionState(bottomNavVisible) }
                            barVisibility.targetState = bottomNavVisible
                            // KMK <--
                            AnimatedVisibility(
                                visibleState = barVisibility,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .onSizeChanged { barHeight.intValue = it.height },
                                enter = slideInVertically { it } + fadeIn(),
                                exit = slideOutVertically { it } + fadeOut(),
                            ) {
                                FloatingTabBar(
                                    tabs = shownTabs,
                                    selectedIndex = shownTabs.indexOfFirst { it::class == tabNavigator.current::class }
                                        .coerceAtLeast(0),
                                    showSelectedLabel = alwaysShowLabel,
                                    collapsed = collapseOnScrollEnabled.value && floatingBarCollapsed,
                                    glass = useGlassBar,
                                    hazeState = hazeState,
                                    glassBlur = floatingNavBarGlassBlur.dp,
                                    badge = { tabBadge(it) },
                                    onClick = { tab ->
                                        if (tab::class != tabNavigator.current::class) {
                                            tabNavigator.current = tab
                                        } else {
                                            scope.launch { tab.onReselect(navigator) }
                                        }
                                    },
                                    onExpand = { floatingBarCollapsed = false },
                                )
                            }
                        }
                    }
                    // KMK <--
                }
            }

            val goToLibraryTab = { tabNavigator.current = LibraryTab }

            BackHandler(enabled = tabNavigator.current != LibraryTab, onBack = goToLibraryTab)

            LaunchedEffect(Unit) {
                launch {
                    librarySearchEvent.receiveAsFlow().collectLatest {
                        goToLibraryTab()
                        LibraryTab.search(it)
                    }
                }
                launch {
                    openTabEvent.receiveAsFlow().collectLatest {
                        tabNavigator.current = when (it) {
                            is Tab.Library -> LibraryTab
                            Tab.Updates -> UpdatesTab
                            Tab.History -> HistoryTab
                            is Tab.Browse -> {
                                if (it.toExtensions) {
                                    BrowseTab.showExtension()
                                }
                                BrowseTab
                            }
                            is Tab.More -> MoreTab
                        }

                        if (it is Tab.Library && it.mangaIdToOpen != null) {
                            navigator.push(MangaScreen(it.mangaIdToOpen))
                        }
                        if (it is Tab.More) {
                            if (it.toDownloads) {
                                navigator.push(DownloadQueueScreen)
                                // KMK -->
                            } else if (it.toLibraryUpdateErrors) {
                                navigator.push(LibraryUpdateErrorScreen())
                            } else if (it.toMangadexSettings) {
                                navigator.push(SettingsScreen(SettingsScreen.Destination.Mangadex))
                                // KMK <--
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun RowScope.NavigationBarItem(
        tab: eu.kanade.presentation.util.Tab,
        // SY -->
        alwaysShowLabel: Boolean,
        // SY <--
    ) {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val selected = tabNavigator.current::class == tab::class
        NavigationBarItem(
            selected = selected,
            onClick = {
                if (!selected) {
                    tabNavigator.current = tab
                } else {
                    scope.launch { tab.onReselect(navigator) }
                }
            },
            icon = { NavigationIconItem(tab) },
            label = {
                Text(
                    text = tab.options.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            alwaysShowLabel = /* SY --> */alwaysShowLabel, /* SY <-- */
        )
    }

    @Composable
    fun NavigationRailItem(
        tab: eu.kanade.presentation.util.Tab,
        // SY -->
        alwaysShowLabel: Boolean,
        // SY <--
    ) {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val selected = tabNavigator.current::class == tab::class
        NavigationRailItem(
            selected = selected,
            onClick = {
                if (!selected) {
                    tabNavigator.current = tab
                } else {
                    scope.launch { tab.onReselect(navigator) }
                }
            },
            icon = { NavigationIconItem(tab) },
            label = {
                Text(
                    text = tab.options.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            alwaysShowLabel = /* SY --> */alwaysShowLabel, /* SY <-- */
        )
    }

    // KMK -->
    @Composable
    private fun tabBadge(tab: eu.kanade.presentation.util.Tab): (@Composable () -> Unit)? {
        val count by produceState(initialValue = 0, tab) {
            when {
                tab is UpdatesTab -> {
                    val pref = Injekt.get<LibraryPreferences>()
                    combine(
                        pref.newShowUpdatesCount.changes(),
                        pref.newUpdatesCount.changes(),
                    ) { show, count -> if (show) count else 0 }
                        .collectLatest { value = it }
                }
                BrowseTab::class.isInstance(tab) -> {
                    Injekt.get<SourcePreferences>().extensionUpdatesCount.changes()
                        .collectLatest { value = it }
                }
                else -> value = 0
            }
        }
        if (count <= 0) return null
        return {
            Badge {
                val desc = when {
                    tab is UpdatesTab -> pluralStringResource(
                        MR.plurals.notification_chapters_generic,
                        count = count,
                        count,
                    )
                    BrowseTab::class.isInstance(tab) -> pluralStringResource(
                        MR.plurals.update_check_notification_ext_updates,
                        count = count,
                        count,
                    )
                    else -> null
                }
                Text(
                    text = count.toString(),
                    modifier = Modifier.semantics {
                        if (desc != null) contentDescription = desc
                    },
                )
            }
        }
    }

    @Composable
    private fun NavigationIconItem(tab: eu.kanade.presentation.util.Tab) {
        BadgedBox(
            badge = { tabBadge(tab)?.invoke() },
        ) {
            Icon(
                painter = tab.options.icon!!,
                contentDescription = tab.options.title,
            )
        }
    }
    // KMK <--

    // KMK -->
    private val FloatingBarPadding = 8.dp
    private val FloatingTabSpacing = 2.dp
    private val FloatingTabItemSize = 48.dp
    private val FloatingTabIconSize = 24.dp
    private val FloatingTabPadding = 12.dp
    private val FloatingSelectedPadding = 16.dp

    @Composable
    private fun FloatingTabBar(
        tabs: List<eu.kanade.presentation.util.Tab>,
        selectedIndex: Int,
        showSelectedLabel: Boolean,
        collapsed: Boolean = false,
        glass: Boolean = false,
        hazeState: HazeState? = null,
        glassBlur: Dp = 24.dp,
        badge: @Composable (eu.kanade.presentation.util.Tab) -> (@Composable () -> Unit)?,
        onClick: (eu.kanade.presentation.util.Tab) -> Unit,
        onExpand: () -> Unit = {},
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            // The selected tab's label shows only when it fits in full next to the other tabs' icons
            val selectedTab = tabs.getOrNull(selectedIndex)
            val hasBadge = selectedTab != null && badge(selectedTab) != null
            val labelRoom = maxWidth - FloatingBarPadding * 2 - (FloatingTabItemSize + FloatingTabSpacing) * (tabs.size - 1) -
                (FloatingSelectedPadding * 2 + FloatingTabIconSize) - if (hasBadge) 16.dp else 8.dp
            val measurer = rememberTextMeasurer()
            val labelStyle = MaterialTheme.typography.labelLarge
            val density = LocalDensity.current
            val showLabel = !collapsed && showSelectedLabel && selectedTab != null && with(density) {
                measurer.measure(selectedTab.options.title, labelStyle, maxLines = 1).size.width.toDp() <= labelRoom
            }
            Surface(
                modifier = if (glass && hazeState != null) {
                    // Frosted glass: blur whatever is behind the pill (the tabs, captured via
                    // hazeSource), with a translucent surface tint over it; below the blur API
                    // level the tint alone remains, still translucent over the content
                    Modifier
                        // Clip first: hazeEffect draws in the Surface's rectangular bounds, outside
                        // the shape clipping Surface applies to itself, so without this the blur
                        // spills past the pill's rounded corners
                        .clip(CircleShape)
                        .hazeEffect(
                            state = hazeState,
                            style = HazeStyle(
                                backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                                tint = null,
                                blurRadius = glassBlur,
                            ),
                        )
                        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f), CircleShape)
                } else {
                    Modifier
                },
                shape = CircleShape,
                color = if (glass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = if (glass) 0.dp else 3.dp,
            ) {
                Row(
                    modifier = Modifier
                        .selectableGroup()
                        .padding(FloatingBarPadding),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val selected = index == selectedIndex
                        // KMK -->
                        // Start at the remembered state so returning to the home screen
                        // doesn't replay the expand/fade entrance for items that were
                        // already visible (or hidden) before leaving it.
                        val itemVisible = !collapsed || selected
                        val itemVisibility = remember(tab) { MutableTransitionState(itemVisible) }
                        itemVisibility.targetState = itemVisible
                        // KMK <--
                        AnimatedVisibility(
                            visibleState = itemVisibility,
                            modifier = if (selected) Modifier.weight(1f, fill = false) else Modifier,
                            enter = fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                                expandHorizontally(
                                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                    expandFrom = Alignment.CenterHorizontally,
                                ),
                            exit = fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                                shrinkHorizontally(
                                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                    shrinkTowards = Alignment.CenterHorizontally,
                                ),
                        ) {
                            FloatingTabItem(
                                tab = tab,
                                selected = selected,
                                showLabel = selected && showLabel,
                                compact = collapsed && selected,
                                badge = badge(tab),
                                labelStyle = labelStyle,
                                glass = glass,
                                onClick = {
                                    if (collapsed && selected) onExpand() else onClick(tab)
                                },
                                modifier = Modifier.padding(horizontal = FloatingTabSpacing / 2),
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun FloatingTabItem(
        tab: eu.kanade.presentation.util.Tab,
        selected: Boolean,
        showLabel: Boolean,
        compact: Boolean = false,
        badge: (@Composable () -> Unit)?,
        labelStyle: TextStyle,
        glass: Boolean = false,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
    ) {
        val colors = MaterialTheme.colorScheme
        val background by animateColorAsState(
            targetValue = if (selected) {
                // More opaque over glass so the selected label stays legible over the blur
                if (glass) colors.secondaryContainer.copy(alpha = 0.85f) else colors.secondaryContainer
            } else {
                Color.Transparent
            },
            label = "tabBackground",
        )
        val content by animateColorAsState(
            targetValue = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
            label = "tabContent",
        )
        // The indicator is clipped to its pill on its own layer, so a badge can reach past the item's edge
        val interactionSource = remember { MutableInteractionSource() }
        Box(
            modifier = modifier
                .height(FloatingTabItemSize)
                .widthIn(min = FloatingTabItemSize)
                .selectable(
                    selected = selected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(CircleShape)
                    .background(background)
                    .indication(interactionSource, ripple()),
            )
            FloatingTabContent(tab, selected, showLabel, compact, badge, content, labelStyle)
        }
    }

    @Composable
    private fun FloatingTabContent(
        tab: eu.kanade.presentation.util.Tab,
        selected: Boolean,
        showLabel: Boolean,
        compact: Boolean = false,
        badge: (@Composable () -> Unit)?,
        content: Color,
        labelStyle: TextStyle,
    ) {
        val padding by animateDpAsState(
            targetValue = if (selected && !compact) FloatingSelectedPadding else FloatingTabPadding,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            label = "tabPadding",
        )
        Row(
            modifier = Modifier.padding(horizontal = padding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BadgedBox(badge = { badge?.invoke() }) {
                Icon(
                    painter = tab.options.icon!!,
                    contentDescription = tab.options.title,
                    modifier = Modifier.size(FloatingTabIconSize),
                    tint = content,
                )
            }
            // KMK -->
            val labelVisibility = remember { MutableTransitionState(showLabel) }
            labelVisibility.targetState = showLabel
            // KMK <--
            AnimatedVisibility(
                visibleState = labelVisibility,
                enter = expandHorizontally(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                    fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)),
                exit = shrinkHorizontally(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                    fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)),
            ) {
                Text(
                    text = tab.options.title,
                    modifier = Modifier
                        .padding(start = if (badge != null) 16.dp else 8.dp)
                        .clearAndSetSemantics {},
                    color = content,
                    style = labelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    // KMK <--

    suspend fun search(query: String) {
        librarySearchEvent.send(query)
    }

    suspend fun openTab(tab: Tab) {
        openTabEvent.send(tab)
    }

    suspend fun showBottomNav(show: Boolean) {
        showBottomNavEvent.send(show)
    }

    sealed interface Tab {
        data class Library(val mangaIdToOpen: Long? = null) : Tab
        data object Updates : Tab
        data object History : Tab
        data class Browse(val toExtensions: Boolean = false) : Tab
        data class More(
            val toDownloads: Boolean,
            // KMK -->
            val toLibraryUpdateErrors: Boolean = false,
            val toMangadexSettings: Boolean = false,
            // KMK <--
        ) : Tab
    }
}
