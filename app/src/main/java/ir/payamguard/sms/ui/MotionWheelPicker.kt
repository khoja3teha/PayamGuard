package ir.payamguard.sms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Native Jetpack Compose 3D Drum WheelPicker inspired by Motion's WheelPicker:
 * - Smooth physics-based snap scrolling (`rememberSnapFlingBehavior`)
 * - 3D cylindrical rotationX + scale + opacity falloff away from the center row
 * - Soft top & bottom fade masks matching the surrounding surface color
 * - Crisp mechanical watch-detent tick sound (`AmessagesSound.WHEEL_TICK`) + subtle haptic per step
 * - Self-contained vertical nested-scroll capture so dragging the wheel never fights parent scrolling
 */
@Composable
fun MotionWheelPicker(
    options: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    visibleCount: Int = 5,
    itemHeight: Dp = 38.dp,
    soundEnabled: Boolean = true,
    tabularNums: Boolean = false,
    fadeBgColor: Color = BeuiSettingsTokens.cardBg(),
    selectedInkColor: Color = BeuiSettingsTokens.primaryInk(),
    unselectedInkColor: Color = BeuiSettingsTokens.secondaryInk()
) {
    if (options.isEmpty()) return

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val safeSelected = selectedIndex.coerceIn(0, options.lastIndex)
    val latestOnChange by rememberUpdatedState(onSelectedIndexChange)
    val latestSound by rememberUpdatedState(soundEnabled)
    val latestOptionsSize by rememberUpdatedState(options.size)

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeSelected)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    val halfVisible = (visibleCount / 2).coerceAtLeast(1)
    val totalHeight = itemHeight * (halfVisible * 2 + 1)
    val itemHeightPx = with(density) { itemHeight.toPx() }.coerceAtLeast(1f)

    // Compute which item is currently centered based on scroll index + pixel offset
    val centeredIndex by remember(options.size, itemHeightPx) {
        derivedStateOf {
            val base = listState.firstVisibleItemIndex
            val frac = (listState.firstVisibleItemScrollOffset / itemHeightPx).roundToInt()
            (base + frac).coerceIn(0, (latestOptionsSize - 1).coerceAtLeast(0))
        }
    }

    var lastReportedIdx by remember { mutableIntStateOf(safeSelected) }

    // Emit live selection & play tactile wheel tick whenever centered index steps to a new item
    LaunchedEffect(listState) {
        snapshotFlow { centeredIndex }
            .distinctUntilChanged()
            .collect { idx ->
                if (idx != lastReportedIdx) {
                    lastReportedIdx = idx
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (latestSound) {
                        SoundEffectsManager.play(context, AmessagesSound.WHEEL_TICK, forcePreview = true)
                    }
                    latestOnChange(idx)
                }
            }
    }

    // Sync external changes (e.g. quick presets or month length clamping) smoothly onto the drum
    LaunchedEffect(safeSelected, options.size) {
        if (safeSelected != lastReportedIdx) {
            lastReportedIdx = safeSelected
            if (!listState.isScrollInProgress) {
                listState.animateScrollToItem(safeSelected)
            }
        }
    }

    // Consume residual vertical scroll deltas so spinning the wheel inside a scrollable screen feels locked & effortless
    val trapVerticalScroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                return Offset(0f, available.y)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                return Velocity(0f, available.y)
            }
        }
    }

    Box(
        modifier = modifier
            .height(totalHeight)
            .nestedScroll(trapVerticalScroll)
            .drawWithContent {
                drawContent()
                val fadeH = size.height * 0.34f
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(fadeBgColor, fadeBgColor.copy(alpha = 0.65f), Color.Transparent),
                        startY = 0f,
                        endY = fadeH
                    )
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, fadeBgColor.copy(alpha = 0.65f), fadeBgColor),
                        startY = size.height - fadeH,
                        endY = size.height
                    )
                )
            },
        contentAlignment = Alignment.Center
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = itemHeight * halfVisible),
            modifier = Modifier.fillMaxSize()
        ) {
            items(options.size) { index ->
                val exactCenterPos = listState.firstVisibleItemIndex +
                    (listState.firstVisibleItemScrollOffset / itemHeightPx)
                val dist = (index - exactCenterPos).coerceIn(-3.5f, 3.5f)
                val absDist = abs(dist)
                val isCenter = absDist < 0.45f

                val scale = (1f - absDist * 0.085f).coerceIn(0.74f, 1f)
                val alpha = (1f - absDist * 0.30f).coerceIn(0.22f, 1f)
                val rotX = (-dist * 24f).coerceIn(-68f, 68f)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .graphicsLayer {
                            rotationX = rotX
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                            cameraDistance = 12f * density.density
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            scope.launch {
                                listState.animateScrollToItem(index)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = options[index],
                        color = if (isCenter) selectedInkColor else unselectedInkColor,
                        fontSize = if (isCenter) 15.sp else 13.5.sp,
                        fontWeight = if (isCenter) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = if (tabularNums) FontFamily.Monospace else FontFamily.Default,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
