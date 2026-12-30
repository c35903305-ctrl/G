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
        "প্রাপ্ত",
        "রিসিভ",
    )

    // Matches: "Tk 500.00", "Tk. 500", "BDT 500.50", "৳500"
    private val AMOUNT_REGEX = Regex(
        """(?:amount\s*[:\-]?\s*)?(?:tk\.?|bdt|৳)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE,
    )

    // Matches: "TrxID ABC123DEF", "TxnID: 72AB99", "Trans ID 12345"
    private val TRX_ID_REGEX = Regex(
        """(?:trx\s*id|txn\s*id|trans(?:action)?\s*id)\s*[:\-]?\s*([A-Z0-9]{5,24})""",
        RegexOption.IGNORE_CASE,
    )

    // Matches: "Ref MX72941", "Reference: MX72941"
    private val REF_REGEX = Regex(
        """(?:ref(?:erence)?)\s*[:\-]?\s*([A-Z0-9]{3,20})""",
        RegexOption.IGNORE_CASE,
    )

    // Matches our generated deposit ref format anywhere in the body (MX + 5 alphanum)
    private val FALLBACK_MX_REF_REGEX = Regex("""\b(MX[A-Z0-9]{5})\b""", RegexOption.IGNORE_CASE)

    fun parse(
        expectedProvider: String,
        senderAddress: String,
        body: String,
        receivedAtMs: Long,
    ): ParsedMfsPaymentSms? {
        val provider = expectedProvider.trim().uppercase(Locale.US)
        if (provider != "BKASH" && provider != "NAGAD") return null
        val text = body.trim()
        if (text.isBlank()) return null
        val lower = text.lowercase(Locale.US)

        // Ensure it is an incoming payment notification (ignore outgoing send-money / OTP / promos)
        val isReceive = RECEIVE_KEYWORDS.any { lower.contains(it) }
        if (!isReceive) return null
        if (lower.contains("you have sent") || lower.contains("otp") || lower.contains("pin")) return null

        val trxMatch = TRX_ID_REGEX.find(text) ?: return null
        val trxId = trxMatch.groupValues[1].trim().uppercase(Locale.US)
        if (trxId.length < 5) return null

        // Prefer amount near "received" / "amount:" rather than "Balance Tk"
        val bodyBeforeBalance = text.substringBefore("Balance", missingDelimiterValue = text)
            .substringBefore("balance", missingDelimiterValue = text)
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
