package ir.payamguard.sms.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Empty Chat State ("No messages yet") matching the Beui empty-conversation animation:
 * faded ghost chat-list card with skeleton rows, two choreographed floating chat bubbles
 * that pop in sequentially with gentle floating motion, bold title, subtitle, and high-contrast pill CTA.
 */
@Composable
fun BeuiEmptyChatState(
    displayName: String,
    isEnglish: Boolean,
    onStartMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val canvasBg = MaterialTheme.colorScheme.background
    val cardBg = if (isDark) Color(0xFF121216) else Color(0xFFF3F4F6)
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)
    val skeletonBar = if (isDark) Color(0xFF202026) else Color(0xFFE2E4E9)
    val incomingBubbleBg = if (isDark) Color(0xFF212127) else Color(0xFFE5E7EB)
    val incomingBubbleInk = if (isDark) Color(0xFFF4F4F5) else Color(0xFF111827)
    val primaryInk = if (isDark) Color(0xFFF4F4F5) else Color(0xFF111827)
    val secondaryInk = if (isDark) Color(0xFF7A7A85) else Color(0xFF6B7280)
    val ctaBg = if (isDark) Color(0xFFF4F4F5) else Color(0xFF111827)
    val ctaInk = if (isDark) Color(0xFF09090B) else Color(0xFFFFFFFF)
    val accentBlue = Color(0xFF0A84FF)

    var showFirstBubble by remember { mutableStateOf(false) }
    var showSecondBubble by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(380L)
        showFirstBubble = true
        delay(680L)
        showSecondBubble = true
    }

    val infiniteTransition = rememberInfiniteTransition(label = "empty_chat_bob")
    val bobOffset by infiniteTransition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob_y"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Illustration: Ghost skeleton card + 2 choreographed floating bubbles (physical LTR stage)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = Modifier
                    .width(292.dp)
                    .height(234.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                // Faded ghost conversation list card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(194.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(cardBg)
                        .border(0.8.dp, cardBorder, RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        GhostContactRow(
                            avatarColor = Color(0xFFE11D48),
                            initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A",
                            isRoundedSquare = true,
                            showOnlineDot = false,
                            barColor = skeletonBar,
                            alpha = 0.85f
                        )
                        GhostContactRow(
                            avatarColor = Color(0xFF6366F1),
                            initial = "M",
                            isRoundedSquare = false,
                            showOnlineDot = true,
                            barColor = skeletonBar,
                            alpha = 0.62f
                        )
                        GhostContactRow(
                            avatarColor = Color(0xFFF59E0B),
                            initial = "S",
                            isRoundedSquare = false,
                            showOnlineDot = false,
                            barColor = skeletonBar,
                            alpha = 0.36f
                        )
                    }

                    // Bottom gradient fade mask blending card into background
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, canvasBg.copy(alpha = 0.96f))
                                )
                            )
                    )
                }

                // Bubble 1 (top-left incoming dark bubble)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 6.dp, top = 0.dp)
                        .offset(y = bobOffset.dp)
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showFirstBubble,
                        enter = fadeIn(tween(260)) +
                            scaleIn(
                                initialScale = 0.82f,
                                animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)
                            ) +
                            slideInVertically(tween(260)) { it / 4 }
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(incomingBubbleBg)
                                .border(0.8.dp, Color.White.copy(alpha = if (isDark) 0.08f else 0.0f), RoundedCornerShape(18.dp))
                                .padding(horizontal = 15.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = if (isEnglish) "Table for four at 8?\nSaving you a seat"
                                else "سلام! چطوری؟\nوقتت آزاده صحبت کنیم؟",
                                color = incomingBubbleInk,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }
                }

                // Bubble 2 (mid-right outgoing vibrant blue pill bubble)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 6.dp, top = 8.dp)
                        .offset(y = (-bobOffset).dp)
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showSecondBubble,
                        enter = fadeIn(tween(260)) +
                            scaleIn(
                                initialScale = 0.80f,
                                animationSpec = spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessMediumLow)
                            ) +
                            slideInVertically(tween(260)) { it / 3 }
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(accentBlue)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = if (isEnglish) "On my way!" else "الان در راهم!",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = if (isEnglish) "No messages yet" else "هنوز پیامی ردوبدل نشده",
            color = primaryInk,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = if (isEnglish) {
                "Say hi to $displayName. Your chats will show up here."
            } else {
                "به $displayName سلام کنید. پیام‌های این گفتگو همین‌جا نمایش داده می‌شوند."
            },
            color = secondaryInk,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(Modifier.height(22.dp))

        // High-contrast pill CTA matching "New message" in reference video
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(ctaBg)
                .clickable(onClick = onStartMessage)
                .padding(horizontal = 24.dp, vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isEnglish) "New message" else "ارسال پیام جدید",
                color = ctaInk,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun GhostContactRow(
    avatarColor: Color,
    initial: String,
    isRoundedSquare: Boolean,
    showOnlineDot: Boolean,
    barColor: Color,
    alpha: Float
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(38.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(if (isRoundedSquare) RoundedCornerShape(10.dp) else CircleShape)
                    .background(avatarColor.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (showOnlineDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF10B981))
                        .border(1.5.dp, Color(0xFF121216), CircleShape)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(barColor)
            )
            Box(
                modifier = Modifier
                    .width(142.dp)
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(barColor.copy(alpha = 0.7f))
            )
        }
    }
}
