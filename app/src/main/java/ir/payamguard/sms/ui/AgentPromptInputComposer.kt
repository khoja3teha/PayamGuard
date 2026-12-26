package ir.payamguard.sms.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class AgentModelOption(
    val value: String,
    val labelFa: String,
    val labelEn: String,
    val descFa: String,
    val descEn: String,
    val icon: ImageVector
)

data class AgentQuickActionOption(
    val value: String,
    val labelFa: String,
    val labelEn: String,
    val descFa: String,
    val descEn: String,
    val icon: ImageVector,
    val contextTagFa: String? = null,
    val contextTagEn: String? = null,
    val contextPrefixPrompt: String? = null,
    val directPrompt: String? = null
)

data class AgentSlashCommand(
    val value: String,
    val labelFa: String,
    val labelEn: String,
    val descFa: String,
    val descEn: String,
    val icon: ImageVector,
    val resolvedPrompt: String
)

private enum class PromptPopoverMode {
    NONE,
    ACTIONS,
    MODELS,
    QUICK_PRESETS
}

private val DefaultAgentModels = listOf(
    AgentModelOption(
        value = "fast",
        labelFa = "سریع",
        labelEn = "Fast",
        descFa = "پاسخ فوری و سبک روی پیام‌های اخیر",
        descEn = "Instant snappy replies over recent messages",
        icon = Icons.Default.SmartToy
    ),
    AgentModelOption(
        value = "thinking",
        labelFa = "عمیق",
        labelEn = "Thinking",
        descFa = "تحلیل عمیق‌تر با اسکن گسترده‌تر آرشیو",
        descEn = "Deeper offline analysis with wider scan depth",
        icon = Icons.Default.Psychology
    )
)

private val DefaultAgentActions = listOf(
    AgentQuickActionOption(
        value = "ctx_bank",
        labelFa = "افزودن کانتکست بانکی",
        labelEn = "Add bank context",
        descFa = "متمرکز روی تراکنش‌ها، واریز و برداشت ۷ روز اخیر",
        descEn = "Scope your prompt to 7-day bank transactions",
        icon = Icons.Default.AccountBalance,
        contextTagFa = "کانتکست: بانکی",
        contextTagEn = "Context: Bank",
        contextPrefixPrompt = "گزارش بانکی "
    ),
    AgentQuickActionOption(
        value = "ctx_otp",
        labelFa = "افزودن کانتکست رمز پویا",
        labelEn = "Add OTP context",
        descFa = "جستجوی سریع کدهای تایید و ورود اخیر",
        descEn = "Scope your prompt to recent verification codes",
        icon = Icons.Default.Key,
        contextTagFa = "کانتکست: رمز پویا",
        contextTagEn = "Context: OTP",
        contextPrefixPrompt = "آخرین رمز پویا "
    ),
    AgentQuickActionOption(
        value = "act_clean",
        labelFa = "اسکن پاک‌سازی هوشمند",
        labelEn = "Smart Clean Scan",
        descFa = "بررسی رمزهای منقضی، تبلیغات و سطل زباله",
        descEn = "Check expired OTPs, ads & Trash right now",
        icon = Icons.Default.CleaningServices,
        directPrompt = "صندوقم چقدر شلوغه؟"
    ),
    AgentQuickActionOption(
        value = "act_presets",
        labelFa = "دستورات آماده دسته‌بندی‌شده",
        labelEn = "Browse quick presets",
        descFa = "نمایش تب‌های بانکی، امنیت، تنظیمات و پاک‌سازی",
        descEn = "Open categorized Bank, Security & Settings chips",
        icon = Icons.Default.Tune
    )
)

