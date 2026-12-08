package com.vivek.recordflow.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfStatementParserTest {

    @Test
    fun parsesIndianBankPdfStatementLines() {
        val pdfText = """
            Account Statement
            05/12/2026 UPI/SWIGGY/4421 DR 450.00 54,550.00
            06/12/2026 NEFT SALARY CR 85,000.00 1,39,550.00
        """.trimIndent()

        val result = PdfStatementParser.parse(pdfText)
        assertEquals(2, result.transactions.size)
        assertFalse(result.transactions[0].isCredit)
        assertEquals(450.0, result.transactions[0].amountInr, 0.01)
        assertTrue(result.transactions[1].isCredit)
        assertEquals(85000.0, result.transactions[1].amountInr, 0.01)
        assertEquals(54550.0, result.latestBalanceInr ?: 0.0, 0.01)
    }
}
