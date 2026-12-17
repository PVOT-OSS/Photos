// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.viewer.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.prauga.pvot.designsystem.adaptive.PvotWindowHeight
import com.prauga.pvot.designsystem.adaptive.PvotWindowWidth
import com.prauga.pvot.designsystem.adaptive.rememberPvotWindowLayout
import com.prauga.pvot.designsystem.effects.pvotGlassBackdrop
import com.prauga.pvot.designsystem.effects.rememberPvotGlassBackdrop
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import org.prauga.photos.R
import org.prauga.photos.common.ui.ConfirmationLauncher
import org.prauga.photos.common.ui.TileRegistry
import org.prauga.photos.common.ui.thumbnailKey
import org.prauga.photos.common.ui.thumbnailRequest
import org.prauga.photos.media.model.CaptureDetails
import org.prauga.photos.media.model.MediaItem

private const val DRAG_SHRINK = 0.3f
private const val MAX_ZOOM = 6f
private const val ZOOMED_FRACTION = 0.01f
private const val HERO_START_SCALE = 0.85f
private val SideInfoGap = 32.dp

@Composable
fun ViewerScreen(
    source: String,
    startId: Long,
    registry: TileRegistry,
    onClose: () -> Unit,
    viewModel: ViewerViewModel =
        hiltViewModel<ViewerViewModel, ViewerViewModel.Factory>(key = "viewer:$source") {
            it.create(source)
        },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ConfirmationLauncher(viewModel.effects)
    if (!state.loaded) return
    val start = remember { state.items.indexOfFirst { it.id == startId }.coerceAtLeast(0) }
    ViewerContent(
        items = state.items,
        startIndex = start,
        details = state.details,
        registry = registry,
        actions =
            rememberMediaActions(
                onFavorite = { viewModel.onEvent(ViewerEvent.FavoriteToggled(it)) },
                onDelete = { viewModel.onEvent(ViewerEvent.DeleteRequested(it)) },
            ),
        onDetails = { viewModel.onEvent(ViewerEvent.DetailsRequested(it)) },
        onClose = onClose,
    )
}

@Composable
private fun ViewerContent(
    items: ImmutableList<MediaItem>,
    startIndex: Int,
    details: ImmutableMap<Long, CaptureDetails?>,
    registry: TileRegistry,
    actions: MediaActions,
    onDetails: (MediaItem) -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pager =
        rememberPagerState(startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))) { items.size }
    val current = items.getOrNull(pager.currentPage)
    val motion = rememberViewerMotion(items.getOrNull(startIndex), registry)
    var chrome by remember { mutableStateOf(true) }
    var info by remember { mutableStateOf(false) }
    var zoomed by remember { mutableStateOf(false) }

    ViewerEffects(items, pager, current, info, registry, onDetails, onClose)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val layout =
            viewerLayout(
                Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()),
                info,
            )
        val container = layout.area.size
        val dragFraction = motion.dragFraction(container.height)
        val dragScale = 1f - DRAG_SHRINK * dragFraction

        fun close() {
            if (motion.phase == Phase.Closing) return
            val item = current ?: return onClose()
            scope.launch {
                registry.reveal?.invoke(item)
                val from =
                    fitRect(item.aspectRatio, container)
                        .scaledAroundCenter(dragScale, motion.drag.value)
                info = false
                motion.close(item, from, registry.boundsOf(item.id))
                onClose()
            }
        }

        LaunchedEffect(Unit) {
            motion.open(motion.heroItem?.let { fitRect(it.aspectRatio, container) })
        }
        PullOnBack(motion, enabled = motion.isOpen && !info, container.height, ::close)
        BackHandler(enabled = info) { info = false }
        ImmersiveSystemBars(immersive = motion.isOpen && !chrome)

        val chromeVisible = motion.isOpen && chrome && abs(motion.drag.value.y) < 1f
        val backdrop = rememberPvotGlassBackdrop()
        // One backdrop element: two elements marked with the same backdrop overwrite each other's
        // recording.
        Box(Modifier.fillMaxSize().pvotGlassBackdrop(backdrop)) {
            ViewerBackground(immersive = !chrome, alpha = motion.backgroundAlpha(dragFraction))
            DraggablePhoto(motion, layout.area, dragScale, { motion.isOpen && !zoomed }, ::close) {
                ViewerPager(
                    pager = pager,
                    items = items,
                    isOpen = motion.isOpen,
                    chromeVisible = chromeVisible,
                    onTap = { chrome = !chrome },
                    onZoomedChange = { zoomed = it },
                )
            }
        }
        HeroOverlay(motion, container)
        ViewerChrome(
            item = current,
            items = items,
            currentIndex = pager.currentPage,
            onPick = { scope.launch { pager.scrollToPage(it) } },
            visible = chromeVisible,
            infoVisible = info,
            details = current?.let { details[it.id] },
            backdrop = backdrop,
            actions = actions,
            onBack = ::close,
            onInfo = { info = !info },
            placement = layout.placement,
        )
    }
}

