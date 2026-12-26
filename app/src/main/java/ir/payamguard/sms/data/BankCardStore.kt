package ir.payamguard.sms.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class SavedBankCard(
    val id: String = UUID.randomUUID().toString(),
    val bankName: String,
    val holderName: String = "",
    val cardNumber: String = "",
    val expiryDate: String = "",
    val cvv2: String = "",
    val accountNumber: String = "",
    val shebaNumber: String = "",
    val accentIndex: Int = 0
)

/**
 * 100% Offline local storage for the user's bank cards (Bank Name, Card Number, Account Number, Sheba/IBAN).
 * Stored strictly on-device in private SharedPreferences as JSON.
 */
object BankCardStore {
    private const val PREFS_NAME = "payamguard_cards_vault_v1"
    private const val KEY_CARDS_JSON = "saved_cards_json"

    fun loadCards(context: Context): List<SavedBankCard> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CARDS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<SavedBankCard>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    SavedBankCard(
                        id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                        bankName = obj.optString("bankName"),
                        holderName = obj.optString("holderName"),
                        cardNumber = obj.optString("cardNumber"),
                        expiryDate = obj.optString("expiryDate"),
                        cvv2 = obj.optString("cvv2"),
                        accountNumber = obj.optString("accountNumber"),
                        shebaNumber = obj.optString("shebaNumber"),
                        accentIndex = obj.optInt("accentIndex", 0)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCards(context: Context, cards: List<SavedBankCard>) {
        val arr = JSONArray()
        cards.forEach { card ->
            val obj = JSONObject().apply {
                put("id", card.id)
                put("bankName", card.bankName)
                put("holderName", card.holderName)
                put("cardNumber", card.cardNumber)
                put("expiryDate", card.expiryDate)
                put("cvv2", card.cvv2)
                put("accountNumber", card.accountNumber)
                put("shebaNumber", card.shebaNumber)
                put("accentIndex", card.accentIndex)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CARDS_JSON, arr.toString())
            .apply()
    }

    fun upsertCard(context: Context, card: SavedBankCard): List<SavedBankCard> {
        val current = loadCards(context).toMutableList()
        val idx = current.indexOfFirst { it.id == card.id }
        if (idx >= 0) {
            current[idx] = card
        } else {
            current.add(0, card)
        }
        saveCards(context, current)
        return current
    }

    fun deleteCard(context: Context, cardId: String): List<SavedBankCard> {
        val updated = loadCards(context).filterNot { it.id == cardId }
        saveCards(context, updated)
        return updated
    }

    fun formatCardNumber(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return raw.trim()
        return digits.chunked(4).joinToString(" ")
    }

    fun maskedCardTail(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length >= 4) "•••• ${digits.takeLast(4)}"
        else if (digits.isNotEmpty()) digits
        else "•••• ••••"
    }

    fun maskedFullCardNumber(raw: String): String {
        val digits = normalizeDigits(raw).filter { it.isDigit() }
        return when {
            digits.length >= 16 -> "•••• •••• •••• ${digits.takeLast(4)}"
            digits.length >= 4 -> {
                val maskedPrefix = "•".repeat(digits.length - 4) + digits.takeLast(4)
                maskedPrefix.chunked(4).joinToString(" ")
            }
            digits.isNotEmpty() -> digits
            else -> "•••• •••• •••• ••••"
        }
    }

    fun formatSheba(raw: String): String {
        val cleaned = raw.trim().replace(" ", "").uppercase()
        if (cleaned.isEmpty()) return ""
        return if (cleaned.startsWith("IR")) cleaned else "IR$cleaned"
    }

    data class CopyableBankItem(
        val label: String,
        val rawValue: String
    )

    private fun normalizeDigits(input: String): String {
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

    /**
     * Formats selected card details with each number contiguous on its own clean line
     * (no spaces/dashes inside digits) so any SMS app on the recipient's phone lets them
     * tap-to-copy the full number in a single tap.
     */
    fun buildExtractedText(
        card: SavedBankCard,
        includeBankName: Boolean,
        includeCardNumber: Boolean,
        includeAccountNumber: Boolean,
        includeSheba: Boolean,
        isEnglish: Boolean
    ): String {
        val lines = mutableListOf<String>()
        if (includeBankName && card.bankName.isNotBlank()) {
            lines.add(if (isEnglish) "Bank: ${card.bankName.trim()}" else "بانک: ${card.bankName.trim()}")
        }
        if (includeCardNumber && card.cardNumber.isNotBlank()) {
            val cleanCard = normalizeDigits(card.cardNumber)
                .filter { it.isDigit() }
                .ifBlank { card.cardNumber.trim() }
            lines.add(if (isEnglish) "Card:\n$cleanCard" else "شماره کارت:\n$cleanCard")
        }
        if (includeAccountNumber && card.accountNumber.isNotBlank()) {
            val cleanAcc = normalizeDigits(card.accountNumber)
                .filter { it.isDigit() || it == '.' || it == '-' }
                .ifBlank { card.accountNumber.trim() }
            lines.add(if (isEnglish) "Account:\n$cleanAcc" else "شماره حساب:\n$cleanAcc")
        }
        if (includeSheba && card.shebaNumber.isNotBlank()) {
            val formattedSheba = formatSheba(normalizeDigits(card.shebaNumber))
            lines.add(if (isEnglish) "Sheba:\n$formattedSheba" else "شماره شبا:\n$formattedSheba")
        }
        return lines.joinToString("\n")
    }

    /**
     * Automatically detects 16-digit card numbers, Sheba (IBAN), and labeled bank account numbers
     * inside any SMS body so the user can tap a pill inside the chat bubble to copy immediately.
     */
    fun extractCopyableBankItems(body: String, isEnglish: Boolean): List<CopyableBankItem> {
        if (body.isBlank()) return emptyList()
        val norm = normalizeDigits(body)
        val result = mutableListOf<CopyableBankItem>()
        val seenValues = HashSet<String>()

        // 1. Sheba / IBAN (IR + 24 digits, optional spaces/dashes)
        val shebaRegex = Regex("""(?i)IR(?:[\s-]?\d){24}""")
        val matchedShebaRanges = mutableListOf<IntRange>()
        shebaRegex.findAll(norm).forEach { m ->
            val clean = "IR" + m.value.substring(2).filter { it.isDigit() }
            if (seenValues.add(clean)) {
                matchedShebaRanges.add(m.range)
                val tail = clean.takeLast(4)
                val label = if (isEnglish) "Copy Sheba · IR…$tail" else "کپی شبا · IR…$tail"
                result.add(CopyableBankItem(label, clean))
            }
        }

        // 2. 16-digit Card Number (contiguous or 4-4-4-4 separated, not overlapping a Sheba)
        val cardRegex = Regex("""(?<!\d)(\d{4}[\s-]?\d{4}[\s-]?\d{4}[\s-]?\d{4})(?!\d)""")
        cardRegex.findAll(norm).forEach { m ->
            val overlapsSheba = matchedShebaRanges.any { r -> m.range.first <= r.last && m.range.last >= r.first }
            if (!overlapsSheba) {
                val clean = m.value.filter { it.isDigit() }
                if (clean.length == 16 && seenValues.add(clean)) {
                    val tail = clean.takeLast(4)
                    val label = if (isEnglish) "Copy Card · •••• $tail" else "کپی کارت · •••• $tail"
                    result.add(CopyableBankItem(label, clean))
                }
            }
        }

        // 3. Labeled Account Number (e.g. "شماره حساب: 1234567890" or "Account:\n1234567890")
        val accRegex = Regex("""(?i)(?:شماره\s*حساب|حساب|account)\s*[:：]?\s*(\d[\d.\-]{5,22})""")
        accRegex.findAll(norm).forEach { m ->
            val clean = m.groupValues[1].trim()
            val digitsOnly = clean.filter { it.isDigit() }
            if (digitsOnly.length in 6..20 && seenValues.add(clean) && !seenValues.contains(digitsOnly)) {
                val label = if (isEnglish) "Copy Account · $clean" else "کپی حساب · $clean"
                result.add(CopyableBankItem(label, clean))
            }
        }

        return result
    }
}