private val DefaultSlashCommands = listOf(
    AgentSlashCommand("bank", "گزارش بانکی", "Bank Summary", "محاسبه واریز، برداشت و خالص امروز", "Today's deposits, withdrawals & net flow", Icons.Default.AccountBalance, "امروز چقدر پول واریز و برداشت شده؟"),
    AgentSlashCommand("otp", "آخرین رمز پویا", "Find OTP", "استخراج فوری آخرین کدهای تایید", "Extract latest verification & bank OTP codes", Icons.Default.Key, "آخرین رمز پویا چی بود؟"),
    AgentSlashCommand("clean", "پاک‌سازی هوشمند", "Smart Clean", "اسکن رمزهای منقضی و تبلیغات اضافی", "Scan clutter, expired OTPs & spam ads", Icons.Default.CleaningServices, "صندوقم چقدر شلوغه؟"),
    AgentSlashCommand("security", "گزارش امنیتی", "Security Audit", "بررسی لینک‌های مشکوک و فیشینگ", "Audit suspicious links & unknown senders", Icons.Default.Shield, "گزارش امنیتی"),
    AgentSlashCommand("unread", "خلاصه خوانده‌نشده", "Unread Digest", "مرور هوشمند پیامک‌های خوانده‌نشده", "Summarize all unread incoming messages", Icons.Default.MarkEmailUnread, "خلاصه پیام‌های خوانده‌نشده"),
    AgentSlashCommand("mood", "تحلیل مود آواتار", "Avatar Mood", "تشخیص حال‌وهوای پیام‌های ۴۸ ساعت اخیر", "Analyze mood from last 48h SMS activity", Icons.Default.Mood, "حال آواتارم چطوره؟"),
    AgentSlashCommand("trash", "سطل زباله", "Trash Bin", "بررسی و بازگردانی پیام‌های حذف‌شده", "View or restore recently deleted SMS", Icons.Default.DeleteOutline, "سطل زباله چقدر پیام داره؟"),
    AgentSlashCommand("schedule", "پیام‌های زمان‌بندی", "Scheduled Queue", "لیست پیامک‌های در صف ارسال زمان‌بندی‌شده", "List pending scheduled SMS messages", Icons.Default.Schedule, "لیست پیام‌های زمان‌بندی‌شده")
)

