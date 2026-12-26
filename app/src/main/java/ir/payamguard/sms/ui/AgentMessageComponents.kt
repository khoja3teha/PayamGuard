package ir.payamguard.sms.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AgentMessageRole { USER, ASSISTANT }
enum class AgentMessageBubbleVariant { SOLID, SOFT }

fun formatAgentMessageTime(timestampMs: Long, isUser: Boolean, isEnglish: Boolean): String {
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 45L -> if (isUser) {
            if (isEnglish) "Now" else "الان"
        } else {
            if (isEnglish) "Just now" else "همین الان"
        }
        diffSec < 3600L -> {
            val mins = (diffSec / 60L).coerceAtLeast(1L)
            if (isEnglish) "${mins}m ago" else "$mins دقیقه پیش"
        }
        else -> SimpleDateFormat("HH:mm", Locale.US).format(Date(timestampMs))
    }
}

@Composable
fun AgentMessageRow(
    role: AgentMessageRole,
    avatarLabel: String,
    senderName: String,
    timeLabel: String,
    isDark: Boolean,
    animateIn: Boolean = true,
    modifier: Modifier = Modifier,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val alphaAnim = remember { Animatable(if (animateIn) 0f else 1f) }
    val offsetYAnim = remember { Animatable(if (animateIn) 14f else 0f) }

    LaunchedEffect(animateIn) {
        if (animateIn) {
            launch { alphaAnim.animateTo(1f, animationSpec = tween(durationMillis = 220)) }
            launch { offsetYAnim.animateTo(0f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)) }
        }
    }

    val isUser = role == AgentMessageRole.USER
    val textSecondary = if (isDark) Color(0xFF8E929E) else Color(0xFF6B7280)
    val senderColor = if (isDark) Color(0xFFD4D7E0) else Color(0xFF374151)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = alphaAnim.value
                translationY = offsetYAnim.value * density.density
            },
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            AgentMessageAvatar(label = avatarLabel, role = role, isDark = isDark)
            Spacer(Modifier.width(10.dp))
        }

        Column(
            modifier = Modifier.weight(1f, fill = false),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Text(senderName, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = senderColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("·", fontSize = 11.sp, color = textSecondary.copy(alpha = 0.7f))
                Text(timeLabel, fontSize = 11.sp, color = textSecondary, maxLines = 1)
            }

            content()

            if (footer != null) {
                Box(modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)) { footer() }
            }
        }

        if (isUser) {
            Spacer(Modifier.width(10.dp))
            AgentMessageAvatar(label = avatarLabel, role = role, isDark = isDark)
        }
    }
}

@Composable
fun AgentMessageAvatar(
    label: String,
    role: AgentMessageRole,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = LocalAppPaletteTokens.current.accent
    val accentSec = LocalAppPaletteTokens.current.accentSecondary
    val isAssistant = role == AgentMessageRole.ASSISTANT

    val bgBrush = if (isAssistant) {
        Brush.linearGradient(listOf(accent.copy(alpha = if (isDark) 0.24f else 0.16f), accentSec.copy(alpha = if (isDark) 0.18f else 0.12f)))
    } else {
        Brush.linearGradient(if (isDark) listOf(Color(0xFF232632), Color(0xFF1A1C24)) else listOf(Color(0xFFE9ECF2), Color(0xFFDCE1EA)))
    }
    val borderCol = if (isAssistant) accent.copy(alpha = if (isDark) 0.42f else 0.35f)
    else if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
    val inkCol = if (isAssistant) accent else if (isDark) Color(0xFFF3F4F6) else Color(0xFF1F2937)

    Box(
        modifier = modifier
            .padding(top = 2.dp)
            .size(32.dp)
            .clip(CircleShape)
            .background(bgBrush)
            .border(0.9.dp, borderCol, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(label.take(2).uppercase(), color = inkCol, fontSize = if (label.length >= 2) 11.sp else 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun AgentMessageBubble(
    variant: AgentMessageBubbleVariant,
    role: AgentMessageRole,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val tokens = LocalAppPaletteTokens.current
    val isUser = role == AgentMessageRole.USER

    val bubbleShape = if (isUser) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    } else {
        RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    }
    val bgCol = when (variant) {
        AgentMessageBubbleVariant.SOLID -> tokens.accent
        AgentMessageBubbleVariant.SOFT -> if (isDark) Color(0xFF161820) else Color(0xFFF3F5F9)
    }
    val border = when (variant) {
        AgentMessageBubbleVariant.SOLID -> BorderStroke(0.6.dp, Color.White.copy(alpha = 0.12f))
        AgentMessageBubbleVariant.SOFT -> BorderStroke(0.8.dp, if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f))
    }

    Surface(shape = bubbleShape, color = bgCol, border = border, modifier = modifier.widthIn(max = 296.dp)) {
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) { content() }
    }
}

@Composable
fun AgentUserDeliveredFooter(isEnglish: Boolean, isDark: Boolean) {
    val muted = if (isDark) Color(0xFF7D8290) else Color(0xFF6B7280)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(if (isEnglish) "Delivered" else "ارسال شد", fontSize = 10.5.sp, color = muted, fontWeight = FontWeight.Medium)
        Icon(Icons.Default.DoneAll, null, tint = LocalAppPaletteTokens.current.accent.copy(alpha = 0.85f), modifier = Modifier.size(13.dp))
    }
}
