package com.vivek.recordflow.domain

import java.text.SimpleDateFormat
import java.util.Locale

data class ParsedReceipt(
    val suggestedMerchant: String?,
    val suggestedBilledTo: String?,
    val suggestedAmountInr: Double?,
    val suggestedDateMillis: Long?,
    val extractedFields: Map<String, String>,
    val rawText: String
)

/**
 * Pure-Kotlin intelligent parser for offline OCR and PDF bill text.
 * Extracts sender/merchant, billed-to recipient, prioritized final amount, date,
 * and flexible key-value fields specific to each bill type.
 */
object ReceiptTextParser {

    private val HIGH_PRIORITY_TOTAL = Regex(
        """(?i)(grand\s*total|net\s*payable|total\s*payable|final\s*amount|amount\s*payable|balance\s*due|net\s*amount)\s*[:\-]?\s*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*\.?[0-9]{0,2})"""
    )
    private val STANDARD_TOTAL = Regex(
        """(?i)(total\s*amount|invoice\s*total|bill\s*total|amount\s*paid|total\s*(?:\(incl\.?.*?\))?|total)\s*[:\-]?\s*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*\.?[0-9]{0,2})"""
    )
    private val TOTAL_LABEL_ONLY = Regex(
        """(?i)^(grand\s*total|net\s*payable|total\s*payable|total\s*amount|total)\s*[:\-]?$"""
    )
    private val STANDALONE_AMOUNT = Regex(
        """^(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*\.[0-9]{2}|[0-9][0-9,]{2,})$""",
        RegexOption.IGNORE_CASE
    )
    private val CURRENCY_REGEX = Regex(
        """(?:₹|Rs\.?|INR)\s*([0-9][0-9,]*\.?[0-9]{0,2})""",
        RegexOption.IGNORE_CASE
    )
    private val DATE_REGEX = Regex(
        """\b(\d{1,2}[/-]\d{1,2}[/-]\d{2,4}|\d{4}[/-]\d{1,2}[/-]\d{1,2}|\d{1,2}[\s-][A-Za-z]{3,9}[\s,-]+\d{2,4})\b"""
    )

    private val SELLER_LABELS = listOf(
        "sold by", "from", "seller", "billed by", "merchant", "vendor", "issued by", "hospital", "clinic"
    )
    private val RECIPIENT_LABELS = listOf(
        "billed to", "bill to", "customer name", "customer", "patient name", "buyer", "recipient", "name", "to"
    )

    private val HEADER_NOISE = listOf(
        "tax invoice", "invoice", "cash memo", "receipt", "original", "duplicate",
        "triplicate", "gstin", "gst no", "page ", "date", "bill no", "phone", "tel:", "mob:"
    )

    private val KNOWN_EXTRA_KEYS = listOf(
        "invoice no", "invoice number", "bill no", "bill number", "receipt no",
        "gstin", "gst no", "order id", "transaction id", "utr", "ref no",
        "payment mode", "payment method", "paid via", "policy no", "policy number",
        "vehicle no", "reg no", "registration no", "doctor", "due date", "warranty"
    )

    private val DATE_PATTERNS = listOf(
        "dd/MM/yyyy", "dd-MM-yyyy", "dd/MM/yy", "dd-MM-yy",
        "yyyy-MM-dd", "yyyy/MM/dd", "dd MMM yyyy", "dd-MMM-yyyy",
        "dd MMMM yyyy", "dd MMM, yyyy"
    )

    fun parse(rawText: String): ParsedReceipt {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }

        val merchant = extractLabeledValue(lines, SELLER_LABELS)
            ?: lines.take(8).firstOrNull { line ->
                val lower = line.lowercase(Locale.US)
                line.length >= 3 &&
                    line.any { it.isLetter() } &&
                    HEADER_NOISE.none { lower.startsWith(it) || lower == it } &&
                    !lower.matches(Regex("""^[\d\s+\-():/]+$"""))
            }

        val billedTo = extractLabeledValue(lines, RECIPIENT_LABELS)

