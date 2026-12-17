// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.prauga.pvot.designsystem.adaptive.PvotAdaptiveDefaults
import com.prauga.pvot.designsystem.adaptive.PvotTwoPane
import com.prauga.pvot.designsystem.adaptive.PvotWindowHeight
import com.prauga.pvot.designsystem.adaptive.rememberPvotWindowLayout
import com.prauga.pvot.designsystem.components.PvotScreenScaffold
import com.prauga.pvot.designsystem.motion.PvotDurations
import com.prauga.pvot.designsystem.navigation.LocalPvotNavBarSizes
import com.prauga.pvot.designsystem.navigation.PvotNavBar
import com.prauga.pvot.designsystem.navigation.PvotTabItem
import org.prauga.photos.access.ui.AccessScreen
import org.prauga.photos.access.ui.MediaAccess
import org.prauga.photos.access.ui.MediaAccessState
import org.prauga.photos.access.ui.PartialAccessBanner
import org.prauga.photos.access.ui.rememberMediaAccessState
import org.prauga.photos.album.ui.AlbumPlaceholder
import org.prauga.photos.album.ui.AlbumScreen
import org.prauga.photos.collections.ui.CollectionsScreen
import org.prauga.photos.common.ui.TileRegistry
import org.prauga.photos.library.ui.LibraryMode
import org.prauga.photos.library.ui.LibraryModeBar
import org.prauga.photos.library.ui.LibraryScreen
import org.prauga.photos.viewer.ui.ViewerScreen
import org.prauga.photos.viewer.ui.ViewerViewModel

private const val TAB_SLIDE_DIVISOR = 4

private data class ViewerRequest(val source: String, val startId: Long)

private val Tabs =
    listOf(
        PvotTabItem(R.drawable.ic_photo, R.string.tab_library, R.string.tab_library),
        PvotTabItem(
            R.drawable.ic_library_photo,
            R.string.tab_collections,
            R.string.tab_collections,
        ),
    )

private const val LIBRARY_TAB = 0

@Composable
fun PhotosApp(modifier: Modifier = Modifier, viewModel: PhotosViewModel = hiltViewModel()) {
    val access = rememberMediaAccessState()
    LaunchedEffect(access.access, access.checks) {
        viewModel.onEvent(PhotosEvent.AccessChecked(access.access))
    }
    if (access.access == MediaAccess.None) {
        AccessScreen(onAllow = access::request, modifier = modifier)
    } else {
        PhotosHome(access, modifier)
    }
}

@Composable
private fun PhotosHome(access: MediaAccessState, modifier: Modifier = Modifier) {
    val window = rememberPvotWindowLayout()
    val short = window.height == PvotWindowHeight.Compact
    var tab by rememberSaveable { mutableIntStateOf(LIBRARY_TAB) }
    var libraryMode by rememberSaveable { mutableStateOf(LibraryMode.All) }
    val bars = rememberCollapsingBarsState()
    bars.homeIsTop = !(tab == LIBRARY_TAB && libraryMode == LibraryMode.All)
    LaunchedEffect(tab, libraryMode) { bars.expand() }
    var albumId by rememberSaveable { mutableStateOf<String?>(null) }
    var viewer by remember { mutableStateOf<ViewerRequest?>(null) }
    val registry = remember { TileRegistry() }
    // Far past the end: the grid clamps it, so the library opens on its newest row.
    val libraryGrid = remember { LazyGridState(firstVisibleItemIndex = Int.MAX_VALUE / 2) }
    val placement = albumPlacement(albumId, window.twoPane, onLibrary = tab == LIBRARY_TAB)
    val albumBeside = placement.beside
    val albumFullScreen = placement.fullScreen
    val albumShown = placement.shown(albumId)

    BackHandler(enabled = viewer == null && (albumShown || tab != LIBRARY_TAB)) {
        if (albumShown) albumId = null else tab = LIBRARY_TAB
    }

    CompactNavBarWhen(short) {
        Box(modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = albumFullScreen,
                transitionSpec = { albumTransition(targetState != null) },
                label = "album",
            ) { openAlbum ->
                if (openAlbum != null) {
                    AlbumScreen(
                        albumId = openAlbum,
                        registry = registry,
                        onOpen = { viewer = ViewerRequest(openAlbum, it.id) },
                        onBack = { albumId = null },
                        onMissing = { if (albumId == openAlbum) albumId = null },
                    )
                } else {
                    HomeTabs(
                        tab = tab,
                        onTab = { tab = it },
                        libraryMode = libraryMode,
                        onLibraryMode = { libraryMode = it },
                        bars = bars,
                        short = short,
                        albumBeside = albumBeside,
                        albumId = albumId,
                        onAlbumChange = { albumId = it },
                        libraryGrid = libraryGrid,
                        registry = registry,
                        access = access,
                        onView = { viewer = it },
                    )
                }
            }

            viewer?.let {
                ViewerScreen(it.source, it.startId, registry, onClose = { viewer = null })
            }
        }
    }
}

