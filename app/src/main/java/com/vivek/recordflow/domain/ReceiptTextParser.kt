package com.vivek.recordflow.domain

import java.text.SimpleDateFormat
import java.util.Locale

data class ParsedReceipt(
    val suggestedMerchant: String?,
    val suggestedAmountInr: Double?,
    val suggestedDateMillis: Long?,
    val rawText: String
)

/**
 * Pure-Kotlin heuristic parser for offline OCR text extracted from paper bills and invoices.
 */
object ReceiptTextParser {

    private val TOTAL_LINE_REGEX = Regex(
        """(?i)(grand\s*total|net\s*total|total\s*amount|total\s*payable|amount\s*paid|total)\s*[:\-]?\s*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*\.?[0-9]{0,2})"""
    )
    private val CURRENCY_REGEX = Regex(
        """(?:₹|Rs\.?|INR)\s*([0-9][0-9,]*\.?[0-9]{0,2})""",
        RegexOption.IGNORE_CASE
    )
    private val DATE_REGEX = Regex(
        """\b(\d{1,2}[/-]\d{1,2}[/-]\d{2,4}|\d{4}[/-]\d{1,2}[/-]\d{1,2})\b"""
    )

    private val DATE_PATTERNS = listOf(
        "dd/MM/yyyy", "dd-MM-yyyy", "dd/MM/yy", "dd-MM-yy",
        "yyyy-MM-dd", "yyyy/MM/dd"
    )

    fun parse(rawText: String): ParsedReceipt {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }

        val merchant = lines.firstOrNull { line ->
            line.length >= 3 &&
                line.any { it.isLetter() } &&
                !line.startsWith("tax invoice", ignoreCase = true) &&
                !line.startsWith("invoice", ignoreCase = true) &&
                !line.startsWith("receipt", ignoreCase = true)
        }

        val totalMatch = lines.firstNotNullOfOrNull { TOTAL_LINE_REGEX.find(it) }
        val explicitTotal = totalMatch?.groupValues?.getOrNull(2)?.replace(",", "")?.toDoubleOrNull()

        val fallbackMaxCurrency = CURRENCY_REGEX.findAll(rawText)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .maxOrNull()

        val suggestedAmount = explicitTotal ?: fallbackMaxCurrency

        val dateToken = DATE_REGEX.find(rawText)?.groupValues?.getOrNull(1)
        val parsedDate = dateToken?.let { parseDateString(it) }

        return ParsedReceipt(
            suggestedMerchant = merchant,
            suggestedAmountInr = suggestedAmount,
            suggestedDateMillis = parsedDate,
            rawText = rawText
        )
    }

    internal fun parseDateString(token: String): Long? {
        for (pattern in DATE_PATTERNS) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val date = sdf.parse(token)
                if (date != null) return date.time
            } catch (_: Exception) {
                // Try next pattern
            }
        }
        return null
    }
}