@Composable
fun AgentPromptInputComposer(
    inputText: String,
    onInputChange: (String) -> Unit,
    selectedModel: String,
    onSelectModel: (String) -> Unit,
    isLoading: Boolean,
    isDark: Boolean,
    isEnglish: Boolean,
    tabLabels: List<String>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    chipsForTab: List<String>,
    onSubmit: (prompt: String, model: String) -> Unit,
    onStop: () -> Unit,
    onLaunchVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var popoverMode by remember { mutableStateOf(PromptPopoverMode.NONE) }
    var attachedContext by remember { mutableStateOf<AgentQuickActionOption?>(null) }
    var isFocused by remember { mutableStateOf(false) }

    val trimmedStart = inputText.trimStart()
    val isSlashActive = trimmedStart.startsWith("/")
    val slashQuery = if (isSlashActive) trimmedStart.removePrefix("/").trim().lowercase() else ""

    val filteredCommands = remember(slashQuery) {
        if (slashQuery.isEmpty()) DefaultSlashCommands
        else DefaultSlashCommands.filter { cmd ->
            cmd.value.contains(slashQuery, ignoreCase = true) ||
                cmd.labelFa.contains(slashQuery, ignoreCase = true) ||
                cmd.labelEn.contains(slashQuery, ignoreCase = true) ||
                cmd.descFa.contains(slashQuery, ignoreCase = true)
        }
    }

    val activeModelObj = remember(selectedModel) {
        DefaultAgentModels.firstOrNull { it.value == selectedModel } ?: DefaultAgentModels.first()
    }

    val accentBlue = LocalAppPaletteTokens.current.accent
    val onAccent = LocalAppPaletteTokens.current.onAccent
    val cardBg = if (isDark) Color(0xFF131419) else Color(0xFFF6F7FA)
    val popoverBg = if (isDark) Color(0xFF171920) else Color.White
    val pillBg = if (isDark) Color(0xFF1F222C) else Color(0xFFE9ECF2)
    val borderIdle = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.09f)
    val textPrimary = if (isDark) Color(0xFFF4F4F6) else Color(0xFF111827)
    val textSecondary = if (isDark) Color(0xFF9396A0) else Color(0xFF6B7280)

    val cardBorderCol by animateColorAsState(
        targetValue = if (isFocused || isSlashActive) accentBlue.copy(alpha = 0.55f) else borderIdle,
        animationSpec = tween(220),
        label = "prompt_border"
    )
    val plusRotation by animateFloatAsState(
        targetValue = if (popoverMode == PromptPopoverMode.ACTIONS) 45f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "plus_rot"
    )

    fun dispatchCurrentPrompt() {
        val cleanText = inputText.trim()
        val ctx = attachedContext
        if (cleanText.isEmpty() && ctx == null) return

        if (cleanText.startsWith("/")) {
            val match = filteredCommands.firstOrNull()
            if (match != null) {
                onSubmit(match.resolvedPrompt, selectedModel)
                onInputChange("")
                attachedContext = null
                popoverMode = PromptPopoverMode.NONE
                return
            }
        }

        val finalPrompt = buildString {
            if (ctx?.contextPrefixPrompt != null) append(ctx.contextPrefixPrompt)
            append(cleanText)
        }.trim()

        if (finalPrompt.isNotEmpty()) {
            onSubmit(finalPrompt, selectedModel)
            onInputChange("")
            attachedContext = null
            popoverMode = PromptPopoverMode.NONE
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .padding(top = 4.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(
            visible = isSlashActive,
            enter = fadeIn(tween(150)) + expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut(tween(120)) + shrinkVertically(shrinkTowards = Alignment.Bottom)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = popoverBg,
                border = BorderStroke(0.9.dp, borderIdle),
                shadowElevation = if (isDark) 14.dp else 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(if (isEnglish) "Commands" else "دستورات سریع (/)", color = textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (isEnglish) "Tap to run" else "لمس برای اجرا", color = accentBlue, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                    HorizontalDivider(color = borderIdle.copy(alpha = 0.6f))
                    if (filteredCommands.isEmpty()) {
                        Text(
                            text = if (isEnglish) "No matching command" else "دستوری با این عبارت پیدا نشد",
                            color = textSecondary,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 224.dp)) {
                            items(filteredCommands, key = { it.value }) { cmd ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                            onInputChange("")
                                            popoverMode = PromptPopoverMode.NONE
                                            onSubmit(cmd.resolvedPrompt, selectedModel)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(accentBlue.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(cmd.icon, null, tint = accentBlue, modifier = Modifier.size(18.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(if (isEnglish) cmd.labelEn else cmd.labelFa, color = textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            Text("/${cmd.value}", color = accentBlue, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                        }
                                        Text(if (isEnglish) cmd.descEn else cmd.descFa, color = textSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !isSlashActive && popoverMode == PromptPopoverMode.ACTIONS,
            enter = fadeIn(tween(150)) + expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut(tween(120)) + shrinkVertically(shrinkTowards = Alignment.Bottom)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = popoverBg,
                border = BorderStroke(0.9.dp, borderIdle),
                shadowElevation = if (isDark) 14.dp else 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    DefaultAgentActions.forEachIndexed { idx, action ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                    when {
                                        action.value == "act_presets" -> popoverMode = PromptPopoverMode.QUICK_PRESETS
                                        action.directPrompt != null -> {
                                            popoverMode = PromptPopoverMode.NONE
                                            onSubmit(action.directPrompt, selectedModel)
                                        }
                                        else -> {
                                            attachedContext = action
                                            popoverMode = PromptPopoverMode.NONE
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(pillBg), contentAlignment = Alignment.Center) {
                                Icon(action.icon, null, tint = textPrimary, modifier = Modifier.size(18.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(if (isEnglish) action.labelEn else action.labelFa, color = textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(if (isEnglish) action.descEn else action.descFa, color = textSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (idx < DefaultAgentActions.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), color = borderIdle.copy(alpha = 0.55f))
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !isSlashActive && popoverMode == PromptPopoverMode.MODELS,
            enter = fadeIn(tween(150)) + expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut(tween(120)) + shrinkVertically(shrinkTowards = Alignment.Bottom)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = popoverBg,
                border = BorderStroke(0.9.dp, borderIdle),
                shadowElevation = if (isDark) 14.dp else 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    DefaultAgentModels.forEachIndexed { idx, model ->
                        val isSel = model.value == selectedModel
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSel) accentBlue.copy(alpha = 0.10f) else Color.Transparent)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                    onSelectModel(model.value)
                                    popoverMode = PromptPopoverMode.NONE
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(if (isSel) accentBlue.copy(alpha = 0.18f) else pillBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(model.icon, null, tint = if (isSel) accentBlue else textPrimary, modifier = Modifier.size(18.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(if (isEnglish) model.labelEn else model.labelFa, color = textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                    if (!isEnglish) Text(model.labelEn, color = textSecondary, fontSize = 11.sp)
                                }
                                Text(if (isEnglish) model.descEn else model.descFa, color = textSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (isSel) Icon(Icons.Default.Check, null, tint = accentBlue, modifier = Modifier.size(18.dp))
                        }
                        if (idx < DefaultAgentModels.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), color = borderIdle.copy(alpha = 0.55f))
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !isSlashActive && popoverMode == PromptPopoverMode.QUICK_PRESETS,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
        ) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tabLabels.forEachIndexed { idx, label ->
                        val selected = idx == selectedTab
                        Surface(
                            onClick = { onSelectTab(idx) },
                            shape = CircleShape,
                            color = if (selected) accentBlue else cardBg,
                            border = if (!selected) BorderStroke(0.7.dp, borderIdle) else null
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) onAccent else textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(chipsForTab) { chip ->
                        Surface(
                            onClick = {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                popoverMode = PromptPopoverMode.NONE
                                onSubmit(chip, selectedModel)
                            },
                            shape = RoundedCornerShape(15.dp),
                            color = cardBg,
                            border = BorderStroke(0.7.dp, borderIdle)
                        ) {
                            Text(chip, fontSize = 12.5.sp, color = textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorderCol),
            shadowElevation = if (isDark) 8.dp else 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                attachedContext?.let { ctx ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentBlue.copy(alpha = 0.14f))
                            .border(0.7.dp, accentBlue.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(ctx.icon, null, tint = accentBlue, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (isEnglish) (ctx.contextTagEn ?: ctx.labelEn) else (ctx.contextTagFa ?: ctx.labelFa),
                            color = accentBlue,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = accentBlue,
                            modifier = Modifier.size(14.dp).clickable { attachedContext = null }
                        )
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = if (isEnglish) "Ask anything, or type / for commands..." else "پیام بنویس یا «/» برای دستورات بزن...",
                            fontSize = 15.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { next ->
                            onInputChange(next)
                            if (next.trimStart().startsWith("/")) popoverMode = PromptPopoverMode.NONE
                        },
                        maxLines = 5,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = textPrimary,
                            fontSize = 15.sp,
                            lineHeight = 22.sp
                        ),
                        cursorBrush = SolidColor(accentBlue),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (!isLoading) dispatchCurrentPrompt() }),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { isFocused = it.isFocused }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (popoverMode == PromptPopoverMode.ACTIONS) accentBlue.copy(alpha = 0.16f) else pillBg)
                            .border(0.7.dp, if (popoverMode == PromptPopoverMode.ACTIONS) accentBlue.copy(alpha = 0.45f) else borderIdle, CircleShape)
                            .clickable {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                popoverMode = if (popoverMode == PromptPopoverMode.ACTIONS) PromptPopoverMode.NONE else PromptPopoverMode.ACTIONS
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = if (isEnglish) "Actions" else "ابزارها",
                            tint = if (popoverMode == PromptPopoverMode.ACTIONS) accentBlue else textPrimary,
                            modifier = Modifier.size(18.dp).rotate(plusRotation)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(if (popoverMode == PromptPopoverMode.MODELS) accentBlue.copy(alpha = 0.16f) else pillBg)
                            .border(0.7.dp, if (popoverMode == PromptPopoverMode.MODELS) accentBlue.copy(alpha = 0.45f) else borderIdle, CircleShape)
                            .clickable {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                popoverMode = if (popoverMode == PromptPopoverMode.MODELS) PromptPopoverMode.NONE else PromptPopoverMode.MODELS
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(activeModelObj.icon, null, tint = if (selectedModel == "thinking") accentBlue else textPrimary, modifier = Modifier.size(15.dp))
                        Text(if (isEnglish) activeModelObj.labelEn else activeModelObj.labelFa, color = textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        Icon(Icons.Default.KeyboardArrowDown, null, tint = textSecondary, modifier = Modifier.size(15.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isSlashActive) accentBlue.copy(alpha = 0.16f) else pillBg)
                            .border(0.7.dp, if (isSlashActive) accentBlue.copy(alpha = 0.45f) else borderIdle, CircleShape)
                            .clickable {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                popoverMode = PromptPopoverMode.NONE
                                if (isSlashActive) onInputChange("") else onInputChange("/")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("/", color = if (isSlashActive) accentBlue else textPrimary, fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(Modifier.weight(1f))

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(pillBg)
                            .border(0.7.dp, borderIdle, CircleShape)
                            .clickable {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                onLaunchVoice()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.GraphicEq, if (isEnglish) "Voice" else "فرمان صوتی", tint = textPrimary, modifier = Modifier.size(17.dp))
                    }

                    val canSubmit = inputText.isNotBlank() || attachedContext != null
                    val actionBg = when {
                        isLoading -> Color(0xFFEF4444)
                        canSubmit -> accentBlue
                        else -> pillBg
                    }
                    val actionTint = when {
                        isLoading -> Color.White
                        canSubmit -> onAccent
                        else -> textSecondary.copy(alpha = 0.65f)
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(actionBg)
                            .clickable(enabled = isLoading || canSubmit) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isLoading) {
                                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                    onStop()
                                } else {
                                    dispatchCurrentPrompt()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading) {
                            Box(modifier = Modifier.size(11.dp).clip(RoundedCornerShape(3.dp)).background(Color.White))
                        } else {
                            Icon(Icons.Default.ArrowUpward, if (isEnglish) "Send" else "ارسال", tint = actionTint, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