@Composable
private fun ViewerEffects(
    items: ImmutableList<MediaItem>,
    pager: PagerState,
    current: MediaItem?,
    info: Boolean,
    registry: TileRegistry,
    onDetails: (MediaItem) -> Unit,
    onClose: () -> Unit,
) {
    val currentItems by rememberUpdatedState(items)
    val currentOnClose by rememberUpdatedState(onClose)
    val currentOnDetails by rememberUpdatedState(onDetails)
    LaunchedEffect(current?.id) { registry.hiddenId = current?.id }
    LaunchedEffect(info, current?.id) { if (info) current?.let(currentOnDetails) }
    DisposableEffect(Unit) { onDispose { registry.hiddenId = null } }
    LaunchedEffect(items.isEmpty()) { if (items.isEmpty()) currentOnClose() }
    // Keeps the shown item in place when items before it are added or removed.
    LaunchedEffect(pager) {
        var lastId = current?.id
        snapshotFlow { currentItems }
            .collect { list ->
                val index = list.indexOfFirst { it.id == lastId }
                if (index >= 0 && index != pager.currentPage) pager.scrollToPage(index)
                lastId = list.getOrNull(pager.currentPage)?.id
            }
    }
}

private class ViewerLayout(val area: Rect, val placement: ChromePlacement)

@Composable
private fun viewerLayout(full: Size, info: Boolean): ViewerLayout {
    val density = LocalDensity.current
    val window = rememberPvotWindowLayout()
    // Where the photo sits: above the hinge in tabletop posture, beside the info panel on a
    // wide window.
    val hingeTop = window.hinge?.takeIf { window.tabletop }?.bounds?.top?.toFloat()
    val sideInfo = window.width != PvotWindowWidth.Compact && hingeTop == null
    val sideRoom by
        animateFloatAsState(
            if (sideInfo && info) with(density) { (SideInfoWidth + SideInfoGap).toPx() } else 0f,
            label = "viewerSideRoom",
        )
    return ViewerLayout(
        area = Rect(0f, 0f, full.width - sideRoom, hingeTop ?: full.height),
        placement =
            ChromePlacement(
                sideInfo = sideInfo,
                photoEndInset = with(density) { sideRoom.toDp() },
                controlsTop = hingeTop?.let { with(density) { it.toDp() } },
                filmstrip = window.height != PvotWindowHeight.Compact,
            ),
    )
}

@Composable
private fun ViewerBackground(immersive: Boolean, alpha: Float, modifier: Modifier = Modifier) {
    val background by
        animateColorAsState(
            if (immersive) colorResource(R.color.viewer_immersive_background)
            else MaterialTheme.colorScheme.background,
            label = "viewerBackground",
        )
    Box(modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }.background(background))
}

@Composable
private fun HeroOverlay(motion: ViewerMotion, container: Size) {
    if (motion.isOpen) return
    val item = motion.heroItem ?: return
    val to = motion.heroTo ?: fitRect(item.aspectRatio, container)
    val from = motion.heroFrom ?: to.scaledAroundCenter(HERO_START_SCALE)
    val closingToNowhere = motion.phase == Phase.Closing && motion.heroTo == null
    val alpha = if (closingToNowhere) 1f - motion.progress.value else 1f
    HeroImage(item, lerpRect(from, to, motion.progress.value), alpha)
}

@Composable
private fun ViewerPager(
    pager: PagerState,
    items: ImmutableList<MediaItem>,
    isOpen: Boolean,
    chromeVisible: Boolean,
    onTap: () -> Unit,
    onZoomedChange: (Boolean) -> Unit,
) {
    HorizontalPager(
        state = pager,
        beyondViewportPageCount = 1,
        pageSpacing = 16.dp,
        key = { items[it].id },
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        val item = items[page]
        val isCurrent = page == pager.currentPage
        if (item.isVideo) {
            VideoPage(
                item = item,
                playing = isOpen && isCurrent && !pager.isScrollInProgress,
                chromeVisible = chromeVisible,
                onTap = onTap,
            )
        } else {
            PhotoPage(item, isCurrent, onTap, onZoomedChange)
        }
    }
}

@Composable
private fun PhotoPage(
    item: MediaItem,
    isCurrent: Boolean,
    onTap: () -> Unit,
    onZoomedChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val state =
        rememberZoomableImageState(
            rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = MAX_ZOOM))
        )
    val request =
        remember(item.cacheKey) {
            ImageRequest.Builder(context)
                .data(item.uri)
                .placeholderMemoryCacheKey(thumbnailKey(item))
                .memoryCacheKey("full:${item.cacheKey}")
                .build()
        }
    if (isCurrent) {
        LaunchedEffect(state) {
            snapshotFlow { (state.zoomableState.zoomFraction ?: 0f) > ZOOMED_FRACTION }
                .collect { onZoomedChange(it) }
        }
    } else {
        LaunchedEffect(Unit) { state.zoomableState.resetZoom(animationSpec = snap()) }
    }
    ZoomableAsyncImage(
        model = request,
        contentDescription = item.displayName,
        state = state,
        modifier = Modifier.fillMaxSize(),
        onClick = { onTap() },
    )
}

@Composable
private fun HeroImage(item: MediaItem, rect: Rect, alpha: Float) {
    val context = LocalContext.current
    val density = LocalDensity.current
    AsyncImage(
        model = remember(item.cacheKey) { thumbnailRequest(context, item) },
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
            Modifier.offset { IntOffset(rect.left.toInt(), rect.top.toInt()) }
                .size(with(density) { rect.width.toDp() }, with(density) { rect.height.toDp() })
                .graphicsLayer { this.alpha = alpha },
    )
}

@Composable
private fun ImmersiveSystemBars(immersive: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, immersive) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (immersive) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}
