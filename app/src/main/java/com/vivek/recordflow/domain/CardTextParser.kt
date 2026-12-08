package com.vivek.recordflow.domain

import java.util.Locale

data class ParsedCreditCard(
    val lastFourDigits: String?,
    val expiryMonthYear: String?,
    val suggestedIssuer: String?,
    val suggestedCardName: String?
)

/**
 * Pure-Kotlin offline parser for credit card OCR text.
 * Extracts only the last 4 digits (never stores full card number or CVV), expiry, and issuer/network.
 */
object CardTextParser {

    private val CARD_NUMBER_16 = Regex("""\b(\d{4})[\s-]?(\d{4})[\s-]?(\d{4})[\s-]?(\d{4})\b""")
    private val CARD_NUMBER_15 = Regex("""\b(\d{4})[\s-]?(\d{6})[\s-]?(\d{5})\b""")
    private val EXPIRY_REGEX = Regex("""\b(0[1-9]|1[0-2])[/\-](\d{2,4})\b""")

    private val KNOWN_BANKS = listOf(
        "HDFC", "ICICI", "SBI", "AXIS", "KOTAK", "CANARA", "IDFC", "INDUSIND", "YES BANK", "AMEX", "AMERICAN EXPRESS", "RBL"
    )
    private val NETWORKS = listOf("VISA", "MASTERCARD", "RUPAY", "AMEX", "DINERS")

    fun parse(rawText: String): ParsedCreditCard {
        val upper = rawText.uppercase(Locale.US)

        val lastFour = CARD_NUMBER_16.find(rawText)?.groupValues?.getOrNull(4)
            ?: CARD_NUMBER_15.find(rawText)?.groupValues?.getOrNull(3)?.takeLast(4)

        val expiryMatch = EXPIRY_REGEX.find(rawText)
        val expiry = expiryMatch?.let { "${it.groupValues[1]}/${it.groupValues[2].takeLast(2)}" }

        val issuer = KNOWN_BANKS.firstOrNull { upper.contains(it) }
        val network = NETWORKS.firstOrNull { upper.contains(it) }

        val cardName = listOfNotNull(issuer, network).joinToString(" ").ifBlank { null }

        return ParsedCreditCard(
            lastFourDigits = lastFour,
            expiryMonthYear = expiry,
            suggestedIssuer = issuer,
            suggestedCardName = cardName
        )
    }
}
