package ir.payamguard.sms.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Abc
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Subject
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.data.FilterRuleEntity
import ir.payamguard.sms.data.LearnedTokenEntity
import ir.payamguard.sms.domain.SpamFilterEngine
import kotlin.math.roundToInt

/**
 * Smart Rules & Protection Center redesigned in the sleek Bento Habit-Tracker Dark aesthetic:
 * - Summary hero card with inline highlighted metrics
 * - 2-column Bento row: Shield Coverage % + colorful pill segments | Active Layers breakdown bars
 * - Grouped interactive Smart Shields list with colorful circular checkmarks
 * - Segmented Profile & Spam Action pills
 * - Live Rule Tester + Custom Rules Builder & list
 */
@Composable
fun SmartRulesCenterScreen(
    settings: AppSettings,
    rules: List<FilterRuleEntity>,
    learnedTokens: List<LearnedTokenEntity>,
    strings: AppStrings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onAddRule: (String, String, String) -> Unit,
    onDeleteRule: (FilterRuleEntity) -> Unit,
    onClearLearned: () -> Unit
) {
    val isEn = settings.language == "en"
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val pageBg = if (isDark) Color(0xFF0A0A0C) else Color(0xFFF3F4F6)
    val cardBg = if (isDark) Color(0xFF161619) else Color.White
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
    val innerTrack = if (isDark) Color(0xFF26262B) else Color(0xFFE5E7EB)
    val textPrimary = if (isDark) Color(0xFFF4F4F5) else Color(0xFF111827)
    val textMuted = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)

    var selectedType by remember { mutableStateOf("BLOCK_KEYWORD") }
    var selectedRuleAction by remember { mutableStateOf(settings.defaultSpamAction) }
    var patternText by remember { mutableStateOf("") }

    var testSender by remember { mutableStateOf("9830001234") }
    var testBody by remember { mutableStateOf("") }
    var showTester by remember { mutableStateOf(false) }

    val testDecision = remember(testSender, testBody, rules, settings, learnedTokens) {
        if (testBody.isBlank()) null
        else SpamFilterEngine.evaluate(
            address = testSender.ifBlank { "983000" },
            body = testBody,
            isContact = false,
            rules = rules,
            settings = settings,
            learnedTokens = learnedTokens
        )
    }

    // Compute live protection score (5 layers: Profile strength + 3 smart shields + custom rules)
    val profileScore = when (settings.filterProfile) {
        "FORTRESS" -> 1f
        "BALANCED" -> 0.8f
        else -> 0.55f
    }
    val activeShieldsCount = listOf(
        settings.ruleBlockUnknownLinks,
        settings.ruleBlockAlphaSenders,
        settings.selfLearningEnabled
    ).count { it }
    val customRulesScore = if (rules.isNotEmpty()) 1f else 0.35f
    val rawCoverage = ((profileScore * 0.35f) + (activeShieldsCount / 3f * 0.45f) + (customRulesScore * 0.20f))
        .coerceIn(0.15f, 1f)
    val animCoverage by animateFloatAsState(
        targetValue = rawCoverage,
        animationSpec = tween(420),
        label = "rules_coverage"
    )
    val coveragePct = (animCoverage * 100f).roundToInt()

    val profileTitle = when (settings.filterProfile) {
        "GENTLE" -> if (isEn) "Gentle" else "ملایم"
        "FORTRESS" -> if (isEn) "Fortress" else "دژ مستحکم"
        else -> if (isEn) "Balanced" else "متعادل"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ── 1. TOP SUMMARY HERO CARD (matching habit-tracker-dark) ────────────
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cardBg,
            border = BorderStroke(0.75.dp, cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Subject,
                        contentDescription = null,
                        tint = textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isEn) "Summary" else "خلاصه وضعیت",
                        color = textMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                val summaryAnnotated = buildAnnotatedString {
                    if (isEn) {
                        append("Your offline shield is on ")
                        withStyle(SpanStyle(color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)) {
                            append(profileTitle)
                        }
                        append(" mode with ")
                        withStyle(SpanStyle(color = Color(0xFF34D399), fontWeight = FontWeight.Bold)) {
                            append("$activeShieldsCount of 3")
                        }
                        append(" smart shields active, ")
                        withStyle(SpanStyle(color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold)) {
                            append("${rules.size} custom rules")
                        }
                        append(" & ")
                        withStyle(SpanStyle(color = Color(0xFFFB7185), fontWeight = FontWeight.Bold)) {
                            append("${learnedTokens.size} learned words")
                        }
                        append(".")
                    } else {
                        append("سپر آفلاین روی حالت ")
                        withStyle(SpanStyle(color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)) {
                            append(profileTitle)
                        }
                        append(" فعال است؛ ")
                        withStyle(SpanStyle(color = Color(0xFF34D399), fontWeight = FontWeight.Bold)) {
                            append("$activeShieldsCount از ۳")
                        }
                        append(" سپر هوشمند، ")
                        withStyle(SpanStyle(color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold)) {
                            append("${rules.size} قانون سفارشی")
                        }
                        append(" و ")
                        withStyle(SpanStyle(color = Color(0xFFFB7185), fontWeight = FontWeight.Bold)) {
                            append("${learnedTokens.size} کلمه یادگرفته‌شده")
                        }
                        append(".")
                    }
                }
                Text(
                    text = summaryAnnotated,
                    color = textPrimary,
                    fontSize = 15.5.sp,
                    lineHeight = 23.sp
                )
            }
        }

        // ── 2. TWO-COLUMN BENTO STATS ROW (Done % + This Week Breakdown) ──────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left Bento Card: Shield Coverage % + 5 colored pill indicators
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardBg,
                border = BorderStroke(0.75.dp, cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(148.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isEn) "Protection" else "پوشش سپر",
                            color = textMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "$coveragePct",
                            color = textPrimary,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 36.sp
                        )
                        Text(
                            text = "%",
                            color = textMuted,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }

                    // 5 colorful horizontal pill segments matching video
                    val pillActiveStates = listOf(
                        true to Color(0xFF38BDF8),
                        settings.ruleBlockUnknownLinks to Color(0xFFF59E0B),
                        settings.ruleBlockAlphaSenders to Color(0xFF34D399),
                        settings.selfLearningEnabled to Color(0xFFA855F7),
                        (rules.isNotEmpty()) to Color(0xFFFB7185)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        pillActiveStates.forEach { (isOn, col) ->
                            val pillColor by animateColorAsState(
                                targetValue = if (isOn) col else innerTrack,
                                label = "pill_seg"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(pillColor)
                            )
                        }
                    }
                }
            }

            // Right Bento Card: Active Layers mini progress bars
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardBg,
                border = BorderStroke(0.75.dp, cardBorder),
                modifier = Modifier
                    .weight(1.15f)
                    .height(148.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isEn) "Layers" else "لایه‌های فعال",
                            color = textMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    BentoLayerBarRow(
                        icon = Icons.Default.Shield,
                        tint = Color(0xFF38BDF8),
                        progress = profileScore,
                        label = "${(profileScore * 100).roundToInt()}%",
                        trackColor = innerTrack,
                        textMuted = textMuted
                    )
                    BentoLayerBarRow(
                        icon = Icons.Default.LinkOff,
                        tint = Color(0xFFF59E0B),
                        progress = if (settings.ruleBlockUnknownLinks) 1f else 0.12f,
                        label = if (settings.ruleBlockUnknownLinks) "100%" else "0%",
                        trackColor = innerTrack,
                        textMuted = textMuted
                    )
                    BentoLayerBarRow(
                        icon = Icons.Default.Psychology,
                        tint = Color(0xFF34D399),
                        progress = if (settings.selfLearningEnabled) 1f else 0.12f,
                        label = if (settings.selfLearningEnabled) "100%" else "0%",
                        trackColor = innerTrack,
                        textMuted = textMuted
                    )
                    BentoLayerBarRow(
                        icon = Icons.Default.Rule,
                        tint = Color(0xFFFB7185),
                        progress = (rules.size / 10f).coerceIn(0.12f, 1f),
                        label = "${rules.size}",
                        trackColor = innerTrack,
                        textMuted = textMuted
                    )
                }
            }
        }

        // ── 3. INTERACTIVE SMART SHIELDS LIST CARD (with circular checkmarks) ─
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cardBg,
            border = BorderStroke(0.75.dp, cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isEn) "Smart Shields · $activeShieldsCount/3" else "سپرهای هوشمند · $activeShieldsCount از ۳",
                            color = textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (learnedTokens.isNotEmpty()) {
                        Text(
                            text = if (isEn) "Reset AI" else "ریست حافظه",
                            color = Color(0xFFFB7185),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onClearLearned() }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                HorizontalDivider(thickness = 0.6.dp, color = dividerColor)

                HabitStyleShieldRow(
                    icon = Icons.Default.LinkOff,
                    tint = Color(0xFFF59E0B),
                    title = if (isEn) "Unknown + Shortened Link" else "ناشناس + لینک کوتاه‌شده",
                    subtitle = if (isEn) "Block unknown SMS with bit.ly, yun.ir, etc." else "مسدودسازی لینک‌های کوتاه از شماره‌های ناشناس",
                    checked = settings.ruleBlockUnknownLinks,
                    textPrimary = textPrimary,
                    textMuted = textMuted,
                    trackBorder = innerTrack,
                    onToggle = { onUpdateSettings { it.copy(ruleBlockUnknownLinks = !it.ruleBlockUnknownLinks) } }
                )

                HorizontalDivider(thickness = 0.6.dp, color = dividerColor, modifier = Modifier.padding(start = 56.dp))

                HabitStyleShieldRow(
                    icon = Icons.Default.Abc,
                    tint = Color(0xFF38BDF8),
                    title = if (isEn) "Block Brand/Text Senders" else "مسدودسازی فرستنده‌های متنی/انگلیسی",
                    subtitle = if (isEn) "Block non-numeric IDs unless whitelisted" else "مسدودسازی سرشماره‌های متنی مگر لیست سفید",
                    checked = settings.ruleBlockAlphaSenders,
                    textPrimary = textPrimary,
                    textMuted = textMuted,
                    trackBorder = innerTrack,
                    onToggle = { onUpdateSettings { it.copy(ruleBlockAlphaSenders = !it.ruleBlockAlphaSenders) } }
                )

                HorizontalDivider(thickness = 0.6.dp, color = dividerColor, modifier = Modifier.padding(start = 56.dp))

                HabitStyleShieldRow(
                    icon = Icons.Default.Psychology,
                    tint = Color(0xFF34D399),
                    title = if (isEn) "Offline Self-Learning" else "یادگیری هوشمند آفلاین",
                    subtitle = if (isEn) "${learnedTokens.size} words learned on-device"
                    else "${learnedTokens.size} کلمه در حافظه آفلاین یاد گرفته شده",
                    checked = settings.selfLearningEnabled,
                    textPrimary = textPrimary,
                    textMuted = textMuted,
                    trackBorder = innerTrack,
                    onToggle = { onUpdateSettings { it.copy(selfLearningEnabled = !it.selfLearningEnabled) } }
                )
            }
        }

        // ── 4. PROTECTION PROFILE & DEFAULT SPAM ACTION CARD ──────────────────
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cardBg,
            border = BorderStroke(0.75.dp, cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isEn) "Protection Profile" else "سطح سخت‌گیری سپر آفلاین",
                    color = textMuted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                BentoSegmentedPills(
                    options = listOf(
                        Triple("GENTLE", if (isEn) "Gentle" else "ملایم", Color(0xFF34D399)),
                        Triple("BALANCED", if (isEn) "Balanced" else "متعادل", Color(0xFF38BDF8)),
                        Triple("FORTRESS", if (isEn) "Fortress" else "دژ مستحکم", Color(0xFFFB7185))
                    ),
                    selected = settings.filterProfile,
                    trackBg = innerTrack,
                    textPrimary = textPrimary,
                    textMuted = textMuted,
                    onSelect = { prof -> onUpdateSettings { it.copy(filterProfile = prof) } }
                )

                HorizontalDivider(thickness = 0.6.dp, color = dividerColor)

                Text(
                    text = if (isEn) "Automatic Spam Action" else "اقدام خودکار برای اسپم",
                    color = textMuted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                BentoSegmentedPills(
                    options = listOf(
                        Triple("QUARANTINE", if (isEn) "Quarantine" else "قرنطینه", Color(0xFFA855F7)),
                        Triple("ARCHIVE", if (isEn) "Archive" else "آرشیو", Color(0xFF38BDF8)),
                        Triple("DELETE", if (isEn) "Delete" else "حذف فوری", Color(0xFFEF4444))
                    ),
                    selected = settings.defaultSpamAction,
                    trackBg = innerTrack,
                    textPrimary = textPrimary,
                    textMuted = textMuted,
                    onSelect = { act -> onUpdateSettings { it.copy(defaultSpamAction = act) } }
                )
            }
        }

        // ── 5. CUSTOM RULES BUILDER & LIST CARD ───────────────────────────────
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cardBg,
            border = BorderStroke(0.75.dp, cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEn) "Custom Rules · ${rules.size}" else "قوانین سفارشی · ${rules.size}",
                        color = textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = { showTester = !showTester },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (showTester) {
                                if (isEn) "Hide Tester" else "بستن تست"
                            } else {
                                if (isEn) "Test Rule" else "تست زنده"
                            },
                            color = Color(0xFF38BDF8),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                BentoSegmentedPills(
                    options = listOf(
                        Triple("BLOCK_KEYWORD", strings.blockKeyword, Color(0xFFF59E0B)),
                        Triple("BLOCK_SENDER", strings.blockSender, Color(0xFFFB7185)),
                        Triple("ALLOW_SENDER", strings.allowSender, Color(0xFF34D399))
                    ),
                    selected = selectedType,
                    trackBg = innerTrack,
                    textPrimary = textPrimary,
                    textMuted = textMuted,
                    onSelect = { selectedType = it }
                )

                if (selectedType != "ALLOW_SENDER") {
                    BentoSegmentedPills(
                        options = listOf(
                            Triple("QUARANTINE", if (isEn) "Quarantine" else "قرنطینه", Color(0xFFA855F7)),
                            Triple("ARCHIVE", if (isEn) "Archive" else "آرشیو", Color(0xFF38BDF8)),
                            Triple("DELETE", if (isEn) "Delete" else "حذف", Color(0xFFEF4444))
                        ),
                        selected = selectedRuleAction,
                        trackBg = innerTrack,
                        textPrimary = textPrimary,
                        textMuted = textMuted,
                        onSelect = { selectedRuleAction = it }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(innerTrack)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        if (patternText.isEmpty()) {
                            Text(
                                text = when (selectedType) {
                                    "BLOCK_KEYWORD" -> strings.ruleKeywordHint
                                    "BLOCK_SENDER" -> strings.ruleSenderHint
                                    else -> strings.ruleAllowHint
                                },
                                color = textMuted,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = patternText,
                            onValueChange = { patternText = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = textPrimary,
                                fontSize = 14.sp
                            ),
                            cursorBrush = SolidColor(Color(0xFF38BDF8)),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Button(
                        onClick = {
                            if (patternText.isNotBlank()) {
                                onAddRule(selectedType, patternText, selectedRuleAction)
                                patternText = ""
                            }
                        },
                        enabled = patternText.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0A84FF),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.add, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Expandable Live Rule Tester inside the same clean bento card
                AnimatedVisibility(visible = showTester) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(thickness = 0.6.dp, color = dividerColor)
                        Text(
                            text = if (isEn) "Live Rule Tester" else "تست‌کننده زنده قوانین",
                            color = textMuted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        BentoInputRow(
                            value = testSender,
                            onValueChange = { testSender = it },
                            placeholder = if (isEn) "Test sender (e.g. 983000)" else "فرستنده تست (مثلاً 983000)",
                            icon = Icons.Default.Phone,
                            bg = innerTrack,
                            textPrimary = textPrimary,
                            textMuted = textMuted
                        )
                        BentoInputRow(
                            value = testBody,
                            onValueChange = { testBody = it },
                            placeholder = if (isEn) "Paste sample SMS text..." else "متن پیامک را برای تست وارد کنید...",
                            icon = Icons.Default.Sms,
                            bg = innerTrack,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            singleLine = false
                        )
                        if (testDecision != null) {
                            val scoreFrac by animateFloatAsState(
                                targetValue = (testDecision.score / 100f).coerceIn(0f, 1f),
                                animationSpec = tween(380),
                                label = "test_score"
                            )
                            val verdictColor = if (testDecision.isSpam) Color(0xFFFB7185) else Color(0xFF34D399)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = verdictColor.copy(alpha = 0.12f),
                                border = BorderStroke(0.8.dp, verdictColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (testDecision.isSpam) {
                                                if (isEn) "SPAM → ${testDecision.action}" else "اسپم ← ${testDecision.action}"
                                            } else {
                                                if (isEn) "SAFE → Inbox" else "امن ← صندوق اصلی"
                                            },
                                            color = verdictColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp
                                        )
                                        Text(
                                            text = "${testDecision.score}%",
                                            color = verdictColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { scoreFrac },
                                        color = verdictColor,
                                        trackColor = verdictColor.copy(alpha = 0.2f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape)
                                    )
                                    Text(
                                        text = testDecision.reason,
                                        color = textPrimary.copy(alpha = 0.85f),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Existing custom rules list
                if (rules.isNotEmpty()) {
                    HorizontalDivider(thickness = 0.6.dp, color = dividerColor)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        rules.forEachIndexed { idx, rule ->
                            val (typeLabel, tint, icon) = when (rule.type) {
                                "BLOCK_KEYWORD" -> Triple(strings.blockKeyword, Color(0xFFF59E0B), Icons.Default.TextFields)
                                "BLOCK_SENDER" -> Triple(strings.blockSender, Color(0xFFFB7185), Icons.Default.Block)
                                else -> Triple(strings.allowSender, Color(0xFF34D399), Icons.Default.VerifiedUser)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(tint.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = rule.pattern,
                                        color = textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val actionSuffix = if (rule.type != "ALLOW_SENDER") " • ${rule.action}" else ""
                                    Text(
                                        text = "$typeLabel$actionSuffix",
                                        color = textMuted,
                                        fontSize = 12.sp
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteRule(rule) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = strings.delete,
                                        tint = Color(0xFFFB7185),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            if (idx < rules.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = dividerColor,
                                    modifier = Modifier.padding(start = 46.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BentoLayerBarRow(
    icon: ImageVector,
    tint: Color,
    progress: Float,
    label: String,
    trackColor: Color,
    textMuted: Color
) {
    val animProg by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(420),
        label = "bento_bar"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(13.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(CircleShape)
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animProg)
                    .clip(CircleShape)
                    .background(tint)
            )
        }
        Text(
            text = label,
            color = textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun HabitStyleShieldRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    textPrimary: Color,
    textMuted: Color,
    trackBorder: Color,
    onToggle: () -> Unit
) {
    val circleBg by animateColorAsState(
        targetValue = if (checked) tint else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "shield_circle_bg"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = textMuted,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(circleBg)
                .border(
                    width = if (checked) 0.dp else 1.5.dp,
                    color = if (checked) Color.Transparent else trackBorder,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color(0xFF0A0A0C),
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun BentoSegmentedPills(
    options: List<Triple<String, String, Color>>,
    selected: String,
    trackBg: Color,
    textPrimary: Color,
    textMuted: Color,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(trackBg)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { (value, label, accent) ->
            val isSel = selected == value
            val bgColor by animateColorAsState(
                targetValue = if (isSel) accent.copy(alpha = 0.20f) else Color.Transparent,
                label = "seg_bg_$value"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(bgColor)
                    .border(
                        width = if (isSel) 1.dp else 0.dp,
                        color = if (isSel) accent.copy(alpha = 0.55f) else Color.Transparent,
                        shape = RoundedCornerShape(11.dp)
                    )
                    .clickable { onSelect(value) }
                    .padding(vertical = 9.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (isSel) accent else textMuted,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BentoInputRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    bg: Color,
    textPrimary: Color,
    textMuted: Color,
    singleLine: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, tint = textMuted, modifier = Modifier.size(17.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = textMuted,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = if (singleLine) 1 else 3,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = textPrimary,
                    fontSize = 13.5.sp
                ),
                cursorBrush = SolidColor(Color(0xFF38BDF8)),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
