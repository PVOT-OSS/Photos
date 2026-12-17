// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.viewer.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.launch
import org.prauga.photos.common.ui.TileRegistry
import org.prauga.photos.media.model.MediaItem

private const val DISMISS_VELOCITY = 1800f
private const val BACK_DRAG_SHARE = 0.25f
private val DismissDistance = 160.dp

internal enum class Phase {
    Opening,
    Open,
    Closing,
}

private val OpenSpring = spring<Float>(dampingRatio = 0.86f, stiffness = 420f)
private val CloseSpring = spring<Float>(dampingRatio = 0.9f, stiffness = 480f)
private val SnapBackSpring =
    spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = 500f,
        visibilityThreshold = Offset(1f, 1f),
    )

/**
 * The viewer's open and close animation: a hero image flies between the grid tile and the fitted
 * photo while [progress] runs, and [drag] moves the photo while it is pulled down to close.
 */
@Stable
internal class ViewerMotion(startItem: MediaItem?, startBounds: Rect?) {
    var phase by mutableStateOf(Phase.Opening)
        private set

    val progress = Animatable(0f)
    val drag = Animatable(Offset.Zero, Offset.VectorConverter)

    var heroItem by mutableStateOf(startItem)
        private set

    var heroFrom by mutableStateOf(startBounds)
        private set

    var heroTo by mutableStateOf<Rect?>(null)
        private set

    val isOpen: Boolean
        get() = phase == Phase.Open

    suspend fun open(target: Rect?) {
        heroTo = target
        progress.animateTo(1f, OpenSpring)
        phase = Phase.Open
    }

    suspend fun close(item: MediaItem, from: Rect, to: Rect?) {
        heroItem = item
        heroFrom = from
        heroTo = to
        phase = Phase.Closing
        progress.snapTo(0f)
        progress.animateTo(1f, CloseSpring)
    }

    fun dragFraction(height: Float): Float = (abs(drag.value.y) / (height / 2)).coerceIn(0f, 1f)

    fun backgroundAlpha(dragFraction: Float): Float =
        when (phase) {
            Phase.Opening -> progress.value
            Phase.Open -> 1f - dragFraction
            Phase.Closing -> (1f - progress.value) * (1f - dragFraction)
        }
}

@Composable
internal fun rememberViewerMotion(startItem: MediaItem?, registry: TileRegistry): ViewerMotion =
    remember {
        ViewerMotion(startItem, startItem?.let { registry.boundsOf(it.id) })
    }

/**
 * The predictive back gesture pulls the photo down as a drag would, then closes or springs back.
 */
@Composable
internal fun PullOnBack(
    motion: ViewerMotion,
    enabled: Boolean,
    height: Float,
    onClose: () -> Unit,
) {
    PredictiveBackHandler(enabled = enabled) { events ->
        try {
            events.collect {
                motion.drag.snapTo(Offset(0f, it.progress * height * BACK_DRAG_SHARE))
            }
            onClose()
        } catch (e: CancellationException) {
            motion.drag.animateTo(Offset.Zero, SnapBackSpring)
            throw e
        }
    }
}

/** Composed while hidden, so the full image loads during the opening animation. */
@Composable
internal fun DraggablePhoto(
    motion: ViewerMotion,
    area: Rect,
    dragScale: Float,
    canDrag: () -> Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissDistance = with(density) { DismissDistance.toPx() }
    Box(
        Modifier.size(with(density) { area.width.toDp() }, with(density) { area.height.toDp() })
            .graphicsLayer {
                alpha = if (motion.isOpen) 1f else 0f
                translationX = motion.drag.value.x
                translationY = motion.drag.value.y
                scaleX = dragScale
                scaleY = dragScale
            }
            .dismissGesture(
                enabled = canDrag,
                onDrag = { scope.launch { motion.drag.snapTo(it) } },
                onRelease = { offset, velocity ->
                    if (offset.y > dismissDistance || velocity.y > DISMISS_VELOCITY) onDismiss()
                    else scope.launch { motion.drag.animateTo(Offset.Zero, SnapBackSpring) }
                },
            )
    ) {
        content()
    }
}
