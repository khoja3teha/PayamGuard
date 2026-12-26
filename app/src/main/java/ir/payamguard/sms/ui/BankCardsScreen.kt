package ir.payamguard.sms.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.payamguard.sms.data.BankCardStore
import ir.payamguard.sms.data.SavedBankCard

private val cardGradients = bankFolderGradients
private val cardSwatchColors = bankFolderSwatches

private fun copyTextToClipboard(context: Context, label: String, text: String, isEnglish: Boolean) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(
        context,
        if (isEnglish) "Copied to clipboard" else "کپی شد",
        Toast.LENGTH_SHORT
    ).show()
}

/**
 * Full Bank Cards Management Screen designed after reference video card.mp4:
 * top offline status pill, visual metallic EMV card with smooth Show/Hide details,
 * side-by-side [Show details] & [Copy] pills, grouped field rows, and Add/Edit/Delete controls.
 */
@Composable
fun BankCardsManagementScreen(
    isEnglish: Boolean,
    onCardsChanged: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    var cards by remember { mutableStateOf(BankCardStore.loadCards(context)) }
    var selectedIdx by remember { mutableIntStateOf(0) }
    var showDetails by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<SavedBankCard?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }

    val safeIdx = if (cards.isEmpty()) 0 else selectedIdx.coerceIn(0, cards.lastIndex)
    val activeCard = cards.getOrNull(safeIdx)

    val canvasBg = BeuiSettingsTokens.canvasBg()
    val cardBg = BeuiSettingsTokens.cardBg()
    val cardBorder = BeuiSettingsTokens.cardBorder()
    val primaryInk = BeuiSettingsTokens.primaryInk()
    val secondaryInk = BeuiSettingsTokens.secondaryInk()
    val isDark = BeuiSettingsTokens.isDark()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top status bar matching "Pays from USDC • Active" in card.mp4
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .border(0.8.dp, cardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A84FF).copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CreditCard,
                    contentDescription = null,
                    tint = Color(0xFF0A84FF),
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = if (isEnglish) "Offline Vault · ${cards.size} cards" else "خزانه آفلاین · ${cards.size} کارت",
                color = primaryInk,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isDark) Color(0xFF0E291D) else Color(0xFFD1FAE5))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF34D399))
                )
                Text(
                    text = if (isEnglish) "Offline" else "آفلاین",
                    color = Color(0xFF34D399),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (activeCard == null) {
            // Clean empty state with metallic preview & Add Card CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBg)
                    .border(0.8.dp, cardBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = 24.dp, vertical = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF196850).copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CreditCard,
                        contentDescription = null,
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = if (isEnglish) "No bank cards saved yet" else "هنوز کارتی ثبت نشده است",
                    color = primaryInk,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isEnglish) {
                        "Save your bank name, card, account, and Sheba offline to insert them into any SMS with one tap."
                    } else {
                        "نام بانک، شماره کارت، شماره حساب و شبا را کاملاً آفلاین ذخیره کنید تا در هر گفتگو با یک لمس به پیامک اضافه کنید."
                    },
                    color = secondaryInk,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        editingCard = null
                        showAddEditDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0A84FF),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.height(46.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isEnglish) "Add first card" else "افزودن اولین کارت",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp
                    )
                }
            }
        } else {
            // Card Switcher Pills (if multiple cards exist + quick Add pill)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                cards.forEachIndexed { idx, item ->
                    val selected = idx == safeIdx
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) Color(0xFF0A84FF) else cardBg)
                            .border(
                                0.8.dp,
                                if (selected) Color(0xFF0A84FF) else cardBorder,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable {
                                selectedIdx = idx
                                showDetails = false
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = item.bankName.ifBlank { if (isEnglish) "Card ${idx + 1}" else "کارت ${idx + 1}" },
                            color = if (selected) Color.White else primaryInk,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(cardBg)
                        .border(0.8.dp, cardBorder, RoundedCornerShape(999.dp))
                        .clickable {
                            editingCard = null
                            showAddEditDialog = true
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Add, null, tint = Color(0xFF0A84FF), modifier = Modifier.size(16.dp))
                    Text(
                        text = if (isEnglish) "New" else "جدید",
                        color = Color(0xFF0A84FF),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // HERO CARD FOLDER WITH CONCENTRIC CONTOURS & DIGITSWAP
            BankCardFolderHero(
                card = activeCard,
                detailsVisible = showDetails,
                isEnglish = isEnglish,
                onToggleDetails = { showDetails = !showDetails }
            )

            // Two Side-by-Side Pill Buttons: [Show details] & [Copy] (exact match to card.mp4!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(0.8.dp, cardBorder, RoundedCornerShape(14.dp))
                        .clickable { showDetails = !showDetails },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (showDetails) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = null,
                        tint = primaryInk,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (showDetails) {
                            if (isEnglish) "Hide details" else "مخفی کردن"
                        } else {
                            if (isEnglish) "Show details" else "نمایش اطلاعات"
                        },
                        color = primaryInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(0.8.dp, cardBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            val full = BankCardStore.buildExtractedText(
                                card = activeCard,
                                includeBankName = true,
                                includeCardNumber = true,
                                includeAccountNumber = true,
                                includeSheba = true,
                                isEnglish = isEnglish
                            )
                            if (full.isNotBlank()) {
                                copyTextToClipboard(context, activeCard.bankName, full, isEnglish)
                            }
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = primaryInk,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isEnglish) "Copy" else "کپی",
                        color = primaryInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Grouped Card Info Rows (1-tap copy per field)
            BeuiSettingsSectionHeader(if (isEnglish) "Card Information" else "جزئیات کارت")
            BeuiSettingsGroup {
                CardDetailCopyRow(
                    icon = Icons.Default.AccountBalance,
                    label = if (isEnglish) "Bank Name" else "نام بانک",
                    value = activeCard.bankName.ifBlank { "—" },
                    onCopy = {
                        if (activeCard.bankName.isNotBlank()) {
                            copyTextToClipboard(context, "Bank", activeCard.bankName, isEnglish)
                        }
                    }
                )
                BeuiRowDivider()
                CardDetailCopyRow(
                    icon = Icons.Default.CreditCard,
                    label = if (isEnglish) "Card Number" else "شماره کارت",
                    value = if (activeCard.cardNumber.isBlank()) "—"
                    else if (showDetails) BankCardStore.formatCardNumber(activeCard.cardNumber)
                    else BankCardStore.maskedCardTail(activeCard.cardNumber),
                    onCopy = {
                        if (activeCard.cardNumber.isNotBlank()) {
                            copyTextToClipboard(context, "Card", BankCardStore.formatCardNumber(activeCard.cardNumber), isEnglish)
                        }
                    }
                )
                BeuiRowDivider()
                CardDetailCopyRow(
                    icon = Icons.Default.Numbers,
                    label = if (isEnglish) "Account Number" else "شماره حساب",
                    value = activeCard.accountNumber.ifBlank { "—" },
                    onCopy = {
                        if (activeCard.accountNumber.isNotBlank()) {
                            copyTextToClipboard(context, "Account", activeCard.accountNumber, isEnglish)
                        }
                    }
                )
                BeuiRowDivider()
                CardDetailCopyRow(
                    icon = Icons.Default.Tag,
                    label = if (isEnglish) "Sheba (IBAN)" else "شماره شبا",
                    value = if (activeCard.shebaNumber.isBlank()) "—" else BankCardStore.formatSheba(activeCard.shebaNumber),
                    onCopy = {
                        if (activeCard.shebaNumber.isNotBlank()) {
                            copyTextToClipboard(context, "Sheba", BankCardStore.formatSheba(activeCard.shebaNumber), isEnglish)
                        }
                    }
                )
                if (activeCard.holderName.isNotBlank()) {
                    BeuiRowDivider()
                    CardDetailCopyRow(
                        icon = Icons.Default.Person,
                        label = if (isEnglish) "Card Holder" else "نام دارنده کارت",
                        value = activeCard.holderName,
                        onCopy = { copyTextToClipboard(context, "Holder", activeCard.holderName, isEnglish) }
                    )
                }
                if (activeCard.expiryDate.isNotBlank() || activeCard.cvv2.isNotBlank()) {
                    BeuiRowDivider()
                    CardDetailCopyRow(
                        icon = Icons.Default.Lock,
                        label = if (isEnglish) "Expiry · CVV2" else "انقضا · CVV2",
                        value = buildString {
                            append(activeCard.expiryDate.ifBlank { "••/••" })
                            append("   ·   CVV2: ")
                            append(if (showDetails) activeCard.cvv2.ifBlank { "—" } else "•••")
                        },
                        onCopy = {
                            if (activeCard.cvv2.isNotBlank()) {
                                copyTextToClipboard(context, "CVV2", activeCard.cvv2, isEnglish)
                            }
                        }
                    )
                }
            }

            // Manage Card Actions (Edit / Delete / Add New)
            BeuiSettingsSectionHeader(if (isEnglish) "Manage" else "مدیریت کارت")
            BeuiSettingsGroup {
                BeuiNavRow(
                    icon = Icons.Default.Edit,
                    title = if (isEnglish) "Edit this card" else "ویرایش این کارت",
                    onClick = {
                        editingCard = activeCard
                        showAddEditDialog = true
                    }
                )
                BeuiRowDivider()
                BeuiNavRow(
                    icon = Icons.Default.Add,
                    title = if (isEnglish) "Add another card" else "افزودن کارت جدید",
                    onClick = {
                        editingCard = null
                        showAddEditDialog = true
                    }
                )
                BeuiRowDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            cards = BankCardStore.deleteCard(context, activeCard.id)
                            selectedIdx = 0
                            showDetails = false
                            onCardsChanged(cards.size)
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFFEF4444).copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = if (isEnglish) "Delete card" else "حذف این کارت",
                        color = Color(0xFFEF4444),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }

    if (showAddEditDialog) {
        AddEditBankCardDialog(
            initial = editingCard,
            isEnglish = isEnglish,
            onDismiss = { showAddEditDialog = false },
            onSave = { saved ->
                cards = BankCardStore.upsertCard(context, saved)
                val newIdx = cards.indexOfFirst { it.id == saved.id }.coerceAtLeast(0)
                selectedIdx = newIdx
                onCardsChanged(cards.size)
                showAddEditDialog = false
            }
        )
    }
}

@Composable
private fun MetallicBankCardHero(
    card: SavedBankCard,
    showDetails: Boolean,
    isEnglish: Boolean,
    onToggleDetails: () -> Unit
) {
    val gradColors = cardGradients[card.accentIndex.coerceIn(0, cardGradients.lastIndex)]
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(gradColors))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
            .clickable(onClick = onToggleDetails)
            .padding(20.dp)
    ) {
        // Subtle metallic diagonal gloss highlight
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.85f, size.height * 0.15f)
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Row: Bank Name + Contactless Waves
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = card.bankName.ifBlank { if (isEnglish) "Bank Card" else "کارت بانکی" },
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                // Contactless NFC arcs drawn cleanly
                Canvas(modifier = Modifier.size(22.dp)) {
                    val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    listOf(0.35f, 0.62f, 0.88f).forEach { frac ->
                        val r = size.minDimension * frac * 0.5f
                        drawArc(
                            color = Color.White.copy(alpha = 0.72f),
                            startAngle = -42f,
                            sweepAngle = 84f,
                            useCenter = false,
                            topLeft = Offset(size.width * 0.25f - r, size.height * 0.5f - r),
                            size = Size(r * 2f, r * 2f),
                            style = stroke
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            AnimatedContent(
                targetState = showDetails,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "card_details_reveal"
            ) { revealed ->
                if (!revealed) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Metallic EMV Chip (exact match to card.mp4)
                        Canvas(modifier = Modifier.size(width = 40.dp, height = 28.dp)) {
                            val stroke = Stroke(width = 1.dp.toPx())
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.42f),
                                cornerRadius = CornerRadius(6.dp.toPx()),
                                style = stroke
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.32f),
                                start = Offset(0f, size.height * 0.5f),
                                end = Offset(size.width, size.height * 0.5f),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.32f),
                                start = Offset(size.width * 0.35f, 0f),
                                end = Offset(size.width * 0.35f, size.height),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.32f),
                                start = Offset(size.width * 0.65f, 0f),
                                end = Offset(size.width * 0.65f, size.height),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        Spacer(Modifier.height(26.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = BankCardStore.maskedCardTail(card.cardNumber),
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp
                                )
                            }
                            Text(
                                text = if (isEnglish) "Offline" else "آفلاین",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                text = if (isEnglish) "Card number" else "شماره کارت",
                                color = Color.White.copy(alpha = 0.68f),
                                fontSize = 11.5.sp
                            )
                            Text(
                                text = if (card.cardNumber.isNotBlank()) BankCardStore.formatCardNumber(card.cardNumber) else "—",
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isEnglish) "Account" else "شماره حساب",
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = card.accountNumber.ifBlank { "—" },
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(modifier = Modifier.weight(1.3f)) {
                                Text(
                                    text = if (isEnglish) "Sheba (IBAN)" else "شماره شبا",
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = if (card.shebaNumber.isNotBlank()) BankCardStore.formatSheba(card.shebaNumber) else "—",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardDetailCopyRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCopy)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(BeuiSettingsTokens.iconBadgeBg()),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = BeuiSettingsTokens.iconTint(), modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = BeuiSettingsTokens.secondaryInk(), fontSize = 11.5.sp)
            Text(
                text = value,
                color = BeuiSettingsTokens.primaryInk(),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Default.ContentCopy,
            contentDescription = null,
            tint = BeuiSettingsTokens.secondaryInk(),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun AddEditBankCardDialog(
    initial: SavedBankCard?,
    isEnglish: Boolean,
    onDismiss: () -> Unit,
    onSave: (SavedBankCard) -> Unit
) {
    var bankName by remember(initial) { mutableStateOf(initial?.bankName.orEmpty()) }
    var holderName by remember(initial) { mutableStateOf(initial?.holderName.orEmpty()) }
    var cardNumber by remember(initial) { mutableStateOf(initial?.cardNumber.orEmpty()) }
    var expiryDate by remember(initial) { mutableStateOf(initial?.expiryDate.orEmpty()) }
    var cvv2 by remember(initial) { mutableStateOf(initial?.cvv2.orEmpty()) }
    var accountNumber by remember(initial) { mutableStateOf(initial?.accountNumber.orEmpty()) }
    var shebaNumber by remember(initial) { mutableStateOf(initial?.shebaNumber.orEmpty()) }
    var accentIndex by remember(initial) { mutableIntStateOf(initial?.accentIndex ?: 0) }

    val canSave = bankName.isNotBlank() && (
        cardNumber.isNotBlank() || accountNumber.isNotBlank() || shebaNumber.isNotBlank()
        )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BeuiSettingsTokens.cardBg(),
        title = {
            Text(
                text = if (initial == null) {
                    if (isEnglish) "Add Bank Card" else "افزودن کارت بانکی"
                } else {
                    if (isEnglish) "Edit Bank Card" else "ویرایش کارت بانکی"
                },
                color = BeuiSettingsTokens.primaryInk(),
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = { Text(if (isEnglish) "Bank Name" else "نام بانک") },
                    placeholder = { Text(if (isEnglish) "e.g. Mellat, Saman..." else "مثلاً بانک ملت، سامان...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = holderName,
                    onValueChange = { holderName = it.take(40) },
                    label = { Text(if (isEnglish) "Card Holder Name (optional)" else "نام دارنده کارت (اختیاری)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cardNumber,
                    onValueChange = { cardNumber = it.filter { ch -> ch.isDigit() || ch == ' ' || ch == '-' }.take(22) },
                    label = { Text(if (isEnglish) "Card Number (16 digits)" else "شماره کارت (۱۶ رقم)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = expiryDate,
                        onValueChange = { expiryDate = it.filter { ch -> ch.isDigit() || ch == '/' }.take(7) },
                        label = { Text(if (isEnglish) "Expiry" else "انقضا") },
                        placeholder = { Text("08/29") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cvv2,
                        onValueChange = { cvv2 = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("CVV2") },
                        placeholder = { Text("123") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.9f)
                    )
                }
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { accountNumber = it.filter { ch -> ch.isDigit() || ch == '-' || ch == '.' }.take(28) },
                    label = { Text(if (isEnglish) "Account Number" else "شماره حساب") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = shebaNumber,
                    onValueChange = { shebaNumber = it.uppercase().filter { ch -> ch.isDigit() || ch == 'I' || ch == 'R' }.take(26) },
                    label = { Text(if (isEnglish) "Sheba / IBAN (IR...)" else "شماره شبا (IR...)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = if (isEnglish) "Card color" else "رنگ کارت",
                    color = BeuiSettingsTokens.secondaryInk(),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    cardSwatchColors.forEachIndexed { idx, color ->
                        val selected = idx == accentIndex
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) Color.White else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { accentIndex = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (canSave) {
                        onSave(
                            SavedBankCard(
                                id = initial?.id ?: java.util.UUID.randomUUID().toString(),
                                bankName = bankName.trim(),
                                holderName = holderName.trim(),
                                cardNumber = cardNumber.trim(),
                                expiryDate = expiryDate.trim(),
                                cvv2 = cvv2.trim(),
                                accountNumber = accountNumber.trim(),
                                shebaNumber = shebaNumber.trim(),
                                accentIndex = accentIndex
                            )
                        )
                    }
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A84FF), contentColor = Color.White),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(if (isEnglish) "Save" else "ذخیره", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEnglish) "Cancel" else "انصراف", color = BeuiSettingsTokens.secondaryInk())
            }
        }
    )
}

/**
 * Compact In-Chat Card Picker Popup triggered from the message composer bar.
 * Lists saved cards (or redirects to Cards Manager if empty), provides 4 checkboxes
 * (Bank Name, Card Number, Account Number, Sheba Number), and extracts selected fields into the SMS input box.
 */
@Composable
fun ChatCardPickerDialog(
    isEnglish: Boolean,
    onDismiss: () -> Unit,
    onOpenCardsManager: () -> Unit,
    onExtractToMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val cards = remember { BankCardStore.loadCards(context) }
    var selectedIdx by remember { mutableIntStateOf(0) }
    val activeCard = cards.getOrNull(selectedIdx.coerceIn(0, (cards.size - 1).coerceAtLeast(0)))

    var includeBank by remember(activeCard?.id) { mutableStateOf(activeCard?.bankName?.isNotBlank() == true) }
    var includeCard by remember(activeCard?.id) { mutableStateOf(activeCard?.cardNumber?.isNotBlank() == true) }
    var includeAccount by remember(activeCard?.id) { mutableStateOf(false) }
    var includeSheba by remember(activeCard?.id) { mutableStateOf(false) }

    val extractedPreview = if (activeCard != null) {
        BankCardStore.buildExtractedText(
            card = activeCard,
            includeBankName = includeBank,
            includeCardNumber = includeCard,
            includeAccountNumber = includeAccount,
            includeSheba = includeSheba,
            isEnglish = isEnglish
        )
    } else ""

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BeuiSettingsTokens.cardBg(),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CreditCard,
                    contentDescription = null,
                    tint = Color(0xFF0A84FF),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isEnglish) "Insert Card Info" else "ارسال اطلاعات کارت",
                    color = BeuiSettingsTokens.primaryInk(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.5.sp,
                    modifier = Modifier.weight(1f)
                )
                if (cards.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            onDismiss()
                            onOpenCardsManager()
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = Color(0xFF0A84FF),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        },
        text = {
            if (activeCard == null) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isEnglish) "No saved bank cards found." else "هنوز کارتی ثبت نکرده‌اید.",
                        color = BeuiSettingsTokens.primaryInk(),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (isEnglish) {
                            "Add your cards once in the Cards Manager to insert them quickly in any chat."
                        } else {
                            "کارت‌های خود را یک بار در بخش مدیریت کارت‌ها ثبت کنید تا اینجا سریع استخراج شوند."
                        },
                        color = BeuiSettingsTokens.secondaryInk(),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Saved cards horizontal selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        cards.forEachIndexed { idx, card ->
                            val selected = idx == selectedIdx
                            val grad = cardGradients[card.accentIndex.coerceIn(0, cardGradients.lastIndex)]
                            Column(
                                modifier = Modifier
                                    .width(126.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.linearGradient(grad))
                                    .border(
                                        width = if (selected) 2.dp else 0.8.dp,
                                        color = if (selected) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedIdx = idx }
                                    .padding(horizontal = 11.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = card.bankName,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = BankCardStore.maskedCardTail(card.cardNumber),
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // 4 Checkboxes: Bank Name, Card Number, Account Number, Sheba Number
                    BeuiSettingsGroup {
                        CardFieldCheckboxRow(
                            label = if (isEnglish) "Bank Name" else "نام بانک",
                            valuePreview = activeCard.bankName,
                            checked = includeBank,
                            enabled = activeCard.bankName.isNotBlank(),
                            onCheckedChange = { includeBank = it }
                        )
                        BeuiRowDivider(indented = false)
                        CardFieldCheckboxRow(
                            label = if (isEnglish) "Card Number" else "شماره کارت",
                            valuePreview = BankCardStore.formatCardNumber(activeCard.cardNumber),
                            checked = includeCard,
                            enabled = activeCard.cardNumber.isNotBlank(),
                            onCheckedChange = { includeCard = it }
                        )
                        BeuiRowDivider(indented = false)
                        CardFieldCheckboxRow(
                            label = if (isEnglish) "Account Number" else "شماره حساب",
                            valuePreview = activeCard.accountNumber,
                            checked = includeAccount,
                            enabled = activeCard.accountNumber.isNotBlank(),
                            onCheckedChange = { includeAccount = it }
                        )
                        BeuiRowDivider(indented = false)
                        CardFieldCheckboxRow(
                            label = if (isEnglish) "Sheba Number" else "شماره شبا",
                            valuePreview = BankCardStore.formatSheba(activeCard.shebaNumber),
                            checked = includeSheba,
                            enabled = activeCard.shebaNumber.isNotBlank(),
                            onCheckedChange = { includeSheba = it }
                        )
                    }

                    if (extractedPreview.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(BeuiSettingsTokens.canvasBg())
                                .border(0.8.dp, BeuiSettingsTokens.cardBorder(), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = extractedPreview,
                                color = BeuiSettingsTokens.primaryInk(),
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (activeCard == null) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenCardsManager()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A84FF), contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (isEnglish) "Go to Cards Manager" else "مدیریت کارت‌ها",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Button(
                    onClick = {
                        if (extractedPreview.isNotBlank()) {
                            onExtractToMessage(extractedPreview)
                            onDismiss()
                        }
                    },
                    enabled = extractedPreview.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A84FF), contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (isEnglish) "Extract" else "استخراج",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEnglish) "Close" else "بستن", color = BeuiSettingsTokens.secondaryInk())
            }
        }
    )
}

@Composable
private fun CardFieldCheckboxRow(
    label: String,
    valuePreview: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked && enabled,
            onCheckedChange = if (enabled) onCheckedChange else null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = Color(0xFF0A84FF),
                checkmarkColor = Color.White
            )
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = if (enabled) BeuiSettingsTokens.primaryInk() else BeuiSettingsTokens.secondaryInk().copy(alpha = 0.5f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            if (valuePreview.isNotBlank()) {
                Text(
                    text = valuePreview,
                    color = BeuiSettingsTokens.secondaryInk(),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
