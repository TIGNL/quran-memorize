@file:OptIn(ExperimentalFoundationApi::class)

package com.qurani.app

import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

// Gap between two cards in the player.
private val CardGap = 2.dp

// One block of cards: only its four outer corners are rounded.
// The block is every surah (top to bottom) with all its ayahs (right to left).
// In RTL, start is right and end is left.
private fun groupShape(
    topRight: Boolean,
    bottomRight: Boolean,
    topLeft: Boolean,
    bottomLeft: Boolean,
): Shape = RoundedCornerShape(
    topStart = if (topRight) Radius else 0.dp,
    bottomStart = if (bottomRight) Radius else 0.dp,
    topEnd = if (topLeft) Radius else 0.dp,
    bottomEnd = if (bottomLeft) Radius else 0.dp,
)

// Everything between the finger and the player on the ayah cards.
// Sources scroll up and down; the ayahs of the open source scroll sideways.
// The player is the only source of truth: a pager either follows it, or is
// being dragged and reports the card it came to rest on.
@Composable
internal fun CardPager(vm: PlayerViewModel, style: TextStyle) {
    Box(Modifier.fillMaxSize().cardTaps(vm)) {
        // No glow at the ends.
        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
            SourcesPager(vm, style)
        }
    }
}

@Composable
private fun SourcesPager(vm: PlayerViewModel, style: TextStyle) {
    key(vm.isSurahSource()) {
        val count = vm.sourceCount()
        val position = vm.sourcePosition()
        val sync = rememberPagerSync(
            state = remember { PagerState(currentPage = position) { count } },
            // Reading the ayahs makes a change of source observable.
            target = { vm.ayahs.size; vm.sourcePosition() },
            onDrag = vm::holdForSwipe,
            onSettled = vm::openSourceAt,
        )
        // The card being left keeps its ayah until it is off screen.
        val last = remember { arrayOfNulls<Pair<Int, Ayah?>>(1) }
        val ayah = vm.currentAyah()
        SideEffect {
            if (sync.state.currentPage == position && !sync.state.isScrollInProgress) last[0] = position to ayah
        }
        Box(Modifier.fillMaxSize()) {
            VerticalPager(
                state = sync.state,
                modifier = Modifier.fillMaxSize().nestedScroll(rememberHardEnds(sync.state, true)),
                pageSpacing = CardGap,
            ) { page ->
                if (page == position) {
                    AyahsPager(vm, position, style)
                } else {
                    val left = last[0]
                    AyahCardBody(
                        ayah = if (left != null && left.first == page) left.second else vm.sourceFirstAyah(page),
                        activeWord = -1,
                        style = style,
                        showPaused = false,
                        modifier = Modifier.fillMaxSize(),
                        shape = groupShape(
                            topRight = page == 0,
                            bottomRight = page == count - 1,
                            topLeft = false,
                            bottomLeft = false,
                        ),
                    )
                }
            }
            if (sync.rewinding) TouchBlocker()
        }
    }
}

@Composable
private fun AyahsPager(vm: PlayerViewModel, source: Int, style: TextStyle) {
    val first = vm.firstIndex()
    val count = vm.ayahs.size - first
    val total = vm.sourceCount()
    val target = (vm.index - first).coerceIn(0, (count - 1).coerceAtLeast(0))
    // Not saveable: a source opened again starts from its current ayah.
    val state = remember(source) { PagerState(currentPage = target) { count } }
    val sync = rememberPagerSync(
        state = state,
        target = {
            vm.ayahs.size
            val page = vm.index - first
            // A page being left stays where it is.
            if (vm.sourcePosition() == source) page.coerceIn(0, (count - 1).coerceAtLeast(0)) else state.currentPage
        },
        onDrag = vm::holdForSwipe,
        onSettled = { vm.goToAyah(it + first) },
    )
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = state,
            modifier = Modifier.fillMaxSize().nestedScroll(rememberHardEnds(state, false)),
            pageSpacing = CardGap,
        ) { page ->
            val current = page == target
            AyahCardBody(
                ayah = if (current) vm.currentAyah() else vm.ayahAt(page + first),
                activeWord = if (current) vm.wordIndex else -1,
                style = style,
                showPaused = current && vm.currentAyah() != null && !vm.isPlaying && !vm.inGap && !vm.silencedBySwipe,
                modifier = Modifier.fillMaxSize(),
                shape = groupShape(
                    topRight = source == 0 && page == 0,
                    bottomRight = source == total - 1 && page == 0,
                    topLeft = source == 0 && page == count - 1,
                    bottomLeft = source == total - 1 && page == count - 1,
                ),
            )
        }
        if (sync.rewinding) TouchBlocker()
    }
}