@Composable
private fun CompactNavBarWhen(short: Boolean, content: @Composable () -> Unit) {
    val navSizes = LocalPvotNavBarSizes.current
    CompositionLocalProvider(
        LocalPvotNavBarSizes provides
            if (short) navSizes.copy(barHeight = navSizes.compactBarHeight) else navSizes,
        content = content,
    )
}

private fun albumTransition(opening: Boolean): ContentTransform =
    if (opening) {
        (slideInHorizontally { it } + fadeIn()) togetherWith
            (slideOutHorizontally { -it / TAB_SLIDE_DIVISOR } + fadeOut())
    } else {
        (slideInHorizontally { -it / TAB_SLIDE_DIVISOR } + fadeIn()) togetherWith
            (slideOutHorizontally { it } + fadeOut())
    }

@Composable
private fun HomeTabs(
    tab: Int,
    onTab: (Int) -> Unit,
    libraryMode: LibraryMode,
    onLibraryMode: (LibraryMode) -> Unit,
    bars: CollapsingBarsState,
    short: Boolean,
    albumBeside: Boolean,
    albumId: String?,
    onAlbumChange: (String?) -> Unit,
    libraryGrid: LazyGridState,
    registry: TileRegistry,
    access: MediaAccessState,
    onView: (ViewerRequest) -> Unit,
) {
    val density = LocalDensity.current
    var bottomBarsHeight by remember { mutableStateOf(0.dp) }
    var selecting by remember { mutableStateOf(false) }
    PvotScreenScaffold(
        // The library's photos run under a side camera cutout; its text keeps clear.
        fullBleedContent = tab == LIBRARY_TAB,
        bottomBar = {
            if (!selecting)
                BottomBars(
                    tab = tab,
                    onTab = {
                        onTab(it)
                        bars.expand()
                    },
                    libraryMode = libraryMode,
                    onLibraryMode = onLibraryMode,
                    collapsed = bars.collapsed,
                    short = short,
                    // Measured only while expanded, so collapsing doesn't move the content under
                    // it.
                    modifier =
                        Modifier.onSizeChanged {
                            if (!bars.collapsed)
                                bottomBarsHeight = with(density) { it.height.toDp() }
                        },
                )
        },
    ) { _ ->
        Crossfade(
            targetState = tab,
            animationSpec = tween(PvotDurations.Short),
            label = "tab",
            modifier = Modifier.nestedScroll(bars.connection),
        ) { selected ->
            TabPane(
                selected = selected,
                albumBeside = albumBeside,
                albumId = albumId,
                bottomInset = bottomBarsHeight,
                libraryMode = libraryMode,
                libraryGrid = libraryGrid,
                registry = registry,
                partialAccess = access.access == MediaAccess.Partial,
                onLibraryMode = onLibraryMode,
                onAlbumChange = onAlbumChange,
                onView = onView,
                onManageAccess = access::request,
                onSelectingChange = { selecting = it },
            )
        }
    }
}

