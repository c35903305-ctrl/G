package com.example.admin.mfs

import java.util.Locale

data class ParsedMfsPaymentSms(
    val provider: String, // "BKASH" or "NAGAD"
    val senderAddress: String,
    val trxId: String,
    val amountBdt: Double,
    val referenceCode: String,
    val receivedAtMs: Long,
)

/**
 * Extracts structured metadata from official bKash & Nagad receive-money SMS ONLY.
 * Personal / promotional / cash-out / untrusted SMS are strictly rejected and never stored.
 */
object MfsSmsParser {
    private val RECEIVE_KEYWORDS = listOf(
        "you have received",
        "money received",
        "cash in",
        "received tk",
        "received bdt",
        "received payment",
        "payment received",
        "received from",
        "টাকা পেয়েছেন",
        "টাকা পেয়েছেন",
        "ক্যাশ ইন",
        "প্রাপ্ত",
        "রিসিভ",
    )

    private val NEGATIVE_KEYWORDS = listOf(
        "you have sent",
        "send money successful",
        "cash out",
        "payment successful to",
    )

    // Strict word-boundary check so words like "shopping" or "opinion" never falsely trigger "pin"
    private val OTP_PIN_REGEX = Regex("""\b(otp|pin|one[- ]?time\s+password|verification\s+code)\b""", RegexOption.IGNORE_CASE)

    // Matches: "Tk 500.00", "Tk. 500", "BDT 500.50", "৳500", "টাকা 500.00"
    private val AMOUNT_REGEX = Regex(
        """(?:amount\s*[:\-]?\s*)?(?:tk\.?|bdt|৳|টাকা)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE,
    )

    // Matches: "TrxID ABC123DEF", "TxnID: 72AB99", "Trans ID 12345", "ট্রানজেকশন আইডি ABC123"
    private val TRX_ID_REGEX = Regex(
        """(?:trx\s*id|txn\s*id|trans(?:action)?\s*id|ট্রানজেকশন\s*আইডি)\s*[:\-.\s]*([A-Z0-9]{5,24})""",
        RegexOption.IGNORE_CASE,
    )

    // Matches: "Ref MX72941", "Reference: MX72941", "রেফ: MX72941"
    private val REF_REGEX = Regex(
        """(?:ref(?:erence)?|রেফ)\s*[:\-.\s]*([A-Z0-9]{3,20})""",
        RegexOption.IGNORE_CASE,
    )

    // Matches our generated deposit ref format anywhere in the body (MX + 5 alphanum)
    private val FALLBACK_MX_REF_REGEX = Regex("""\b(MX[A-Z0-9]{5})\b""", RegexOption.IGNORE_CASE)

    private fun normalizeDigits(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            sb.append(
                when (ch) {
                    '০' -> '0'
                    '১' -> '1'
                    '২' -> '2'
                    '৩' -> '3'
                    '৪' -> '4'
                    '৫' -> '5'
                    '৬' -> '6'
                    '৭' -> '7'
                    '৮' -> '8'
                    '৯' -> '9'
                    else -> ch
                },
            )
        }
        return sb.toString()
    }

    fun parse(
        expectedProvider: String,
        senderAddress: String,
        body: String,
        receivedAtMs: Long,
    ): ParsedMfsPaymentSms? {
        val provider = expectedProvider.trim().uppercase(Locale.US)
        if (provider != "BKASH" && provider != "NAGAD") return null
        val text = normalizeDigits(body.trim())
        if (text.isBlank()) return null
        val lower = text.lowercase(Locale.US)

        // Ensure it is an incoming payment notification (ignore outgoing send-money / OTP / promos)
        val isReceive = RECEIVE_KEYWORDS.any { lower.contains(it) }
        if (!isReceive) return null
        if (NEGATIVE_KEYWORDS.any { lower.contains(it) }) return null
        if (OTP_PIN_REGEX.containsMatchIn(text)) return null

        val trxMatch = TRX_ID_REGEX.find(text) ?: return null
        val trxId = trxMatch.groupValues[1].trim().uppercase(Locale.US)
        if (trxId.length < 5) return null

        // Prefer amount near "received" / "amount:" rather than "Balance Tk"
        val bodyBeforeBalance = text.substringBefore("Balance", missingDelimiterValue = text)
            .substringBefore("balance", missingDelimiterValue = text)
            .substringBefore("ব্যালেন্স", missingDelimiterValue = text)
        val amtMatch = AMOUNT_REGEX.find(bodyBeforeBalance) ?: AMOUNT_REGEX.find(text) ?: return null
        val amountBdt = amtMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        if (!amountBdt.isFinite() || amountBdt <= 0.0 || amountBdt > 500_000.0) return null

        val refMatch = REF_REGEX.find(text) ?: FALLBACK_MX_REF_REGEX.find(text)
        val refCode = refMatch?.groupValues?.get(1)?.trim()?.uppercase(Locale.US).orEmpty()
            .let { if (it == "NA" || it == "N" || it == "NONE") "" else it }

        return ParsedMfsPaymentSms(
            provider = provider,
            senderAddress = senderAddress.trim(),
            trxId = trxId,
            amountBdt = Math.round(amountBdt * 100.0) / 100.0,
            referenceCode = refCode,
            receivedAtMs = if (receivedAtMs > 0L) receivedAtMs else System.currentTimeMillis(),
        )
    }
}
