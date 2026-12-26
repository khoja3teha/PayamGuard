package ir.payamguard.sms.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class LiquidFabMenuItem(
    val id: String,
    val label: String,
    val subtitle: String = "",
    val icon: ImageVector,
    val tint: Color? = null,
    val badge: String? = null,
    val onSelect: () -> Unit
)

@Composable
fun LiquidActionMenuOverlay(
    items: List<LiquidFabMenuItem>,
    modifier: Modifier = Modifier,
    triggerModifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val tokens = LocalAppPaletteTokens.current

    var expanded by remember { mutableStateOf(false) }

    BackHandler(enabled = expanded) { expanded = false }

    val openProgress = remember { Animatable(0f) }
    LaunchedEffect(expanded) {
        openProgress.animateTo(
            targetValue = if (expanded) 1f else 0f,
            animationSpec = if (expanded) {
                spring(dampingRatio = 0.68f, stiffness = 340f)
            } else {
                spring(dampingRatio = 0.84f, stiffness = 460f)
            }
        )
    }

    val p = openProgress.value.coerceIn(0f, 1.15f)
    val clampedP = p.coerceIn(0f, 1f)

    val plusRotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 380f),
        label = "liquid_menu_rot"
    )

    val triggerBgTop by animateColorAsState(
        targetValue = when {
            expanded -> if (isDark) Color(0xFF232630) else Color(0xFF1A1D24)
            tokens.isCustomPalette -> tokens.accent
            isDark -> Color(0xFF262A35)
            else -> Color(0xFF181A20)
        },
        animationSpec = tween(240),
        label = "liquid_trigger_top"
    )
    val triggerBgBot by animateColorAsState(
        targetValue = when {
            expanded -> if (isDark) Color(0xFF14161D) else Color(0xFF0E1015)
            tokens.isCustomPalette -> tokens.accentSecondary
            isDark -> Color(0xFF151820)
            else -> Color(0xFF0B0C10)
        },
        animationSpec = tween(240),
        label = "liquid_trigger_bot"
    )
    val triggerIconTint by animateColorAsState(
        targetValue = when {
            expanded -> Color.White
            tokens.isCustomPalette -> tokens.onAccent
            else -> Color.White
        },
        animationSpec = tween(220),
        label = "liquid_trigger_tint"
    )

    val menuBgTop = if (isDark) Color(0xFA171B24) else Color(0xFAFFFFFF)
    val menuBgBot = if (isDark) Color(0xFA10131A) else Color(0xFAF2F5FA)
    val menuBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.09f)
    val bridgeColor = if (isDark) Color(0xFA12161E) else Color(0xFAF5F7FB)
    val primaryInk = if (isDark) Color(0xFFF4F5F8) else Color(0xFF111827)
    val secondaryInk = if (isDark) Color(0xFF94A3B8) else Color(0xFF6B7280)

    Box(modifier = modifier.fillMaxSize()) {
        if (clampedP > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (if (isDark) 0.42f else 0.22f) * clampedP))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                        expanded = false
                    }
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 104.dp),
            horizontalAlignment = Alignment.Start
        ) {
            if (clampedP > 0.02f) {
                val panelShape = RoundedCornerShape(24.dp)
                Column(
                    modifier = Modifier
                        .width(236.dp)
                        .graphicsLayer {
                            val s = (0.72f + 0.28f * p).coerceIn(0.68f, 1.04f)
                            scaleX = s
                            scaleY = s
                            alpha = clampedP
                            translationY = (1f - clampedP) * 28.dp.toPx()
                            transformOrigin = TransformOrigin(0.18f, 1f)
                        }
                        .shadow(
                            elevation = (if (isDark) 20.dp else 14.dp) * clampedP,
                            shape = panelShape,
                            ambientColor = Color.Black.copy(alpha = 0.48f),
                            spotColor = Color.Black.copy(alpha = 0.58f)
                        )
                        .clip(panelShape)
                        .background(Brush.verticalGradient(listOf(menuBgTop, menuBgBot)))
                        .border(1.dp, menuBorder, panelShape)
                        .padding(vertical = 6.dp)
                ) {
                    items.forEachIndexed { idx, action ->
                        val reverseIdx = (items.lastIndex - idx).coerceAtLeast(0)
                        val rowStart = (reverseIdx * 0.11f).coerceAtMost(0.40f)
                        val rowP = ((clampedP - rowStart) / (1f - rowStart)).coerceIn(0f, 1f)
                        val rowAccent = action.tint ?: tokens.accent

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    alpha = rowP
                                    translationY = (1f - rowP) * 14.dp.toPx()
                                }
                                .clickable(enabled = expanded) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                    expanded = false
                                    action.onSelect()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(rowAccent.copy(alpha = if (isDark) 0.18f else 0.12f))
                                    .border(0.7.dp, rowAccent.copy(alpha = 0.30f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(action.icon, action.label, tint = rowAccent, modifier = Modifier.size(19.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(action.label, color = primaryInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (action.subtitle.isNotBlank()) {
                                    Text(action.subtitle, color = secondaryInk, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (!action.badge.isNullOrBlank()) {
                                Box(modifier = Modifier.clip(CircleShape).background(rowAccent.copy(alpha = 0.18f)).padding(horizontal = 7.dp, vertical = 2.dp)) {
                                    Text(action.badge, color = rowAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (idx < items.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), thickness = 0.5.dp, color = menuBorder.copy(alpha = 0.55f))
                        }
                    }
                }

                val neckHeight = (12.dp * clampedP)
                Canvas(modifier = Modifier.padding(start = 10.dp).width(36.dp).height(neckHeight)) {
                    val w = size.width
                    val h = size.height
                    if (h <= 0.5f) return@Canvas
                    val pinch = w * (0.28f + 0.10f * (1f - clampedP))
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(w, 0f)
                        cubicTo(w - pinch, h * 0.35f, w - pinch, h * 0.65f, w * 0.92f, h)
                        lineTo(w * 0.08f, h)
                        cubicTo(pinch, h * 0.65f, pinch, h * 0.35f, 0f, 0f)
                        close()
                    }
                    drawPath(path = path, color = bridgeColor.copy(alpha = clampedP * 0.92f))
                }
            }

            Box(
                modifier = triggerModifier
                    .size(56.dp)
                    .graphicsLayer {
                        val pressScale = 1f + 0.05f * (p - clampedP).coerceAtLeast(0f)
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .shadow(
                        elevation = if (expanded) 16.dp else 12.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.45f),
                        spotColor = Color.Black.copy(alpha = 0.55f)
                    )
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(triggerBgTop, triggerBgBot)))
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = if (isDark) 0.28f else 0.36f), Color.White.copy(alpha = 0.06f))
                        ),
                        shape = CircleShape
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                        expanded = !expanded
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, null, tint = triggerIconTint, modifier = Modifier.size(26.dp).rotate(plusRotation))
            }
        }
    }
}
