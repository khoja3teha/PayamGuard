package ir.payamguard.sms.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private data class AboutMilestone(
    val badge: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val accent: Color
)

/**
 * Editorial AboutTimeline screen inspired by premium vertical timeline layouts:
 * - Privacy-first Hero Header with 3-metric strip
 * - Vertical glowing timeline rail with staggered animated milestones
 * - Creator spotlight & 2x2 interactive Connect / Open-Source bento links
 */
@Composable
fun AboutTimelineScreen(
    strings: AppStrings,
    isEnglish: Boolean
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val pageBg = if (isDark) Color(0xFF0A0A0C) else Color(0xFFF3F4F6)
    val cardBg = if (isDark) Color(0xFF151518) else Color.White
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
    val railColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val textPrimary = if (isDark) Color(0xFFF4F4F5) else Color(0xFF111827)
    val textMuted = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)

    fun openUrl(url: String) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {}
    }

    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(40L)
        revealed = true
    }

    val milestones = remember(isEnglish, strings.aboutCreatorName) {
        if (isEnglish) {
            listOf(
                AboutMilestone(
                    badge = "CORE",
                    title = "Zero-Internet Architecture",
                    description = "Built with strictly zero INTERNET permission. Every SMS, contact preference, and setting stays 100% on your device.",
                    icon = Icons.Default.Lock,
                    accent = Color(0xFF34D399)
                ),
                AboutMilestone(
                    badge = "SHIELD",
                    title = "Offline Smart Spam Engine",
                    description = "Multi-layer protection profiles, shortened-link blocking, custom rules, and on-device self-learning memory.",
                    icon = Icons.Default.Shield,
                    accent = Color(0xFF38BDF8)
                ),
                AboutMilestone(
                    badge = "VAULT",
                    title = "Bank Cards & 1-Tap Copy",
                    description = "Private local card vault for Card, Account, and Sheba numbers with instant chat extraction and 1-tap copy pills.",
                    icon = Icons.Default.CreditCard,
                    accent = Color(0xFFF59E0B)
                ),
                AboutMilestone(
                    badge = "EXPERIENCE",
                    title = "VoiceRing & Floating Reply",
                    description = "Voice-reactive typing with offline auto-correction, MagnifyingDock navigation, and floating quick-reply over any app.",
                    icon = Icons.Default.GraphicEq,
                    accent = Color(0xFFC084FC)
                ),
                AboutMilestone(
                    badge = "CREATOR",
                    title = strings.aboutCreatorName,
                    description = strings.aboutCreatorLabel,
                    icon = Icons.Default.Person,
                    accent = Color(0xFFFB7185)
                )
            )
        } else {
            listOf(
                AboutMilestone(
                    badge = "هسته اصلی",
                    title = "معماری ۱۰۰٪ آفلاین",
                    description = "بدون هیچ‌گونه مجوز اینترنت؛ تمام پیامک‌ها، قوانین و اطلاعات شما کاملاً روی حافظه گوشی خودتان باقی می‌ماند.",
                    icon = Icons.Default.Lock,
                    accent = Color(0xFF34D399)
                ),
                AboutMilestone(
                    badge = "سپر هوشمند",
                    title = "ضداسپم و یادگیری آفلاین",
                    description = "پروفایل‌های محافظت چندلایه، مسدودسازی لینک‌های کوتاه، قوانین سفارشی و حافظه یادگیری هوشمند روی دستگاه.",
                    icon = Icons.Default.Shield,
                    accent = Color(0xFF38BDF8)
                ),
                AboutMilestone(
                    badge = "کیف کارت",
                    title = "مدیریت کارت‌ها و کپی تک‌لمسی",
                    description = "ذخیره امن شماره کارت، حساب و شبا به‌صورت آفلاین، استخراج سریع داخل چت و کپی تک‌لمسی داخل حباب پیام.",
                    icon = Icons.Default.CreditCard,
                    accent = Color(0xFFF59E0B)
                ),
                AboutMilestone(
                    badge = "تجربه کاربری",
                    title = "تایپ صوتی و پاپ‌آپ شناور",
                    description = "حالت تایپ صوتی با حلقه VoiceRing و اصلاح خودکار کلمات، تب‌بار MagnifyingDock و پاسخ سریع شناور روی فیلم و برنامه‌ها.",
                    icon = Icons.Default.GraphicEq,
                    accent = Color(0xFFC084FC)
                ),
                AboutMilestone(
                    badge = "سازنده",
                    title = strings.aboutCreatorName,
                    description = strings.aboutCreatorLabel,
                    icon = Icons.Default.Person,
                    accent = Color(0xFFFB7185)
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── 1. EDITORIAL HERO CARD ────────────────────────────────────────────
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardBg,
            border = BorderStroke(0.75.dp, cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF0A84FF), Color(0xFF34D399))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.defaultAppName,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFF0A84FF).copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = strings.aboutVersionLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF38BDF8)
                                )
                            }
                        }
                        Text(
                            text = strings.aboutOfflineBadge,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF34D399)
                        )
                    }
                }

                Text(
                    text = strings.aboutDesc,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = textMuted
                )

                // Compact 3-pill highlight bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AboutHeroStatPill(
                        value = "0%",
                        label = if (isEnglish) "Internet" else "اینترنت",
                        accent = Color(0xFF34D399),
                        isDark = isDark,
                        modifier = Modifier.weight(1f)
                    )
                    AboutHeroStatPill(
                        value = "100%",
                        label = if (isEnglish) "On-Device" else "روی گوشی",
                        accent = Color(0xFF38BDF8),
                        isDark = isDark,
                        modifier = Modifier.weight(1f)
                    )
                    AboutHeroStatPill(
                        value = "MIT",
                        label = if (isEnglish) "Open Source" else "متن‌باز",
                        accent = Color(0xFFC084FC),
                        isDark = isDark,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // ── 2. VERTICAL ABOUT TIMELINE ────────────────────────────────────────
        Text(
            text = if (isEnglish) "TIMELINE & ARCHITECTURE" else "مسیر و معماری Amessages",
            color = textMuted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            milestones.forEachIndexed { idx, item ->
                val isLast = idx == milestones.lastIndex
                AnimatedVisibility(
                    visible = revealed,
                    enter = fadeIn(tween(280, delayMillis = idx * 65)) +
                        slideInVertically(tween(280, delayMillis = idx * 65)) { it / 4 }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Left Timeline Node + Connecting Vertical Rail
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(34.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(item.accent.copy(alpha = 0.16f))
                                    .border(1.2.dp, item.accent.copy(alpha = 0.65f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = item.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (!isLast) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .weight(1f)
                                        .padding(vertical = 4.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(item.accent.copy(alpha = 0.45f), railColor)
                                            )
                                        )
                                )
                            }
                        }

                        // Right Milestone Card
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cardBg,
                            border = BorderStroke(0.75.dp, cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = if (isLast) 0.dp else 12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(item.accent.copy(alpha = 0.14f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = item.badge,
                                        color = item.accent,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                                Text(
                                    text = item.title,
                                    color = textPrimary,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = item.description,
                                    color = textMuted,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── 3. CONNECT & OPEN SOURCE 2x2 BENTO GRID ───────────────────────────
        Text(
            text = strings.aboutContactHeader,
            color = textMuted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AboutConnectTile(
                    icon = Icons.Default.Email,
                    accent = Color(0xFF38BDF8),
                    title = "Email",
                    handle = "khoja3teh@gmail.com",
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    textPrimary = textPrimary,
                    textMuted = textMuted,
                    modifier = Modifier.weight(1f)
                ) { openUrl("mailto:khoja3teh@gmail.com") }

                AboutConnectTile(
                    icon = Icons.AutoMirrored.Filled.Send,
                    accent = Color(0xFF229ED9),
                    title = "Telegram",
                    handle = "t.me/khoja3teh",
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    textPrimary = textPrimary,
                    textMuted = textMuted,
                    modifier = Modifier.weight(1f)
                ) { openUrl("https://t.me/khoja3teh") }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AboutConnectTile(
                    icon = Icons.Default.PhotoCamera,
                    accent = Color(0xFFE1306C),
                    title = "Instagram",
                    handle = "@Khoja3teh",
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    textPrimary = textPrimary,
                    textMuted = textMuted,
                    modifier = Modifier.weight(1f)
                ) { openUrl("https://instagram.com/Khoja3teh") }

                AboutConnectTile(
                    icon = Icons.Default.Code,
                    accent = Color(0xFF34D399),
                    title = "GitHub",
                    handle = "khoja3teha/PayamGuard",
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    textPrimary = textPrimary,
                    textMuted = textMuted,
                    modifier = Modifier.weight(1f)
                ) { openUrl("https://github.com/khoja3teha/PayamGuard") }
            }
        }

        // Privacy Policy & Permissions (Myket Compliance)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = cardBg,
            border = BorderStroke(0.75.dp, cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Shield,
                        contentDescription = null,
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (!isEnglish) "حریم خصوصی و شفافیت دسترسی‌ها" else "Privacy Policy & Permissions",
                        color = textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = if (!isEnglish) {
                        "• ۱۰۰٪ آفلاین: این برنامه فاقد مجوز اینترنت (INTERNET) است و هیچ پیامک، شماره تماس یا اطلاعات بانکی از گوشی شما خارج یا به هیچ سروری ارسال نمی‌شود.\n" +
                        "• دسترسی پیامک (SMS/MMS): صرفاً برای عملکرد برنامه به عنوان پیام‌رسان پیش‌فرض (دریافت، ارسال، جستجو، دسته‌بندی و فیلتر هرزنامه روی دستگاه).\n" +
                        "• دسترسی مخاطبین: فقط برای نمایش نام و تصویر فرستنده پیامک‌ها.\n" +
                        "• میکروفون، پنجره شناور و اثر انگشت: کاملاً اختیاری و صرفاً در صورت فعال‌سازی تایپ صوتی، پاسخ سریع شناور یا قفل برنامه توسط شما.\n" +
                        "• هیچ داده‌ای جمع‌آوری، ذخیره ابری یا با شخص ثالث به اشتراک گذاشته نمی‌شود."
                    } else {
                        "• 100% Offline: Amessages has zero INTERNET permission. Your SMS, contacts, and bank alerts never leave your device.\n" +
                        "• SMS/MMS Permissions: Used strictly for core Default SMS Messenger features (send, receive, organize, and local spam filtering).\n" +
                        "• Contacts Permission: Used only to display sender names and avatars locally.\n" +
                        "• Microphone, Overlay & Biometric: Optional features activated only when you use Voice Typing, Floating Quick-Reply, or App Lock.\n" +
                        "• Zero data collection, zero analytics, and zero third-party sharing."
                    },
                    color = textMuted,
                    fontSize = 12.5.sp,
                    lineHeight = 20.sp
                )
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun AboutHeroStatPill(
    value: String,
    label: String,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (isDark) Color(0xFF1F1F24) else Color(0xFFF3F4F6))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            color = accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = label,
            color = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AboutConnectTile(
    icon: ImageVector,
    accent: Color,
    title: String,
    handle: String,
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textMuted: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(0.75.dp, cardBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = handle,
                    color = textMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
