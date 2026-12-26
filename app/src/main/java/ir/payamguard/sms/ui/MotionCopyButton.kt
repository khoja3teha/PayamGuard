package ir.payamguard.sms.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun MotionCopyButton(
    value: String,
    isDarkTheme: Boolean,
    isEnglish: Boolean,
    modifier: Modifier = Modifier,
    bubbleInkColor: Color? = null,
    sound: Boolean = true,
    showLabel: Boolean = true,
    alwaysShowLabel: Boolean = false,
    onCopied: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var copied by remember { mutableStateOf(false) }
    var copyNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(copyNonce) {
        if (copyNonce > 0) {
            copied = true
            delay(1500L)
            copied = false
        }
    }

    val isLightInk = (bubbleInkColor?.luminance() ?: if (isDarkTheme) 0.9f else 0.1f) > 0.5f
    val confirmedGreen = if (isLightInk) Color(0xFF34D399) else Color(0xFF059669)
    val confirmedBg = if (isLightInk) Color(0xD9111827) else Color(0xE6FFFFFF)

    val containerBg by animateColorAsState(
        targetValue = if (copied) confirmedBg else Color.Transparent,
        animationSpec = tween(180),
        label = "copy_btn_bg"
    )
    val containerBorder by animateColorAsState(
        targetValue = if (copied) confirmedGreen.copy(alpha = 0.55f) else Color.Transparent,
        animationSpec = tween(180),
        label = "copy_btn_border"
    )
    val idleTint = bubbleInkColor?.copy(alpha = 0.36f)
        ?: if (isDarkTheme) Color.White.copy(alpha = 0.42f) else Color(0xFF4B5563).copy(alpha = 0.55f)

    val contentTint by animateColorAsState(
        targetValue = if (copied) confirmedGreen else idleTint,
        animationSpec = tween(160),
        label = "copy_btn_tint"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (copied) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 480f),
        label = "copy_btn_scale"
    )

    val labelVisible = (showLabel && copied) || alwaysShowLabel

    Row(
        modifier = modifier
            .height(19.dp)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clip(CircleShape)
            .background(containerBg)
            .border(if (copied) 0.6.dp else 0.dp, containerBorder, CircleShape)
            .animateContentSize(animationSpec = spring(dampingRatio = 0.78f, stiffness = 440f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (value.isBlank()) return@clickable
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("SMS", value))
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (sound) SoundEffectsManager.play(context, AmessagesSound.WHEEL_TICK)
                copyNonce++
                onCopied()
            }
            .padding(horizontal = if (labelVisible) 6.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        AnimatedContent(
            targetState = copied,
            transitionSpec = {
                (scaleIn(initialScale = 0.55f, animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f)) + fadeIn(tween(130))) togetherWith
                    (scaleOut(targetScale = 0.55f, animationSpec = tween(100)) + fadeOut(tween(100)))
            },
            label = "copy_btn_icon"
        ) { isDone ->
            Icon(
                imageVector = if (isDone) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = if (isDone) (if (isEnglish) "Copied" else "کپی شد") else (if (isEnglish) "Copy" else "کپی"),
                tint = contentTint,
                modifier = Modifier.size(10.5.dp)
            )
        }

        AnimatedVisibility(
            visible = labelVisible,
            enter = fadeIn(tween(140)) + expandHorizontally(animationSpec = spring(dampingRatio = 0.78f, stiffness = 440f), expandFrom = Alignment.Start),
            exit = fadeOut(tween(100)) + shrinkHorizontally(animationSpec = tween(140), shrinkTowards = Alignment.Start)
        ) {
            Text(
                text = if (copied) (if (isEnglish) "Copied" else "کپی شد") else (if (isEnglish) "Copy" else "کپی"),
                color = contentTint,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