private class PagerSync(val state: PagerState) {
    var dragging by mutableStateOf(false)
    var rewinding by mutableStateOf(false)
}

@Composable
private fun rememberPagerSync(
    state: PagerState,
    target: () -> Int,
    onDrag: () -> Unit,
    onSettled: (Int) -> Unit,
): PagerSync {
    val sync = remember(state) { PagerSync(state) }
    val latestTarget by rememberUpdatedState(target)
    val latestDrag by rememberUpdatedState(onDrag)
    val latestSettled by rememberUpdatedState(onSettled)

    // Finger: report the card it comes to rest on.
    LaunchedEffect(sync) {
        state.interactionSource.interactions.collectLatest {
            if (it is DragInteraction.Start) {
                if (!sync.dragging) {
                    sync.dragging = true
                    latestDrag()
                }
            } else if (it is DragInteraction.Stop || it is DragInteraction.Cancel) {
                withFrameNanos { }
                snapshotFlow { state.isScrollInProgress }.first { moving -> !moving }
                val page = state.currentPage
                // Rest exactly on the card, leaving no scroll distance behind.
                state.scrollToPage(page)
                latestSettled(page)
                sync.dragging = false
            }
        }
    }
    // Player: follow it whenever no finger is dragging.
    LaunchedEffect(sync) {
        snapshotFlow { if (sync.dragging) -1 else latestTarget() }.collectLatest { page ->
            if (page >= 0) sync.follow(page)
        }
    }
    return sync
}

// Scrolls through every card up to the page, in a short fixed time.
private suspend fun PagerSync.follow(page: Int) {
    while (true) {
        val pages = page - state.currentPage - state.currentPageOffsetFraction
        if (pages == 0f) return
        val stride = state.layoutInfo.pageSize + state.layoutInfo.pageSpacing
        val long = abs(pages) > 1.5f
        try {
            if (long) rewinding = true
            if (stride > 0) state.animateScrollBy(pages * stride, tween(if (long) 512 else 256))
            state.scrollToPage(page)
            return
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            // A touch stopped the scroll: finish it unless it became a drag.
            snapshotFlow { state.isScrollInProgress }.first { moving -> !moving }
            withFrameNanos { }
            if (dragging) return
        } finally {
            rewinding = false
        }
    }
}

// Stops a finger from moving the first or last card further out.
@Composable
private fun rememberHardEnds(state: PagerState, vertical: Boolean): NestedScrollConnection =
    remember(state, vertical) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                // Positive means toward the next card: right, or up.
                val forward = if (vertical) -available.y else available.x
                val position = state.currentPage + state.currentPageOffsetFraction
                val outward = (forward > 0f && position >= state.pageCount - 1f) ||
                    (forward < 0f && position <= 0f)
                return when {
                    !outward -> Offset.Zero
                    vertical -> Offset(0f, available.y)
                    else -> Offset(available.x, 0f)
                }
            }
        }
    }

// Covers a long automatic scroll so that touches do not reach it.
@Composable
private fun TouchBlocker() {
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent().changes.forEach { it.consume() }
            }
        },
    )
}

// Clean taps only; swipes are consumed by the pagers.
private fun Modifier.cardTaps(vm: PlayerViewModel) = pointerInput(vm) {
    val slop = viewConfiguration.touchSlop
    val tapDelayMs = 256L
    val bandPx = 128.dp.toPx()
    val dividerPx = 2.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val bandTop = (size.height - bandPx - dividerPx * 2) / 2f + dividerPx
        val onText = down.position.y in bandTop..(bandTop + bandPx)
        var swiped = down.isConsumed
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (change.isConsumed || (change.position - down.position).getDistance() > slop) swiped = true
            if (!change.pressed) break
        }
        if (swiped) return@awaitEachGesture
        if (!onText) {
            // Outside the band: one tap toggles play/pause.
            vm.togglePlay()
            return@awaitEachGesture
        }
        // On the ayah band: one tap repeats the ayah, two restart the source.
        val second = withTimeoutOrNull(tapDelayMs) { awaitFirstDown(requireUnconsumed = false) }
        if (second == null) {
            vm.repeatCurrentAyah()
            return@awaitEachGesture
        }
        // Both taps must be on the ayah band for a double tap.
        val secondOnText = second.position.y in bandTop..(bandTop + bandPx)
        var swipe = second.isConsumed
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == second.id } ?: break
            if (change.isConsumed || (change.position - second.position).getDistance() > slop) swipe = true
            if (!change.pressed) break
        }
        // A swipe right after a tap is only a swipe.
        if (!swipe) {
            if (secondOnText) {
                vm.restartSource()
            } else {
                // Two separate taps: repeat the ayah, then play/pause.
                vm.repeatCurrentAyah()
                vm.togglePlay()
            }
        }
    }
}
