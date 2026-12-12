package ir.payamguard.sms.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class InlineTokenKind { SHEBA, CARD, ACCOUNT, PHONE }

private data class InlineTokenMatch(
    val start: Int,
    val end: Int,
    val kind: InlineTokenKind,
    val cleanValue: String
)

private fun normalizeToAsciiDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
        when (ch) {
            in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
            in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

private fun findInteractiveTokens(rawText: String): List<InlineTokenMatch> {
    if (rawText.isBlank()) return emptyList()
    val norm = normalizeToAsciiDigits(rawText)
    val matches = mutableListOf<InlineTokenMatch>()

    fun overlaps(s: Int, e: Int): Boolean = matches.any { s < it.end && e > it.start }

    // 1. Sheba / IBAN (IR + 24 digits)
    Regex("""(?i)IR(?:[\s-]?\d){24}""").findAll(norm).forEach { m ->
        val s = m.range.first
        val e = m.range.last + 1
        if (!overlaps(s, e)) {
            val clean = "IR" + m.value.substring(2).filter { it.isDigit() }
            matches.add(InlineTokenMatch(s, e, InlineTokenKind.SHEBA, clean))
        }
    }

    // 2. 16-digit Bank Card Number (contiguous or 4-4-4-4)
    Regex("""(?<!\d)(\d{4}[\s-]?\d{4}[\s-]?\d{4}[\s-]?\d{4})(?!\d)""").findAll(norm).forEach { m ->
        val s = m.range.first
        val e = m.range.last + 1
        val clean = m.value.filter { it.isDigit() }
        if (clean.length == 16 && !overlaps(s, e)) {
            matches.add(InlineTokenMatch(s, e, InlineTokenKind.CARD, clean))
        }
    }

    // 3. Labeled Bank Account Number
    Regex("""(?i)(?:شماره\s*حساب|حساب|account)\s*[:：]?\s*(\d[\d.\-]{5,20})""").findAll(norm).forEach { m ->
        val grp = m.groups[1] ?: return@forEach
        val s = grp.range.first
        val e = grp.range.last + 1
        val clean = grp.value.trim()
        if (clean.count { it.isDigit() } in 6..18 && !overlaps(s, e)) {
            matches.add(InlineTokenMatch(s, e, InlineTokenKind.ACCOUNT, clean))
        }
    }

    // 4. Phone Numbers (Iranian mobile 09xx/+989xx/00989xx, landlines 021.../0xx..., international +...)
    val phoneRegex = Regex("""(?<!\d)((?:\+98|0098|0)[\s-]?9\d{2}[\s-]?\d{3}[\s-]?\d{4}|(?:\+98|0098|0)[\s-]?\d{2,3}[\s-]?\d{4}[\s-]?\d{3,4}|\+\d{1,3}[\s-]?\d{2,4}[\s-]?\d{3,4}[\s-]?\d{3,4})(?!\d)""")
    phoneRegex.findAll(norm).forEach { m ->
        val s = m.range.first
        val e = m.range.last + 1
        val clean = m.value.filter { it.isDigit() || it == '+' }
        val digitCount = clean.count { it.isDigit() }
        if (digitCount in 8..15 && !overlaps(s, e)) {
            matches.add(InlineTokenMatch(s, e, InlineTokenKind.PHONE, clean))
        }
    }

    return matches.sortedBy { it.start }
}

/**
 * Renders SMS body text with inline clickable spans:
 * - Tapping a Card Number, Sheba (IBAN), or Account Number copies it immediately in 1 tap.
 * - Tapping a Phone Number opens the Call / Save Contact / Send SMS / Copy action sheet.
 */
@Composable
fun InteractiveSmsBodyText(
    body: String,
    textColor: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    isEnglish: Boolean,
    onCopyBankValue: (label: String, value: String) -> Unit,
    onPhoneClick: (phoneNumber: String) -> Unit
) {
    val tokens = remember(body) { findInteractiveTokens(body) }
    if (tokens.isEmpty()) {
        Text(
            text = body,
            fontSize = fontSize,
            lineHeight = lineHeight,
            color = textColor
        )
        return
    }

    val linkColor = if (textColor.luminance() > 0.5f) Color(0xFF7DD3FC) else Color(0xFF0369A1)
    val bankColor = if (textColor.luminance() > 0.5f) Color(0xFF6EE7B7) else Color(0xFF047857)

    val annotated = remember(body, tokens, linkColor, bankColor, isEnglish) {
        buildAnnotatedString {
            var cursor = 0
            for (tok in tokens) {
                if (tok.start > cursor) {
                    append(body.substring(cursor, tok.start))
                }
                val slice = body.substring(tok.start, tok.end)
                val accent = if (tok.kind == InlineTokenKind.PHONE) linkColor else bankColor
                val linkAnnotation = LinkAnnotation.Clickable(
                    tag = "${tok.kind.name}:${tok.cleanValue}",
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = accent,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.Underline
                        )
                    ),
                    linkInteractionListener = {
                        when (tok.kind) {
                            InlineTokenKind.PHONE -> onPhoneClick(tok.cleanValue)
                            InlineTokenKind.CARD -> onCopyBankValue(
                                if (isEnglish) "Card number" else "شماره کارت",
                                tok.cleanValue
                            )
                            InlineTokenKind.SHEBA -> onCopyBankValue(
                                if (isEnglish) "Sheba" else "شماره شبا",
                                tok.cleanValue
                            )
                            InlineTokenKind.ACCOUNT -> onCopyBankValue(
                                if (isEnglish) "Account number" else "شماره حساب",
                                tok.cleanValue
                            )
                        }
                    }
                )
                pushLink(linkAnnotation)
                append(slice)
                pop()
                cursor = tok.end
            }
            if (cursor < body.length) {
                append(body.substring(cursor))
            }
        }
    }

    Text(
        text = annotated,
        fontSize = fontSize,
        lineHeight = lineHeight,
        color = textColor
    )
}

