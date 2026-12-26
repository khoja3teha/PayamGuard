package ir.payamguard.sms.ui

import android.provider.Telephony
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.domain.CalibratedDateFormatter
import ir.payamguard.sms.sms.SmsItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

@Composable
fun ChatMessageScrollerRail(
    messages: List<SmsItem>,
    listState: LazyListState,
    contactName: String,
    settings: AppSettings,
    isDarkTheme: Boolean,
    isEnglish: Boolean,
    modifier: Modifier = Modifier
) {
    if (messages.size < 4) return

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val accent = LocalAppPaletteTokens.current.accent

    val railOnLeft = !isEnglish

    val stopIndices = remember(messages.size) {
        val total = messages.size
        val maxStops = 24
        if (total <= maxStops) List(total) { it }
        else List(maxStops) { i -> ((i.toFloat() / (maxStops - 1).toFloat()) * (total - 1)).roundToInt().coerceIn(0, total - 1) }
    }

    val currentMsgIndex by remember(messages.size) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) (messages.size - 1).coerceAtLeast(0)
            else {
                val viewportMid = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                val centered = visible.minByOrNull { abs((it.offset + it.size / 2) - viewportMid) }
                (centered?.index ?: listState.firstVisibleItemIndex).coerceIn(0, (messages.size - 1).coerceAtLeast(0))
            }
        }
    }

    val showJumpToBottom by remember(messages.size) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            messages.size >= 6 && lastVisible < (messages.size - 2)
        }
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(1f) }
    var scrubMsgIndex by remember { mutableIntStateOf((messages.size - 1).coerceAtLeast(0)) }
    var railHeightPx by remember { mutableFloatStateOf(1f) }
    var railActiveRecently by remember { mutableStateOf(false) }

    val isScrolling = listState.isScrollInProgress
    LaunchedEffect(isScrolling, isScrubbing) {
        if (isScrolling || isScrubbing) railActiveRecently = true
        else {
            delay(2100L)
            railActiveRecently = false
        }
    }

    val railAlpha by animateFloatAsState(
        targetValue = if (isScrubbing) 1f else if (railActiveRecently) 0.92f else 0.44f,
        animationSpec = tween(260),
        label = "rail_alpha"
    )

    val activeStopFloat = remember(currentMsgIndex, isScrubbing, scrubFraction, stopIndices.size, messages.size) {
        if (isScrubbing) scrubFraction * (stopIndices.size - 1).coerceAtLeast(1)
        else {
            val msgFrac = if (messages.size > 1) currentMsgIndex.toFloat() / (messages.size - 1).toFloat() else 1f
            msgFrac * (stopIndices.size - 1).coerceAtLeast(1)
        }
    }

    fun jumpFromRailY(rawY: Float, smooth: Boolean) {
        val h = railHeightPx.coerceAtLeast(1f)
        val frac = (rawY / h).coerceIn(0f, 1f)
        scrubFraction = frac
        val targetStop = (frac * (stopIndices.size - 1)).roundToInt().coerceIn(0, stopIndices.lastIndex)
        val targetMsgIdx = stopIndices[targetStop].coerceIn(0, messages.lastIndex)
        if (targetMsgIdx != scrubMsgIndex || !isScrubbing) {
            scrubMsgIndex = targetMsgIdx
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            SoundEffectsManager.play(context, AmessagesSound.WHEEL_TICK)
            scope.launch {
                if (smooth) listState.animateScrollToItem(targetMsgIdx) else listState.scrollToItem(targetMsgIdx)
            }
        }
    }

    val railSurfaceBg = if (isDarkTheme) Color(0xCC11141D) else Color(0xDCF8FAFC)
    val railBorderCol = if (isDarkTheme) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
    val sentTickCol = accent
    val recvTickCol = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val previewBg = if (isDarkTheme) Color(0xF2151923) else Color(0xF6FFFFFF)
    val previewPrimaryInk = if (isDarkTheme) Color(0xFFF3F4F6) else Color(0xFF111827)
    val previewSecondaryInk = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)

    val railHeightDp = remember(stopIndices.size) { (stopIndices.size * 10 + 28).coerceIn(120, 272).dp }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(if (railOnLeft) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight)
                .padding(horizontal = 5.dp)
                .graphicsLayer { alpha = railAlpha }
        ) {
            Box(
                modifier = Modifier
                    .width(26.dp)
                    .height(railHeightDp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isScrubbing || railActiveRecently) railSurfaceBg else Color.Transparent)
                    .border(
                        width = if (isScrubbing || railActiveRecently) 0.7.dp else 0.dp,
                        color = if (isScrubbing) accent.copy(alpha = 0.45f) else railBorderCol,
                        shape = RoundedCornerShape(999.dp)
                    )
                    .onSizeChanged { railHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                    .pointerInput(messages.size, stopIndices) {
                        detectTapGestures { offset ->
                            isScrubbing = true
                            jumpFromRailY(offset.y, smooth = true)
                            scope.launch { delay(650L); isScrubbing = false }
                        }
                    }
                    .pointerInput(messages.size, stopIndices) {
                        detectVerticalDragGestures(
                            onDragStart = { offset -> isScrubbing = true; jumpFromRailY(offset.y, smooth = false) },
                            onVerticalDrag = { change, _ -> change.consume(); jumpFromRailY(change.position.y, smooth = false) },
                            onDragEnd = { isScrubbing = false; SoundEffectsManager.cancelPendingTicks() },
                            onDragCancel = { isScrubbing = false; SoundEffectsManager.cancelPendingTicks() }
                        )
                    }
                    .padding(vertical = 12.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val count = stopIndices.size
                    if (count < 2 || h <= 2f) return@Canvas

                    val stepY = h / (count - 1).toFloat()
                    val minTickW = 6.dp.toPx()
                    val maxTickW = (w - 8.dp.toPx()).coerceAtLeast(13.dp.toPx())
                    val tickH = 2.4.dp.toPx()
                    val edgePad = 4.dp.toPx()

                    for (i in 0 until count) {
                        val msgIdx = stopIndices[i]
                        val msg = messages.getOrNull(msgIdx)
                        val isSent = msg?.type == Telephony.Sms.MESSAGE_TYPE_SENT
                        val dist = abs(i.toFloat() - activeStopFloat)
                        val spread = if (isScrubbing) 2.8f else 1.8f
                        val boost = if (dist < spread) (0.5f * (1f + cos((dist / spread) * Math.PI))).toFloat() else 0f

                        val isActiveTick = dist < 0.52f
                        val baseW = if (isSent) minTickW * 1.18f else minTickW * 0.88f
                        val curW = baseW + (maxTickW - baseW) * boost
                        val curH = if (isActiveTick) tickH * 1.35f else tickH
                        val cy = i * stepY

                        val leftX = if (railOnLeft) edgePad else (w - edgePad - curW)
                        val tickColor = when {
                            isActiveTick -> sentTickCol
                            isSent -> sentTickCol.copy(alpha = 0.34f + 0.42f * boost)
                            else -> recvTickCol.copy(alpha = 0.32f + 0.42f * boost)
                        }

                        drawRoundRect(
                            color = tickColor,
                            topLeft = Offset(leftX, cy - curH * 0.5f),
                            size = Size(curW, curH),
                            cornerRadius = CornerRadius(curH * 0.5f, curH * 0.5f)
                        )
                    }
                }
            }
        }

        val previewMsg = messages.getOrNull(scrubMsgIndex)
        AnimatedVisibility(
            visible = isScrubbing && previewMsg != null,
            enter = fadeIn(tween(130)) + scaleIn(initialScale = 0.92f, animationSpec = tween(140)),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.92f, animationSpec = tween(140)),
            modifier = Modifier
                .align(if (railOnLeft) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight)
                .padding(start = if (railOnLeft) 38.dp else 12.dp, end = if (railOnLeft) 12.dp else 38.dp)
                .offset {
                    val railH = with(density) { railHeightDp.toPx() }
                    val offsetY = ((scrubFraction - 0.5f) * (railH - with(density) { 36.dp.toPx() })).roundToInt()
                    IntOffset(0, offsetY)
                }
        ) {
            if (previewMsg != null) {
                val isSent = previewMsg.type == Telephony.Sms.MESSAGE_TYPE_SENT
                val senderLabel = if (isSent) (if (isEnglish) "You" else "شما") else contactName.ifBlank { previewMsg.address }
                val tsLabel = remember(previewMsg.date, settings.calendarType, settings.jalaliDayOffset, settings.language) {
                    CalibratedDateFormatter.formatListTimestamp(previewMsg.date, settings.calendarType, settings.jalaliDayOffset, settings.language)
                }
                val snippet = remember(previewMsg.body, settings.inboxPrivacyBlurPreview) {
                    if (settings.inboxPrivacyBlurPreview) "••••••"
                    else previewMsg.body.replace('\n', ' ').trim().ifBlank { "…" }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = previewBg,
                    border = BorderStroke(0.9.dp, accent.copy(alpha = 0.40f)),
                    shadowElevation = if (isDarkTheme) 12.dp else 7.dp,
                    modifier = Modifier.widthIn(min = 148.dp, max = 228.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (isSent) accent else recvTickCol))
                            Text(senderLabel, color = previewPrimaryInk, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Text("· $tsLabel", color = previewSecondaryInk, fontSize = 10.5.sp, maxLines = 1)
                        }
                        Text(snippet, color = previewPrimaryInk.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${scrubMsgIndex + 1} / ${messages.size}", color = accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showJumpToBottom && !isScrubbing,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.85f, animationSpec = tween(140)),
            modifier = Modifier
                .align(if (railOnLeft) AbsoluteAlignment.BottomLeft else AbsoluteAlignment.BottomRight)
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .shadow(elevation = if (isDarkTheme) 10.dp else 6.dp, shape = CircleShape, ambientColor = Color.Black.copy(alpha = 0.4f))
                    .clip(CircleShape)
                    .background(previewBg)
                    .border(0.9.dp, railBorderCol, CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                        scope.launch { listState.animateScrollToItem(messages.size) }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.KeyboardArrowDown, if (isEnglish) "Jump to latest" else "رفتن به آخرین پیام", tint = accent, modifier = Modifier.size(22.dp))
            }
        }
    }
}
