package ir.payamguard.sms.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.payamguard.sms.data.AppSettings
import ir.payamguard.sms.data.FilterRuleEntity
import ir.payamguard.sms.data.LearnedTokenEntity
import ir.payamguard.sms.domain.SpamFilterEngine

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
    var selectedType by remember { mutableStateOf("BLOCK_KEYWORD") }
    var selectedRuleAction by remember { mutableStateOf(settings.defaultSpamAction) }
    var patternText by remember { mutableStateOf("") }

    // Live Rule Tester states
    var testSender by remember { mutableStateOf("9830001234") }
    var testBody by remember { mutableStateOf("") }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Strictness Profiles (3 Cards: Gentle / Balanced / Fortress)
        FigmaSettingsSectionTitle(if (isEn) "Protection Profile" else "پروفایل سطح محافظت")
        FeatureCardGridSelector(
            title = if (isEn) "Choose how strict the offline shield is" else "انتخاب سطح سخت‌گیری سپر آفلاین",
            options = listOf(
                FeatureGridOption(
                    value = "GENTLE",
                    title = if (isEn) "Gentle" else "ملایم",
                    subtitle = if (isEn) "Only clear ads & blacklist" else "فقط تبلیغات واضح و لیست سیاه",
                    icon = Icons.Default.Eco,
                    tint = Color(0xFF34D399)
                ),
                FeatureGridOption(
                    value = "BALANCED",
                    title = if (isEn) "Balanced" else "متعادل (پیشنهادی)",
                    subtitle = if (isEn) "Ad prefixes, links & AI tokens" else "سرشماره‌ها، لینک مشکوک و کلمات",
                    icon = Icons.Default.Shield,
                    tint = Color(0xFF38BDF8)
                ),
                FeatureGridOption(
                    value = "FORTRESS",
                    title = if (isEn) "Fortress" else "دژ مستحکم",
                    subtitle = if (isEn) "Only contacts, banks & OTP" else "فقط مخاطبین، بانک‌ها و رمز پویا",
                    icon = Icons.Default.Security,
                    tint = Color(0xFFFB7185)
                )
            ),
            selected = settings.filterProfile,
            onSelect = { prof -> onUpdateSettings { it.copy(filterProfile = prof) } }
        )

        // 2. Default Spam Action (Quarantine / Auto-Archive / Silent Delete)
        FigmaSettingsSectionTitle(if (isEn) "Automatic Spam Action" else "اقدام خودکار برای پیامک‌های تبلیغاتی")
        FeatureCardGridSelector(
            title = if (isEn) "What happens when spam is detected?" else "با پیامک اسپم چه کار شود؟",
            options = listOf(
                FeatureGridOption(
                    value = "QUARANTINE",
                    title = if (isEn) "Silent Quarantine" else "قرنطینه بی‌صدا",
                    subtitle = if (isEn) "Move to Spam folder" else "انتقال به پوشه قرنطینه بدون اعلان",
                    icon = Icons.Default.VerifiedUser,
                    tint = Color(0xFFA855F7)
                ),
                FeatureGridOption(
                    value = "ARCHIVE",
                    title = if (isEn) "Auto-Archive" else "آرشیو خودکار",
                    subtitle = if (isEn) "Keep silently in Archive" else "نگهداری بی‌صدا در پوشه آرشیو",
                    icon = Icons.Default.Archive,
                    tint = Color(0xFF38BDF8)
                ),
                FeatureGridOption(
                    value = "DELETE",
                    title = if (isEn) "Instant Drop" else "حذف فوری",
                    subtitle = if (isEn) "Block & discard immediately" else "مسدودسازی و حذف آنی پیامک",
                    icon = Icons.Default.DeleteForever,
                    tint = Color(0xFFEF4444)
                )
            ),
            selected = settings.defaultSpamAction,
            onSelect = { act -> onUpdateSettings { it.copy(defaultSpamAction = act) } }
        )

        // 3. Conditional Smart Shields & Offline Self-Learning
        FigmaSettingsSectionTitle(if (isEn) "Smart Conditional Shields" else "سپرهای شرطی و یادگیری آفلاین")
        FigmaToggleCardRow(
            icon = Icons.Default.LinkOff,
            iconTint = Color(0xFFF59E0B),
            title = if (isEn) "Unknown + Shortened Link" else "ناشناس + لینک کوتاه‌شده",
            subtitle = if (isEn) "Block unknown SMS with bit.ly, yun.ir, etc." else "مسدودسازی لینک‌های کوتاه از شماره‌های ناشناس",
            checked = settings.ruleBlockUnknownLinks,
            onCheckedChange = { v -> onUpdateSettings { it.copy(ruleBlockUnknownLinks = v) } }
        )
        FigmaToggleCardRow(
            icon = Icons.Default.Abc,
            iconTint = Color(0xFFC084FC),
            title = if (isEn) "Block Brand/Text Senders" else "مسدودسازی فرستنده‌های متنی/انگلیسی",
            subtitle = if (isEn) "Block non-numeric IDs unless whitelisted" else "مسدودسازی سرشماره‌های متنی مگر لیست سفید",
            checked = settings.ruleBlockAlphaSenders,
            onCheckedChange = { v -> onUpdateSettings { it.copy(ruleBlockAlphaSenders = v) } }
        )
        FigmaToggleCardRow(
            icon = Icons.Default.Psychology,
            iconTint = Color(0xFF34D399),
            title = if (isEn) "Offline Self-Learning" else "یادگیری هوشمند آفلاین",
            subtitle = if (isEn) "Learns from your blocks & restores (${learnedTokens.size} words)"
            else "یادگیری خودکار از مسدودی‌ها (${learnedTokens.size} کلمه یادگرفته‌شده)",
            checked = settings.selfLearningEnabled,
            onCheckedChange = { v -> onUpdateSettings { it.copy(selfLearningEnabled = v) } }
        )
        if (learnedTokens.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onClearLearned) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (isEn) "Reset Learned Memory" else "پاک کردن حافظه یادگیری",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // 4. Live Rule Tester (with BorderBeam)
        FigmaSettingsSectionTitle(if (isEn) "Live Rule Tester" else "تست‌کننده زنده قوانین")
        BorderBeamBox(
            cornerRadius = 20.dp,
            colorVariant = settings.borderBeamVariant,
            borderStyle = settings.borderBeamStyle,
            innerGlowEnabled = settings.innerGlowEnabled,
            innerGlowStyle = settings.innerGlowStyle,
            active = settings.borderBeamEnabled
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = testSender,
                        onValueChange = { testSender = it },
                        label = { Text(if (isEn) "Test Sender (e.g. 983000)" else "شماره فرستنده تست (مثلاً 983000)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = testBody,
                        onValueChange = { testBody = it },
                        label = { Text(if (isEn) "Paste sample SMS text..." else "متن پیامک تبلیغاتی را اینجا تست کن...") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (testDecision != null) {
                        val scoreFrac by animateFloatAsState(
                            targetValue = (testDecision.score / 100f).coerceIn(0f, 1f),
                            animationSpec = tween(450),
                            label = "test_score"
                        )
                        val verdictColor by animateColorAsState(
                            targetValue = if (testDecision.isSpam) MaterialTheme.colorScheme.error else Color(0xFF34D399),
                            label = "verdict_color"
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = verdictColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (testDecision.isSpam) {
                                            val actLabel = when (testDecision.action) {
                                                "ARCHIVE" -> if (isEn) "Auto-Archive" else "آرشیو خودکار"
                                                "DELETE" -> if (isEn) "Instant Delete" else "حذف فوری"
                                                else -> if (isEn) "Quarantine" else "قرنطینه"
                                            }
                                            if (isEn) "SPAM → $actLabel" else "اسپم ← $actLabel"
                                        } else {
                                            if (isEn) "SAFE → Inbox" else "امن ← صندوق اصلی"
                                        },
                                        fontWeight = FontWeight.ExtraBold,
                                        color = verdictColor
                                    )
                                    Text(
                                        text = "${testDecision.score}%",
                                        fontWeight = FontWeight.ExtraBold,
                                        color = verdictColor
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
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Custom Rules Builder (Keywords / Senders / Whitelist)
        FigmaSettingsSectionTitle(if (isEn) "Custom Rules (${rules.size})" else "قوانین سفارشی شما (${rules.size})")
        FigmaSettingsCardGroup {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedType == "BLOCK_KEYWORD",
                    onClick = { selectedType = "BLOCK_KEYWORD" },
                    label = { Text(strings.blockKeyword, maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = selectedType == "BLOCK_SENDER",
                    onClick = { selectedType = "BLOCK_SENDER" },
                    label = { Text(strings.blockSender, maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = selectedType == "ALLOW_SENDER",
                    onClick = { selectedType = "ALLOW_SENDER" },
                    label = { Text(strings.allowSender, maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (selectedType != "ALLOW_SENDER") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedRuleAction == "QUARANTINE",
                        onClick = { selectedRuleAction = "QUARANTINE" },
                        label = { Text(if (isEn) "Quarantine" else "قرنطینه") }
                    )
                    FilterChip(
                        selected = selectedRuleAction == "ARCHIVE",
                        onClick = { selectedRuleAction = "ARCHIVE" },
                        label = { Text(if (isEn) "Archive" else "آرشیو") }
                    )
                    FilterChip(
                        selected = selectedRuleAction == "DELETE",
                        onClick = { selectedRuleAction = "DELETE" },
                        label = { Text(if (isEn) "Delete" else "حذف") }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = patternText,
                    onValueChange = { patternText = it },
                    placeholder = {
                        Text(
                            when (selectedType) {
                                "BLOCK_KEYWORD" -> strings.ruleKeywordHint
                                "BLOCK_SENDER" -> strings.ruleSenderHint
                                else -> strings.ruleAllowHint
                            }
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (patternText.isNotBlank()) {
                            onAddRule(selectedType, patternText, selectedRuleAction)
                            patternText = ""
                        }
                    },
                    shape = RoundedCornerShape(14.dp)
                ) { Text(strings.add) }
            }
        }

        // List of existing custom rules
        rules.forEach { rule ->
            val (typeLabel, tint, icon) = when (rule.type) {
                "BLOCK_KEYWORD" -> Triple(strings.blockKeyword, Color(0xFFF59E0B), Icons.Default.TextFields)
                "BLOCK_SENDER" -> Triple(strings.blockSender, Color(0xFFFB7185), Icons.Default.Block)
                else -> Triple(strings.allowSender, Color(0xFF34D399), Icons.Default.VerifiedUser)
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(tint.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = rule.pattern,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val actionSuffix = if (rule.type != "ALLOW_SENDER") " • ${rule.action}" else ""
                        Text(
                            text = "$typeLabel$actionSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                    IconButton(onClick = { onDeleteRule(rule) }) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            strings.delete,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
