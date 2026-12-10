package ir.payamguard.sms.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class SavedBankCard(
    val id: String = UUID.randomUUID().toString(),
    val bankName: String,
    val cardNumber: String = "",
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
                        cardNumber = obj.optString("cardNumber"),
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
                put("cardNumber", card.cardNumber)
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

    fun formatSheba(raw: String): String {
        val cleaned = raw.trim().replace(" ", "").uppercase()
        if (cleaned.isEmpty()) return ""
        return if (cleaned.startsWith("IR")) cleaned else "IR$cleaned"
    }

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
            val formatted = formatCardNumber(card.cardNumber)
            lines.add(if (isEnglish) "Card: $formatted" else "شماره کارت: $formatted")
        }
        if (includeAccountNumber && card.accountNumber.isNotBlank()) {
            lines.add(if (isEnglish) "Account: ${card.accountNumber.trim()}" else "شماره حساب: ${card.accountNumber.trim()}")
        }
        if (includeSheba && card.shebaNumber.isNotBlank()) {
            val formattedSheba = formatSheba(card.shebaNumber)
            lines.add(if (isEnglish) "Sheba: $formattedSheba" else "شماره شبا: $formattedSheba")
        }
        return lines.joinToString("\n")
    }
}