/**
 * Action dialog shown when the user taps any phone number inside a chat message.
 * Offers: Call, Save to Contacts, Send SMS, and Copy Number.
 */
@Composable
fun PhoneNumberActionDialog(
    phoneNumber: String,
    isEnglish: Boolean,
    onSendSms: (String) -> Unit,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF18181D) else Color.White
    val ink = if (isDark) Color.White else Color(0xFF111827)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cardBg,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = phoneNumber,
                    color = ink,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isEnglish) "Choose an action" else "عملیات مورد نظر را انتخاب کنید",
                    color = ink.copy(alpha = 0.6f),
                    fontSize = 13.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PhoneActionRow(
                    icon = Icons.Rounded.Call,
                    label = if (isEnglish) "Call" else "تماس تلفنی",
                    accent = Color(0xFF10B981),
                    ink = ink
                ) {
                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                    launchDialer(context, phoneNumber)
                    onDismiss()
                }
                PhoneActionRow(
                    icon = Icons.Rounded.PersonAdd,
                    label = if (isEnglish) "Save to Contacts" else "ذخیره در مخاطبین",
                    accent = Color(0xFF3B82F6),
                    ink = ink
                ) {
                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                    launchSaveContact(context, phoneNumber)
                    onDismiss()
                }
                PhoneActionRow(
                    icon = Icons.AutoMirrored.Rounded.Message,
                    label = if (isEnglish) "Send Message" else "ارسال پیامک",
                    accent = Color(0xFF8B5CF6),
                    ink = ink
                ) {
                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                    onSendSms(phoneNumber)
                    onDismiss()
                }
                PhoneActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    label = if (isEnglish) "Copy Number" else "کپی شماره",
                    accent = Color(0xFFF59E0B),
                    ink = ink
                ) {
                    SoundEffectsManager.play(context, AmessagesSound.STAR_POP)
                    onCopy(phoneNumber)
                    onDismiss()
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEnglish) "Close" else "بستن")
            }
        }
    )
}

@Composable
private fun PhoneActionRow(
    icon: ImageVector,
    label: String,
    accent: Color,
    ink: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                color = ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun launchDialer(context: Context, number: String) {
    try {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, number, Toast.LENGTH_SHORT).show()
    }
}

private fun launchSaveContact(context: Context, number: String) {
    try {
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            putExtra(ContactsContract.Intents.Insert.PHONE, number)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, number, Toast.LENGTH_SHORT).show()
    }
}