        val amount = extractBestTotal(lines, rawText)

        val dateToken = DATE_REGEX.find(rawText)?.groupValues?.getOrNull(1)
        val parsedDate = dateToken?.let { parseDateString(it) }

        val extraFields = extractFlexibleFields(lines)

        return ParsedReceipt(
            suggestedMerchant = merchant,
            suggestedBilledTo = billedTo,
            suggestedAmountInr = amount,
            suggestedDateMillis = parsedDate,
            extractedFields = extraFields,
            rawText = rawText
        )
    }

    private fun extractLabeledValue(lines: List<String>, labels: List<String>): String? {
        for (i in lines.indices) {
            val line = lines[i]
            val lower = line.lowercase(Locale.US)
            for (label in labels) {
                val pattern = Regex("""^${Regex.escape(label)}\s*[:\-]\s*(.*)$""", RegexOption.IGNORE_CASE)
                val match = pattern.find(lower)
                if (match != null) {
                    val colonIdx = line.indexOfAny(charArrayOf(':', '-'))
                    val sameLineVal = if (colonIdx >= 0 && colonIdx + 1 < line.length) {
                        line.substring(colonIdx + 1).trim()
                    } else ""
                    if (sameLineVal.length >= 2 && sameLineVal.any { it.isLetterOrDigit() }) {
                        return sameLineVal
                    }
                    val nextLine = lines.getOrNull(i + 1)?.trim()
                    if (!nextLine.isNullOrBlank() && nextLine.any { it.isLetter() }) {
                        return nextLine
                    }
                }
            }
        }
        return null
    }

    private fun extractBestTotal(lines: List<String>, rawText: String): Double? {
        // 1. High-priority final total on same line
        val highMatch = lines.firstNotNullOfOrNull { HIGH_PRIORITY_TOTAL.find(it) }
        highMatch?.groupValues?.getOrNull(2)?.replace(",", "")?.toDoubleOrNull()?.let { return it }

        // 2. Standard total on same line (prefer last occurrence, e.g. bottom of bill, excluding "subtotal")
        val stdMatch = lines.asReversed().firstNotNullOfOrNull { line ->
            val lower = line.lowercase(Locale.US)
            if (lower.contains("sub total") || lower.contains("subtotal")) null
            else STANDARD_TOTAL.find(line)
        }
        stdMatch?.groupValues?.getOrNull(2)?.replace(",", "")?.toDoubleOrNull()?.let { return it }

        // 3. Wrapped OCR table: "Grand Total" on line i, amount on line i + 1
        for (i in 0 until lines.size - 1) {
            if (TOTAL_LABEL_ONLY.matches(lines[i])) {
                val nextMatch = STANDALONE_AMOUNT.find(lines[i + 1])
                val valNum = nextMatch?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
                if (valNum != null) return valNum
            }
        }

        // 4. Fallback: highest currency-prefixed number
        return CURRENCY_REGEX.findAll(rawText)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .maxOrNull()
    }

    private fun extractFlexibleFields(lines: List<String>): Map<String, String> {
        val fields = linkedMapOf<String, String>()
        for (line in lines) {
            val idx = line.indexOf(':')
            if (idx !in 2..32) continue
            val key = line.substring(0, idx).trim()
            val value = line.substring(idx + 1).trim()
            if (value.isBlank() || value.length > 80) continue
            val lowerKey = key.lowercase(Locale.US)
            val isKnown = KNOWN_EXTRA_KEYS.any { lowerKey.contains(it) }
            if (isKnown && !fields.containsKey(key)) {
                fields[key] = value
            }
        }
        return fields
    }

    internal fun parseDateString(token: String): Long? {
        val normalized = token.replace(",", "").replace(Regex("""\s+"""), " ").trim()
        for (pattern in DATE_PATTERNS) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val date = sdf.parse(normalized)
                if (date != null) return date.time
            } catch (_: Exception) {
                // Try next pattern
            }
        }
        return null
    }
}
