package com.vivek.recordflow.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvStatementParserTest {

    @Test
    fun parsesDebitCreditCsvWithQuotedDescriptions() {
        val csv = """
            Date,Narration,Debit,Credit,Balance
            05/12/2026,"UPI-SWIGGY, BANGALORE",450.00,,54550.00
            06/12/2026,SALARY CREDIT,,85000.00,139550.00
        """.trimIndent()

        val result = CsvStatementParser.parse(csv, fallbackTimeMillis = 1000L)
        assertEquals(2, result.transactions.size)
        assertFalse(result.transactions[0].isCredit)
        assertEquals(450.0, result.transactions[0].amountInr, 0.01)
        assertEquals("UPI-SWIGGY, BANGALORE", result.transactions[0].description)
        assertTrue(result.transactions[1].isCredit)
        assertEquals(85000.0, result.transactions[1].amountInr, 0.01)
        assertEquals(54550.0, result.latestBalanceInr ?: 0.0, 0.01)
    }

    @Test
    fun parsesAmountWithDrCrColumn() {
        val csv = """
            Txn Date,Description,Amount,Dr/Cr,Balance
            2026-12-01,ATM Withdrawal,2000,DR,18000
            2026-12-02,Interest Credit,320.50,CR,18320.50
        """.trimIndent()

        val result = CsvStatementParser.parse(csv, fallbackTimeMillis = 1000L)
        assertEquals(2, result.transactions.size)
        assertFalse(result.transactions[0].isCredit)
        assertEquals(2000.0, result.transactions[0].amountInr, 0.01)
        assertTrue(result.transactions[1].isCredit)
        assertEquals(320.50, result.transactions[1].amountInr, 0.01)
    }
}
