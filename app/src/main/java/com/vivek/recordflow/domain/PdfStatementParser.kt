package com.vivek.recordflow.domain

import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Pure-Kotlin offline parser for text extracted from PDF bank statements.
 */
object PdfStatementParser {

    private val LINE_DATE_PREFIX = Regex(
        """^(\d{1,2}[/-]\d{1,2}[/-]\d{2,4}|\d{4}[/-]\d{1,2}[/-]\d{1,2}|\d{1,2}[\s-][A-Za-z]{3}[\s-]\d{2,4})\s+(.+)$"""
    )
    private val AMOUNT_TOKEN = Regex("""([0-9][0-9,]*\.[0-9]{2})""")
    private val CR_DR_TOKEN = Regex("""\b(CR|DR|CREDIT|DEBIT)\b""", RegexOption.IGNORE_CASE)

    private val DATE_PATTERNS = listOf(
        "dd/MM/yyyy", "dd-MM-yyyy", "dd/MM/yy", "dd-MM-yy",
        "yyyy-MM-dd", "dd MMM yyyy", "dd-MMM-yyyy"
    )

    fun parse(pdfText: String): CsvStatementResult {
        val lines = pdfText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val transactions = mutableListOf<ParsedBankTransaction>()
        var skipped = 0

        for (line in lines) {
            val match = LINE_DATE_PREFIX.find(line) ?: continue
            val dateStr = match.groupValues[1]
            val rest = match.groupValues[2]

            val dateMillis = parseDate(dateStr)
            if (dateMillis == null) {
                skipped++
                continue
            }

            val amounts = AMOUNT_TOKEN.findAll(rest)
                .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
                .toList()

            if (amounts.isEmpty()) {
                skipped++
                continue
            }

            // Typical PDF statement line ends with: <txn_amount> [<closing_balance>]
            val txnAmount = if (amounts.size >= 2) amounts[amounts.size - 2] else amounts.first()
            val balanceAfter = if (amounts.size >= 2) amounts.last() else null

            val crDrMatch = CR_DR_TOKEN.find(rest)?.groupValues?.getOrNull(1)?.uppercase(Locale.US)
            val isCredit = when {
                crDrMatch == "CR" || crDrMatch == "CREDIT" -> true
                crDrMatch == "DR" || crDrMatch == "DEBIT" -> false
                rest.contains("salary", ignoreCase = true) ||
                    rest.contains("refund", ignoreCase = true) ||
                    rest.contains("deposit", ignoreCase = true) ||
                    rest.contains("interest", ignoreCase = true) -> true
                else -> false
            }

            val desc = rest
                .replace(AMOUNT_TOKEN, "")
                .replace(CR_DR_TOKEN, "")
                .replace(Regex("""\s{2,}"""), " ")
                .trim()
                .ifBlank { "Bank Transaction" }

            transactions.add(
                ParsedBankTransaction(
                    dateMillis = dateMillis,
                    description = desc,
                    amountInr = txnAmount,
                    isCredit = isCredit,
                    balanceAfterInr = balanceAfter
                )
            )
        }

        val latestBalance = transactions.firstNotNullOfOrNull { it.balanceAfterInr }
            ?: transactions.lastOrNull()?.balanceAfterInr

        return CsvStatementResult(
            transactions = transactions,
            latestBalanceInr = latestBalance,
            skippedRows = skipped
        )
    }

    private fun parseDate(raw: String): Long? {
        val normalized = raw.replace(Regex("""\s+"""), " ").trim()
        for (pattern in DATE_PATTERNS) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val date = sdf.parse(normalized)
                if (date != null) return date.time
            } catch (_: Exception) {
                // Try next
            }
        }
        return null
    }
}
