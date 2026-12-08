package com.vivek.recordflow.domain

import java.text.SimpleDateFormat
import java.util.Locale

data class ParsedBankTransaction(
    val dateMillis: Long,
    val description: String,
    val amountInr: Double,
    val isCredit: Boolean,
    val balanceAfterInr: Double?
)

data class CsvStatementResult(
    val transactions: List<ParsedBankTransaction>,
    val latestBalanceInr: Double?,
    val skippedRows: Int
)

/**
 * Pure-Kotlin offline CSV bank statement parser supporting common Indian & global bank CSV exports.
 */
object CsvStatementParser {

    private val DATE_PATTERNS = listOf(
        "dd/MM/yyyy", "dd-MM-yyyy", "dd/MM/yy", "dd-MM-yy",
        "yyyy-MM-dd", "dd MMM yyyy", "dd-MMM-yyyy", "MM/dd/yyyy"
    )

    fun parse(csvContent: String, fallbackTimeMillis: Long = System.currentTimeMillis()): CsvStatementResult {
        val rawLines = csvContent.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (rawLines.isEmpty()) return CsvStatementResult(emptyList(), null, 0)

        val headerIndex = rawLines.indexOfFirst { line ->
            val lower = line.lowercase(Locale.US)
            (lower.contains("date") || lower.contains("txn")) &&
                (lower.contains("debit") || lower.contains("credit") || lower.contains("amount") || lower.contains("withdrawal"))
        }

        val startRow = if (headerIndex >= 0) headerIndex + 1 else 0
        val headers = if (headerIndex >= 0) {
            splitCsvLine(rawLines[headerIndex]).map { it.lowercase(Locale.US).trim() }
        } else {
            emptyList()
        }

        val dateCol = findCol(headers, listOf("date", "txn date", "value date")) ?: 0
        val descCol = findCol(headers, listOf("description", "narration", "particulars", "details", "remark")) ?: 1
        val typeCol = findCol(headers, listOf("dr/cr", "cr/dr", "type"))
        val amountCol = findCol(headers, listOf("amount", "txn amount"))
        val balanceCol = findCol(headers, listOf("balance", "closing balance", "avail balance"))
        val reserved = setOfNotNull(dateCol, descCol, typeCol, amountCol, balanceCol)
        val debitCol = findCol(headers, listOf("debit", "withdrawal", "dr"), excluded = reserved)
        val creditCol = findCol(headers, listOf("credit", "deposit", "cr"), excluded = reserved)

        val parsed = mutableListOf<ParsedBankTransaction>()
        var skipped = 0

        for (i in startRow until rawLines.size) {
            val cols = splitCsvLine(rawLines[i])
            if (cols.size < 3) {
                skipped++
                continue
            }

            val dateMillis = cols.getOrNull(dateCol)?.let { parseDate(it) } ?: fallbackTimeMillis
            val desc = cols.getOrNull(descCol)?.takeIf { it.isNotBlank() } ?: "Bank Transaction"
            val balance = balanceCol?.let { cols.getOrNull(it) }?.let { parseAmount(it) }

            val tx: ParsedBankTransaction? = when {
                debitCol != null || creditCol != null -> {
                    val debitAmt = debitCol?.let { cols.getOrNull(it) }?.let { parseAmount(it) } ?: 0.0
                    val creditAmt = creditCol?.let { cols.getOrNull(it) }?.let { parseAmount(it) } ?: 0.0
                    when {
                        creditAmt > 0.0 -> ParsedBankTransaction(dateMillis, desc, creditAmt, true, balance)
                        debitAmt > 0.0 -> ParsedBankTransaction(dateMillis, desc, debitAmt, false, balance)
                        else -> null
                    }
                }
                amountCol != null -> {
                    val rawAmt = cols.getOrNull(amountCol)?.let { parseSignedAmount(it) }
                    if (rawAmt == null || rawAmt == 0.0) {
                        null
                    } else {
                        val typeStr = typeCol?.let { cols.getOrNull(it)?.lowercase(Locale.US) } ?: ""
                        val isCredit = when {
                            typeStr.contains("cr") -> true
                            typeStr.contains("dr") -> false
                            else -> rawAmt > 0.0
                        }
                        ParsedBankTransaction(dateMillis, desc, kotlin.math.abs(rawAmt), isCredit, balance)
                    }
                }
                else -> null
            }

            if (tx != null) parsed.add(tx) else skipped++
        }

        val latestBalance = parsed.firstNotNullOfOrNull { it.balanceAfterInr }
            ?: parsed.lastOrNull()?.balanceAfterInr

        return CsvStatementResult(
            transactions = parsed,
            latestBalanceInr = latestBalance,
            skippedRows = skipped
        )
    }

    private fun findCol(
        headers: List<String>,
        candidates: List<String>,
        excluded: Set<Int> = emptySet()
    ): Int? {
        if (headers.isEmpty()) return null
        for (candidate in candidates) {
            val exact = headers.indices.firstOrNull { i ->
                i !in excluded && headers[i] == candidate
            }
            if (exact != null) return exact
        }
        for (candidate in candidates) {
            val wordBoundary = Regex("""\b${Regex.escape(candidate)}\b""")
            val match = headers.indices.firstOrNull { i ->
                i !in excluded && wordBoundary.containsMatchIn(headers[i])
            }
            if (match != null) return match
        }
        return null
    }

    internal fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        result.add(current.toString().trim())
        return result
    }

    private fun parseAmount(raw: String): Double? {
        val cleaned = raw.replace("₹", "")
            .replace("Rs.", "", ignoreCase = true)
            .replace("INR", "", ignoreCase = true)
            .replace(",", "")
            .trim()
        return cleaned.toDoubleOrNull()?.takeIf { it >= 0.0 }
    }

    private fun parseSignedAmount(raw: String): Double? {
        val cleaned = raw.replace("₹", "")
            .replace("Rs.", "", ignoreCase = true)
            .replace("INR", "", ignoreCase = true)
            .replace(",", "")
            .trim()
        return cleaned.toDoubleOrNull()
    }

    private fun parseDate(raw: String): Long? {
        val trimmed = raw.trim()
        for (pattern in DATE_PATTERNS) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val date = sdf.parse(trimmed)
                if (date != null) return date.time
            } catch (_: Exception) {
                // Try next pattern
            }
        }
        return null
    }
}