@Composable
private fun TabPane(
    selected: Int,
    albumBeside: Boolean,
    albumId: String?,
    bottomInset: Dp,
    libraryMode: LibraryMode,
    libraryGrid: LazyGridState,
    registry: TileRegistry,
    partialAccess: Boolean,
    onLibraryMode: (LibraryMode) -> Unit,
    onAlbumChange: (String?) -> Unit,
    onView: (ViewerRequest) -> Unit,
    onManageAccess: () -> Unit,
    onSelectingChange: (Boolean) -> Unit,
) {
    when {
        selected == LIBRARY_TAB ->
            LibraryScreen(
                bottomInset = bottomInset,
                mode = libraryMode,
                onModeChange = onLibraryMode,
                gridState = libraryGrid,
                registry = registry,
                onOpen = { onView(ViewerRequest(ViewerViewModel.LIBRARY_SOURCE, it.id)) },
                banner = { if (partialAccess) PartialAccessBanner(onManage = onManageAccess) },
                onSelectingChange = onSelectingChange,
            )
        albumBeside ->
            PvotTwoPane(
                first = {
                    CollectionsScreen(
                        bottomInset = bottomInset,
                        onOpen = { onAlbumChange(it.id) },
                        selectedId = albumId,
                    )
                },
                second = {
                    AlbumPane(
                        albumId = albumId,
                        bottomInset = bottomInset,
                        registry = registry,
                        onAlbumChange = onAlbumChange,
                        onView = onView,
                        onSelectingChange = onSelectingChange,
                    )
                },
                modifier = Modifier.fillMaxSize(),
            )
        else -> CollectionsScreen(bottomInset = bottomInset, onOpen = { onAlbumChange(it.id) })
    }
}

@Composable
private fun AlbumPane(
    albumId: String?,
    bottomInset: Dp,
    registry: TileRegistry,
    onAlbumChange: (String?) -> Unit,
    onView: (ViewerRequest) -> Unit,
    onSelectingChange: (Boolean) -> Unit,
) {
    if (albumId == null) {
        AlbumPlaceholder()
        return
    }
    val currentAlbum by rememberUpdatedState(albumId)
    AlbumScreen(
        albumId = albumId,
        registry = registry,
        onOpen = { onView(ViewerRequest(albumId, it.id)) },
        onBack = null,
        onMissing = { if (currentAlbum == albumId) onAlbumChange(null) },
        bottomInset = bottomInset,
        onSelectingChange = onSelectingChange,
    )
}

/**
 * The mode bar above the nav bar, or at its side on a short window, where the height is the
 * photos'.
 */
@Composable
private fun BottomBars(
    tab: Int,
    onTab: (Int) -> Unit,
    libraryMode: LibraryMode,
    onLibraryMode: (LibraryMode) -> Unit,
    collapsed: Boolean,
    short: Boolean,
    modifier: Modifier = Modifier,
) {
    val modeBar: @Composable (Modifier) -> Unit = { barModifier ->
        AnimatedVisibility(
            visible = tab == LIBRARY_TAB && !collapsed,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
            modifier = barModifier,
        ) {
            LibraryModeBar(mode = libraryMode, onSelect = onLibraryMode)
        }
    }
    val navBar: @Composable (Modifier) -> Unit = { barModifier ->
        PvotNavBar(
            selectedTab = tab,
            onTabClick = onTab,
            tabs = Tabs,
            compact = collapsed || short,
            modifier = barModifier.widthIn(max = PvotAdaptiveDefaults.ContentMaxWidth),
        )
    }
    if (short) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            navBar(Modifier.padding(bottom = 8.dp))
            modeBar(
                Modifier.align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
                    .padding(start = 22.dp, bottom = 20.dp)
            )
        }
    } else {
        Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            modeBar(Modifier.padding(bottom = 12.dp))
            navBar(Modifier.padding(bottom = 8.dp))
        }
    }
}
